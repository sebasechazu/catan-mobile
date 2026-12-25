package ovejasyladrillos.app.sala

import android.content.Context
import android.util.Log
import com.google.firebase.firestore.DocumentChange
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.Source
import kotlin.coroutines.resumeWithException
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.buffer
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.serialization.json.Json
import ovejasyladrillos.app.BuildConfig
import ovejasyladrillos.app.cuenta.FirebaseIdentity
import ovejasyladrillos.app.partida.GameFeed
import ovejasyladrillos.core.ChatLog
import ovejasyladrillos.core.LobbyView
import ovejasyladrillos.core.OnlineChange
import ovejasyladrillos.core.OnlineTable

/** Avisa al instante cuando cambian las salas y las invitaciones de alguien. */
fun interface HomeFeed {
    fun lobbies(uid: String): Flow<List<LobbyView>>
}

/** Lo que las reglas de Firestore dejan leer: `home/{uid}` y, de cada partida, lo propio. */
class FirestoreFeed private constructor(private val db: FirebaseFirestore) : HomeFeed, GameFeed {
    override fun lobbies(uid: String): Flow<List<LobbyView>> = callbackFlow {
        val listener = db.collection("home").document(uid).addSnapshotListener { document, error ->
            // Sin internet no llega acá: Firestore vuelve a conectarse solo.
            if (error != null) Log.w("Sala", "No se pudo escuchar", error)
            else trySend(parse((document?.get("lobbies") as? Map<*, *>)?.values.orEmpty()))
        }
        awaitClose(listener::remove)
    }

    override suspend fun table(uid: String, game: String): OnlineTable? = suspendCancellableCoroutine { waiting ->
        // Del servidor: la copia del celular puede ser vieja.
        db.document("games/$game/views/$uid").get(Source.SERVER)
            .addOnSuccessListener { found ->
                waiting.resumeWith(runCatching { found.getString("data")?.let { json.decodeFromString(OnlineTable.serializer(), it) } })
            }
            .addOnFailureListener(waiting::resumeWithException)
    }

    override fun changes(uid: String, game: String, version: Long): Flow<OnlineChange> = callbackFlow {
        val listener = db.collection("games/$game/views/$uid/events").whereGreaterThan("version", version).orderBy("version")
            .addSnapshotListener { found, error ->
                if (error != null) close(error)
                else for (change in found!!.documentChanges) {
                    if (change.type != DocumentChange.Type.ADDED) continue
                    trySend(json.decodeFromString(OnlineChange.serializer(), change.document.getString("data")!!))
                }
            }
        awaitClose(listener::remove)
    }.buffer(Channel.UNLIMITED)

    override fun chat(uid: String, game: String): Flow<ChatLog> = callbackFlow {
        val listener = db.document("games/$game/views/$uid/chat/log").addSnapshotListener { document, error ->
            // Sin chat se puede jugar igual.
            if (error != null) Log.w("Chat", "No se pudo escuchar", error)
            else runCatching { document?.getString("data")?.let { json.decodeFromString(ChatLog.serializer(), it) } ?: ChatLog() }
                .onSuccess(::trySend).onFailure { Log.w("Chat", "No se entiende", it) }
        }
        awaitClose(listener::remove)
    }

    companion object {
        private val json = Json { ignoreUnknownKeys = true }

        /** Lo que no se entiende, por ser de una versión más nueva, se saltea. */
        internal fun parse(saved: Collection<Any?>): List<LobbyView> =
            saved.mapNotNull { text -> runCatching { json.decodeFromString(LobbyView.serializer(), text as String) }.getOrNull() }

        fun create(context: Context): FirestoreFeed? {
            val db = FirebaseFirestore.getInstance(FirebaseIdentity.firebaseApp(context) ?: return null)
            if (BuildConfig.EMULATORS) db.useEmulator("localhost", 8085)
            return FirestoreFeed(db)
        }
    }
}
