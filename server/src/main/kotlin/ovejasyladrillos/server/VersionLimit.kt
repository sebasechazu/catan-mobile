package ovejasyladrillos.server

import java.io.IOException
import java.net.URI
import java.net.http.HttpClient
import java.net.http.HttpRequest
import java.net.http.HttpResponse
import java.time.Duration
import java.time.Instant
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runInterruptible
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.int
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import org.slf4j.LoggerFactory
import ovejasyladrillos.core.GameState

/**
 * Hasta cuándo sirve la versión anterior de la app. Lo dice latest.json, que es lo mismo que lee la app: se publica
 * después que el servidor, y hasta entonces no hay plazo. [read] devuelve su texto.
 */
class VersionLimit(private val protocol: Int = GameState.RULES_VERSION, private val clock: () -> Long = System::currentTimeMillis, private val read: suspend () -> String) {
    private val log = LoggerFactory.getLogger(VersionLimit::class.java)
    private val lock = Mutex()
    private var endsAt: Long? = null
    private var nextLook = 0L

    /** Si no se puede leer, vale lo último que se supo: ante la duda, se deja jugar. */
    suspend fun isOver(): Boolean = lock.withLock {
        val now = clock()
        if (now >= nextLook) {
            nextLook = now + PAUSE
            try {
                val latest = Json.parseToJsonElement(read()).jsonObject
                val until = Instant.parse(latest.getValue("protocoloAnteriorHasta").jsonPrimitive.content).toEpochMilli()
                endsAt = until.takeIf { latest.getValue("protocolVersion").jsonPrimitive.int == protocol }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                log.warn("No se pudo leer el plazo de la versión anterior", e)
            }
        }
        endsAt?.let { now >= it } == true
    }

    companion object {
        /** Cada cuánto se vuelve a leer. Solo se lee si llama una app con la versión anterior. */
        private const val PAUSE = 10 * 60_000L
        private const val PUBLISHED = "https://ovejas-y-ladrillos.web.app/latest.json"
        private val TIMEOUT: Duration = Duration.ofSeconds(3)

        /** En una computadora de desarrollo no hay plazo, salvo que se diga con `LATEST_URL` dónde leerlo. */
        fun fromEnvironment(): VersionLimit? {
            val url = System.getenv("LATEST_URL") ?: PUBLISHED.takeIf { System.getenv("K_SERVICE") != null } ?: return null
            val http = HttpClient.newBuilder().connectTimeout(TIMEOUT).build()
            val request = HttpRequest.newBuilder(URI(url)).timeout(TIMEOUT).build()
            return VersionLimit {
                val response = runInterruptible(Dispatchers.IO) { http.send(request, HttpResponse.BodyHandlers.ofString()) }
                if (response.statusCode() != 200) throw IOException("latest.json contestó ${response.statusCode()}")
                response.body()
            }
        }
    }
}
