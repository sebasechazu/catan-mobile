package ovejasyladrillos.server

import com.google.cloud.firestore.Firestore
import java.util.concurrent.ExecutionException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import ovejasyladrillos.core.ChatLog

/**
 * El chat en Firestore:
 * - `games/{id}/chat/log`: los últimos mensajes. No lo lee nadie más que el servidor.
 * - `games/{id}/views/{uid}/chat/log`: la copia que escucha cada persona. Va con lo demás que ve, así la protege la misma
 *   regla y se borra junto con su cuenta. Una lista compartida tendría que decir los uid de quienes la leen.
 */
class FirestoreChatStore(private val db: Firestore) : ChatStore {
    override suspend fun change(gameId: String, readers: List<String>, decide: (ChatLog) -> ChatLog?) = withContext(Dispatchers.IO) {
        val document = db.document("games/$gameId/chat/log")
        try {
            db.runTransaction { transaction ->
                val saved = transaction.get(document).get().getString("data")
                val log = decide(saved?.let { json.decodeFromString<ChatLog>(it) } ?: ChatLog())
                if (log != null) {
                    val data = mapOf("data" to json.encodeToString(log))
                    transaction.set(document, data)
                    for (uid in readers) transaction.set(db.document("games/$gameId/views/$uid/chat/log"), data)
                }
            }.get()
        } catch (e: ExecutionException) {
            throw e.cause ?: e
        }
        Unit
    }

    private companion object {
        val json = Json { ignoreUnknownKeys = true }
    }
}
