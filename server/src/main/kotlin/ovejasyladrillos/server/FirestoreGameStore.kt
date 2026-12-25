package ovejasyladrillos.server

import com.google.auth.oauth2.AccessToken
import com.google.auth.oauth2.GoogleCredentials
import com.google.cloud.firestore.DocumentReference
import com.google.cloud.firestore.FieldValue
import com.google.cloud.firestore.Firestore
import com.google.cloud.firestore.FirestoreOptions
import com.google.cloud.firestore.SetOptions
import com.google.cloud.firestore.Transaction
import java.util.Date
import java.util.concurrent.ExecutionException
import kotlin.system.measureTimeMillis
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runInterruptible
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json

/**
 * Las partidas en Firestore:
 * - `games/{id}`: la partida completa. Las reglas no se la dejan leer a nadie.
 * - `games/{id}/views/{uid}`: cómo está la mesa para cada persona.
 * - `games/{id}/views/{uid}/events/{version}`: lo que pasó en cada avance, con la versión en que quedó. Lo que juega la
 *   compu a continuación de una persona va en el mismo, porque se cobra por documento.
 * - `games/{id}/views/{uid}/pause/now`: la votación o la pausa, si alguna vez hubo.
 * - `home/{uid}`: en `paused`, las que están en pausa, por id. Lo demás lo lleva [FirestoreLobbyStore].
 *   En `turns`, cómo está cada una por turnos.
 * - `history/{uid}`: las partidas que terminó cada persona, en un solo documento. Lo demás lo lleva [FirestoreProgressStore].
 * - `ranking/{uid}`: lo que juntó cada persona. Lo lee [FirestoreRankingStore].
 *
 * El contenido va como texto en `data`: lo leen el servidor y la app con las clases de `core`.
 */
class FirestoreGameStore(private val db: Firestore) : GameStore {
    private val histories = db.collection("history")

    override suspend fun <T> transact(gameId: String, decide: (OnlineGame?) -> Decision<T>): T =
        withContext(Dispatchers.IO) {
            val document = db.collection("games").document(gameId)
            try {
                db.runTransaction { transaction ->
                    val saved = transaction.get(document).get().getString("data")
                    val (result, change) = decide(saved?.let { json.decodeFromString<OnlineGame>(it) })
                    if (change != null) transaction.save(document, change)
                    result
                }.get()
            } catch (e: ExecutionException) {
                throw e.cause ?: e
            }
        }

    override suspend fun playedBy(uid: String): List<String> = runInterruptible(Dispatchers.IO) {
        db.collection("games").whereArrayContains("players", uid).select("stateVersion").get().get().documents.map { it.id }
    }

    override suspend fun deleteView(gameId: String, uid: String) {
        runInterruptible(Dispatchers.IO) { db.recursiveDelete(db.document("games/$gameId/views/$uid")).get() }
    }

    override suspend fun overdue(time: Long): List<String> = runInterruptible(Dispatchers.IO) {
        db.collection("games").whereLessThan("nextDeadlineAt", time).orderBy("nextDeadlineAt").limit(MAX_OVERDUE).select("stateVersion")
            .get().get().documents.map { it.id }
    }

    /** Abre la conexión, que es lo que más tarda, para que no la pague la primera jugada. Devuelve cuánto tardó, en ms. */
    suspend fun warmUp(): Long = runInterruptible(Dispatchers.IO) {
        measureTimeMillis { db.collection("system").document("warmup").get().get() }
    }

    private fun Transaction.save(document: DocumentReference, change: GameChange) {
        val game = change.game
        set(document, mapOf("data" to json.encodeToString(game), "stateVersion" to game.state.stateVersion, "nextDeadlineAt" to game.clock.nextAt, "players" to game.people))
        for ((uid, update) in change.updates) {
            val view = document.collection("views").document(uid)
            val version = update.table.view.stateVersion
            set(view, mapOf("data" to json.encodeToString(update.table), "stateVersion" to version))
            update.pause?.let { set(view.collection("pause").document("now"), mapOf("data" to json.encodeToString(it))) }
            if (update.change == null) continue
            // Con ceros adelante, el orden de los nombres es el de los números.
            val events = view.collection("events").document(version.toString().padStart(8, '0'))
            set(events, mapOf("version" to version, "data" to json.encodeToString(update.change)))
        }
        for ((uid, paused) in change.paused) {
            val value = if (paused == null) FieldValue.delete() else json.encodeToString(paused)
            set(db.collection("home").document(uid), mapOf("paused" to mapOf(game.id to value)), SetOptions.merge())
        }
        for ((uid, turn) in change.turns) {
            set(db.collection("home").document(uid), mapOf("turns" to mapOf(game.id to json.encodeToString(turn))), SetOptions.merge())
        }
        for ((uid, result) in change.results) {
            set(histories.document(uid), mapOf("games" to FieldValue.arrayUnion(json.encodeToString(result))), SetOptions.merge())
        }
        for ((uid, score) in change.scores) {
            fun plus(count: Int) = FieldValue.increment(count.toLong())
            // El avatar es el de la última partida: el perfil no llega al servidor.
            val fields = mapOf("points" to plus(score.points), "wins" to plus(score.wins), "games" to plus(score.games), "avatar" to score.avatar)
            set(db.collection("ranking").document(uid), fields, SetOptions.merge())
        }
    }

    companion object {
        /** Cuántas se atienden por vez. Las demás quedan para el próximo barrido. */
        private const val MAX_OVERDUE = 50

        private val json = Json {
            encodeDefaults = true
            ignoreUnknownKeys = true
        }

        /** Usa el emulador si está FIRESTORE_EMULATOR_HOST. */
        fun connect(project: String): Firestore {
            val options = FirestoreOptions.newBuilder().setProjectId(project)
            // Al armar la imagen se conecta con un token inventado: la base lo rechaza, pero quedan cargadas las clases que usa.
            if (System.getenv("SIN_CREDENCIALES") != null) {
                options.setCredentials(GoogleCredentials.create(AccessToken("inventado", Date(Long.MAX_VALUE))))
            }
            return options.build().service
        }
    }
}
