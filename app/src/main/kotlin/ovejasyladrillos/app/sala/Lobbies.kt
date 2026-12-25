package ovejasyladrillos.app.sala

import android.util.Log
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import ovejasyladrillos.app.version.explain
import ovejasyladrillos.core.LobbyAction
import ovejasyladrillos.core.LobbyResponse
import ovejasyladrillos.core.LobbyResult
import ovejasyladrillos.core.LobbyView
import ovejasyladrillos.core.NewLobby
import ovejasyladrillos.core.PausedGame

/** Las salas en el servidor. Si no se puede consultar, tira un error de red. */
interface LobbyApi {
    fun createLobby(token: String, lobby: NewLobby): LobbyResponse

    fun act(token: String, lobby: String, action: LobbyAction): LobbyResponse

    /** La sala de un link. Null si ya no sirve. */
    fun findLobby(token: String, id: String): LobbyView?

    /** Abre la revancha de una partida terminada, o entra si ya la abrió otro. */
    fun rematch(token: String, game: String): LobbyResponse
}

/** La sala en la que está la persona y las que la esperan. Lo que cambia llega solo por [listen]. */
class Lobbies(
    private val api: LobbyApi,
    private val feed: HomeFeed,
    private val now: () -> Long = System::currentTimeMillis,
    /** Antes de empezar algo nuevo. Si devuelve false, ya avisó por qué. */
    private val canStart: () -> Boolean = { true },
    private val token: suspend () -> String,
) {
    private var all by mutableStateOf(emptyList<LobbyView>())

    /** Donde está sentada. Null si no está en ninguna. */
    val current: LobbyView?
        get() = open.filter { it.you != null }.maxByOrNull { it.expiresAt }

    /** La invitación más nueva sin contestar. */
    val invitation: LobbyView?
        get() = open.filter { it.you == null }.maxByOrNull { it.expiresAt }

    /** Quién propone la revancha de [game], si alguien ya la abrió. */
    fun rematchHost(game: String): String? = open.find { it.rematchOf == game && it.you == null }?.seats?.first()?.name

    /** La partida online en la que juega. Sigue acá hasta que la deja de ver terminada. Una en pausa no ocupa lugar. */
    val playing: LobbyView?
        get() = all.filter { it.hasStarted && it.you != null && it.paused == null }.maxByOrNull { it.expiresAt }

    /** Las que están en pausa, primero la que se cierra antes. */
    val paused: List<LobbyView>
        get() = all.filter { it.hasStarted && it.you != null && it.paused != null }.sortedBy { it.paused!!.closesAt }

    /** Las propuestas de seguir una partida que ya contestó que no. */
    private var dismissed by mutableStateOf(emptySet<Pair<String, PausedGame>>())

    /** Una partida en pausa que otro está esperando para seguir. */
    val proposal: LobbyView?
        get() = paused.find { game ->
            game.paused!!.isProposed(now()) && game.paused!!.proposedBy != game.seats[game.you!!].name && (game.id to game.paused!!) !in dismissed
        }

    fun dismiss(game: LobbyView) {
        dismissed += game.id to game.paused!!
    }

    // El servidor cierra las vencidas cuando alguien las toca: hasta entonces pueden seguir guardadas.
    private val open: List<LobbyView>
        get() = all.filter { !it.hasStarted && it.expiresAt > now() }

    var isBusy by mutableStateOf(false)
        private set

    /** Lo último que no salió, para mostrarlo. */
    var problem by mutableStateOf<String?>(null)
        private set

    /** La que empezó mientras se la miraba. */
    var started by mutableStateOf<LobbyView?>(null)
        private set

    /** Escucha hasta que se cancele. */
    suspend fun listen(uid: String) = feed.lobbies(uid).collect { new ->
        val before = current
        all = new
        new.find { it.id == before?.id && it.hasStarted }?.let { started = it }
    }

    fun clearStarted() {
        started = null
    }

    /** La sala de un link. Null si ya no sirve. Si no hay conexión, tira un error de red. */
    suspend fun find(id: String): LobbyView? {
        val token = token()
        return withContext(Dispatchers.IO) { api.findLobby(token, id) }
    }

    suspend fun create(lobby: NewLobby): Boolean = canStart() && attempt { api.createLobby(it, lobby) }

    suspend fun rematch(game: String): Boolean = canStart() && attempt { api.rematch(it, game) }

    suspend fun act(lobby: LobbyView, action: LobbyAction): Boolean =
        (action is LobbyAction.Leave || canStart()) && attempt { api.act(it, lobby.id, action) }

    /** Termina de crear una partida que quedó a medias, o deja de ver una terminada. Si falla no avisa: se puede repetir. */
    suspend fun finish(id: String, action: LobbyAction) {
        try {
            val token = token()
            withContext(Dispatchers.IO) { api.act(token, id, action) }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.w("Sala", "No se pudo", e)
        }
    }

    fun clearProblem() {
        problem = null
    }

    private suspend fun attempt(request: (token: String) -> LobbyResponse): Boolean {
        if (isBusy) return false
        isBusy = true
        problem = null
        try {
            val token = token()
            val result = withContext(Dispatchers.IO) { request(token) }.result
            problem = result.explain()
            return result == LobbyResult.OK
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.w("Sala", "No se pudo", e)
            problem = e.explain("No se pudo conectar. Fijate si tenés internet.")
            return false
        } finally {
            isBusy = false
        }
    }

    private fun LobbyResult.explain(): String? = when (this) {
        LobbyResult.OK -> null
        LobbyResult.CLOSED -> "Esa sala ya se cerró o ya empezó."
        LobbyResult.FULL -> "Ya no queda lugar."
        LobbyResult.NOT_HOST -> "Eso lo hace quien manda en la sala."
        LobbyResult.NOT_FRIENDS -> "Solo podés invitar a tus amigos."
        LobbyResult.TAKEN -> "Ya lo eligió otro."
        LobbyResult.NOT_READY -> "Todavía faltan jugadores."
        LobbyResult.AWAY -> "Alguno no tiene la sala abierta."
    }
}
