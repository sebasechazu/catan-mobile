package ovejasyladrillos.server

import com.google.cloud.firestore.FieldValue
import com.google.cloud.firestore.Firestore
import com.google.cloud.firestore.SetOptions
import java.time.Clock
import java.time.LocalDate
import java.time.ZoneId
import java.util.concurrent.ExecutionException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import ovejasyladrillos.core.AccountProgress
import ovejasyladrillos.core.PlayerHistory
import ovejasyladrillos.core.PlayerProgress
import ovejasyladrillos.core.ProgressUpload

interface ProgressStore {
    /** Lee el progreso de [uid], guarda lo que devuelva [change] y lo devuelve. Puede llamar a [change] más de una vez. */
    suspend fun update(uid: String, change: (AccountProgress) -> AccountProgress): AccountProgress

    suspend fun delete(uid: String)
}

/** El progreso de cada cuenta. Las partidas online las anota [GameStore]; acá se suman las que se jugaron en el celular. */
class ProgressService(private val store: ProgressStore, private val clock: Clock = Clock.systemUTC()) {
    /** Suma lo que manda la app, si manda algo, y acredita lo que se pueda hoy. */
    suspend fun sync(uid: String, upload: ProgressUpload): PlayerProgress {
        val today = LocalDate.ofInstant(clock.instant(), ARGENTINA).toEpochDay()
        // Lo que dice la app no puede pasar por online.
        val games = ProgressUpload(upload.guest.map { it.copy(online = false) }, upload.games.map { it.copy(online = false) })
        return store.update(uid) { it.after(games, today) }.let { PlayerProgress(it.history, it.pendingXp) }
    }

    suspend fun forget(uid: String) = store.delete(uid)

    private companion object {
        val ARGENTINA: ZoneId = ZoneId.of("America/Argentina/Buenos_Aires")
    }
}

/** En `history/{uid}`, donde [FirestoreGameStore] agrega las partidas online. */
class FirestoreProgressStore(private val db: Firestore) : ProgressStore {
    override suspend fun update(uid: String, change: (AccountProgress) -> AccountProgress): AccountProgress = withContext(Dispatchers.IO) {
        val document = db.collection("history").document(uid)
        try {
            db.runTransaction { transaction ->
                val saved = transaction.get(document).get()
                val before = AccountProgress(
                    history = PlayerHistory((saved.get("games") as List<*>?).orEmpty().map { json.decodeFromString(it as String) }),
                    pendingXp = saved.getLong("pendingXp")?.toInt() ?: 0,
                    creditDay = saved.getLong("creditDay") ?: 0,
                    creditedXp = saved.getLong("creditedXp")?.toInt() ?: 0,
                    hadGuest = saved.getBoolean("hadGuest") ?: false,
                )
                val after = change(before)
                if (after != before) {
                    val fields = mutableMapOf<String, Any>(
                        "pendingXp" to after.pendingXp, "creditDay" to after.creditDay, "creditedXp" to after.creditedXp, "hadGuest" to after.hadGuest,
                    )
                    val new = after.history.games - before.history.games.toSet()
                    if (new.isNotEmpty()) fields["games"] = FieldValue.arrayUnion(*new.map { json.encodeToString(it) }.toTypedArray())
                    transaction.set(document, fields, SetOptions.merge())
                }
                after
            }.get()
        } catch (e: ExecutionException) {
            throw e.cause ?: e
        }
    }

    override suspend fun delete(uid: String) {
        withContext(Dispatchers.IO) { db.collection("history").document(uid).delete().get() }
    }

    private companion object {
        val json = Json {
            encodeDefaults = true
            ignoreUnknownKeys = true
        }
    }
}
