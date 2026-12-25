package ovejasyladrillos.app.partida

import android.util.Log
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import java.io.IOException
import java.util.UUID
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import ovejasyladrillos.app.version.OutdatedException
import ovejasyladrillos.core.Chat
import ovejasyladrillos.core.ChatLog
import ovejasyladrillos.core.ChatMessage
import ovejasyladrillos.core.ChatRequest

/** Un mensaje propio que todavía no volvió del servidor. Si [failed], no salió. */
data class Unsent(val request: ChatRequest, val failed: Boolean = false)

/**
 * El chat de una partida online. Lo que se escribe va al servidor con [send], que devuelve false si se mandaron muchos
 * seguidos, y figura como enviado recién cuando vuelve por [receive]. [me] es el lugar de la persona.
 */
class GameChat(val me: Int, private val scope: CoroutineScope, private val send: suspend (ChatRequest) -> Boolean) {
    var messages by mutableStateOf(emptyList<ChatMessage>())
        private set

    val unsent = mutableStateListOf<Unsent>()

    /** Lo último que dijo otro mientras la partida estaba abierta. */
    var heard by mutableStateOf<ChatMessage?>(null)
        private set

    /** Por qué no salió el último, si no es por la conexión. */
    var problem by mutableStateOf<String?>(null)
        private set

    /** Cuántos llegaron sin que se viera el chat. */
    var unread by mutableStateOf(0)
        private set
    private var hasLoaded = false

    fun receive(log: ChatLog) {
        val known = messages.mapTo(mutableSetOf()) { it.seat to it.id }
        val new = log.messages.filter { it.seat != me && (it.seat to it.id) !in known }
        messages = log.messages
        unsent.removeAll { mine -> log.messages.any { it.seat == me && it.id == mine.request.id } }
        // Lo de antes de abrir la partida no es una novedad.
        if (hasLoaded && new.isNotEmpty()) {
            heard = new.last()
            unread += new.size
        }
        hasLoaded = true
    }

    fun markRead() {
        unread = 0
    }

    /** Devuelve false si no hay nada para mandar. */
    fun say(text: String): Boolean {
        val request = ChatRequest(UUID.randomUUID().toString(), Chat.clean(text) ?: return false)
        unsent += Unsent(request)
        submit(request)
        return true
    }

    /** Lo manda de nuevo con el mismo identificador: si en realidad había llegado, no se repite. */
    fun retry(message: Unsent) {
        val i = unsent.indexOf(message)
        if (i < 0 || !message.failed) return
        unsent[i] = message.copy(failed = false)
        submit(message.request)
    }

    private fun submit(request: ChatRequest) {
        problem = null
        scope.launch {
            val reason = try {
                if (sendWithRetry(request)) null else "Vas muy rápido. Esperá un poco."
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.w("Chat", "No se pudo mandar", e)
                NOT_SENT
            } ?: return@launch
            // Puede haber llegado aunque se cortara la respuesta.
            val i = unsent.indexOfFirst { it.request.id == request.id }
            if (i < 0) return@launch
            unsent[i] = Unsent(request, failed = true)
            problem = reason.ifEmpty { null }
        }
    }

    private suspend fun sendWithRetry(request: ChatRequest): Boolean =
        try {
            send(request)
        } catch (e: OutdatedException) {
            throw e
        } catch (e: IOException) {
            delay(RETRY_PAUSE)
            send(request)
        }

    private companion object {
        /** Alcanza con lo que dice el mensaje mismo. */
        const val NOT_SENT = ""
        const val RETRY_PAUSE = 1_000L
    }
}
