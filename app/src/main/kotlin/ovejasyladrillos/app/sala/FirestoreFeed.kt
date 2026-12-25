package ovejasyladrillos.app.sala

import android.content.Context
import android.util.Log
import com.google.firebase.firestore.DocumentChange
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.Query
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
import ovejasyladrillos.core.HomeTurn
import ovejasyladrillos.core.LobbyView
import ovejasyladrillos.core.OnlineChange
import ovejasyladrillos.core.OnlineTable
import ovejasyladrillos.core.PausedGame
import ovejasyladrillos.core.TablePause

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
            else trySend(parse((document?.get("lobbies") as? Map<*, *>)?.values.orEmpty(), document?.get("paused") as? Map<*, *>, document?.get("turns") as? Map<*, *>))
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

    override suspend fun past(uid: String, game: String, version: Long, count: Int): List<OnlineChange> = suspendCancellableCoroutine { waiting ->
        db.collection("games/$game/views/$uid/events").whereLessThanOrEqualTo("version", version)
            .orderBy("version", Query.Direction.DESCENDING).limit(count.toLong()).get(Source.SERVER)
            .addOnSuccessListener { found ->
                waiting.resumeWith(runCatching { found.documents.map { json.decodeFromString(OnlineChange.serializer(), it.getString("data")!!) }.reversed() })
            }
            .addOnFailureListener(waiting::resumeWithException)
    }

    override fun chat(uid: String, game: String): Flow<ChatLog> = callbackFlow {
        val listener = db.document("games/$game/views/$uid/chat/log").addSnapshotListener { document, error ->
            // Sin chat se puede jugar igual.
            if (error != null) Log.w("Chat", "No se pudo escuchar", error)
            else runCatching { document?.getString("data")?.let { json.decodeFromString(ChatLog.serializer(), it) } ?: ChatLog() }
                .onSuccess(::trySend).onFailure { Log.w("Chat", "No se entiende", it) }
        }
        awaitClose(listener::remove)
    }

    override fun pause(uid: String, game: String): Flow<TablePause> = callbackFlow {
        val listener = db.document("games/$game/views/$uid/pause/now").addSnapshotListener { document, error ->
            if (error != null) Log.w("Pausa", "No se pudo escuchar", error)
            // La copia del celular puede ser de una votación vieja.
            else if (document != null && !document.metadata.isFromCache) {
                runCatching { document.getString("data")?.let { json.decodeFromString(TablePause.serializer(), it) } }
                    .onSuccess { if (it != null) trySend(it) }.onFailure { Log.w("Pausa", "No se entiende", it) }
            }
        }
        awaitClose(listener::remove)
    }

    companion object {
        private val json = Json { ignoreUnknownKeys = true }

        /** Lo que no se entiende, por ser de una versión más nueva, se saltea. */
        internal fun parse(saved: Collection<Any?>, paused: Map<*, *>? = null, turns: Map<*, *>? = null): List<LobbyView> = saved.mapNotNull { text ->
            runCatching {
                val lobby = json.decodeFromString(LobbyView.serializer(), text as String)
                lobby.copy(
                    paused = (paused?.get(lobby.id) as String?)?.let { json.decodeFromString(PausedGame.serializer(), it) },
                    turn = (turns?.get(lobby.id) as String?)?.let { json.decodeFromString(HomeTurn.serializer(), it) },
                )
            }.getOrNull()
        }

        fun create(context: Context): FirestoreFeed? {
            val db = FirebaseFirestore.getInstance(FirebaseIdentity.firebaseApp(context) ?: return null)
            if (BuildConfig.EMULATORS) db.useEmulator("localhost", 8085)
            return FirestoreFeed(db)
        }
    }
}
