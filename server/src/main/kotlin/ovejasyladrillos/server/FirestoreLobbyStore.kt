package ovejasyladrillos.server

import com.google.cloud.Timestamp
import com.google.cloud.firestore.FieldValue
import com.google.cloud.firestore.Firestore
import com.google.cloud.firestore.SetOptions
import java.util.concurrent.ExecutionException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json

/**
 * Las salas en Firestore:
 * - `lobbies/{id}`: la sala completa. No la lee nadie más que el servidor.
 * - `home/{uid}`: en `lobbies`, las salas y las invitaciones de cada persona, por id. Es un solo documento, así la app
 *   se entera de todo escuchando uno.
 */
class FirestoreLobbyStore(private val db: Firestore) : LobbyStore {
    override suspend fun <T> transact(id: String, decide: (Lobby?) -> Pair<T, LobbyChange?>): T = withContext(Dispatchers.IO) {
        val document = db.collection("lobbies").document(id)
        try {
            db.runTransaction { transaction ->
                val saved = transaction.get(document).get().getString("data")
                val (result, change) = decide(saved?.let { json.decodeFromString<Lobby>(it) })
                if (change != null) {
                    if (change.lobby == null) transaction.delete(document) else transaction.set(document, change.lobby.toDocument())
                    for ((uid, view) in change.views) {
                        val value = if (view == null) FieldValue.delete() else json.encodeToString(view)
                        transaction.set(db.collection("home").document(uid), mapOf("lobbies" to mapOf(id to value)), SetOptions.merge())
                    }
                }
                result
            }.get()
        } catch (e: ExecutionException) {
            throw e.cause ?: e
        }
    }

    override suspend fun seenBy(uid: String): Set<String> = withContext(Dispatchers.IO) {
        (db.collection("home").document(uid).get().get().get("lobbies") as Map<*, *>?).orEmpty().keys.mapTo(mutableSetOf()) { it as String }
    }

    override suspend fun deleteViews(uid: String) {
        withContext(Dispatchers.IO) { db.collection("home").document(uid).delete().get() }
    }

    private fun Lobby.toDocument(): Map<String, Any> {
        val data = mapOf("data" to json.encodeToString(this))
        // Para el barrido que cierra las vencidas. La que empezó ya no vence.
        return if (hasStarted) data
        else data + mapOf("nextDeadlineAt" to Timestamp.ofTimeMicroseconds(expiresAt * 1000), "deadlineKind" to "lobby")
    }

    private companion object {
        val json = Json {
            encodeDefaults = true
            ignoreUnknownKeys = true
        }
    }
}
