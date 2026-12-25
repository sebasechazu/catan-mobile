package ovejasyladrillos.server

import com.google.cloud.firestore.Firestore
import java.util.concurrent.ExecutionException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

/** Con este tiempo sin señales, en milisegundos, hubo una caída. */
private const val GAP = 3 * 60_000L
private const val MAX_OUTAGES = 50

/** Un rato en que el servidor no dio señales de vida, en milisegundos. [from] es la última que dio, y sirve de identificador. */
@Serializable
data class Outage(val from: Long, val to: Long) {
    /** Cuánto de la caída cayó entre [start] y [end]. */
    fun within(start: Long, end: Long): Long = (minOf(to, end) - maxOf(from, start)).coerceAtLeast(0)
}

/** La última señal de vida del servidor, que da una por minuto, y las últimas caídas. */
@Serializable
data class Pulse(val at: Long, val outages: List<Outage> = emptyList()) {
    /** Las caídas que se conocen en [now], contando la que todavía no se anotó porque el servidor recién vuelve. */
    fun outagesAt(now: Long): List<Outage> = if (now - at >= GAP) outages + Outage(at, now) else outages

    fun beat(now: Long): Pulse = Pulse(maxOf(at, now), outagesAt(now).takeLast(MAX_OUTAGES))
}

interface PulseStore {
    /** Null si nunca dio señales. */
    suspend fun read(): Pulse?

    /** Anota que el servidor está vivo. */
    suspend fun beat(now: Long)
}

/** `system/heartbeat`: un solo documento, porque se escribe una vez por minuto y se cobra por documento. */
class FirestorePulseStore(private val db: Firestore) : PulseStore {
    private val document = db.collection("system").document("heartbeat")

    override suspend fun read(): Pulse? = withContext(Dispatchers.IO) { document.get().get().getString("data")?.let(Json::decodeFromString) }

    override suspend fun beat(now: Long): Unit = withContext(Dispatchers.IO) {
        try {
            db.runTransaction { transaction ->
                val old = transaction.get(document).get().getString("data")?.let { Json.decodeFromString<Pulse>(it) }
                transaction.set(document, mapOf("data" to Json.encodeToString(old?.beat(now) ?: Pulse(now))))
            }.get()
        } catch (e: ExecutionException) {
            throw e.cause ?: e
        }
    }
}
