package ovejasyladrillos.server

import com.google.auth.oauth2.GoogleCredentials
import java.io.IOException
import java.net.URI
import java.net.http.HttpClient
import java.net.http.HttpRequest
import java.net.http.HttpResponse
import java.time.Duration
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runInterruptible
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import ovejasyladrillos.core.Presence

/** Quién está conectado a cada sala. La partida que sale de ella usa la misma. */
interface PresenceStore {
    /** Deja entrar a [joined], que son nombres por uid, y saca a [left]. */
    suspend fun update(room: String, joined: Map<String, String>, left: Map<String, String>)

    suspend fun close(room: String)

    /** Por nombre. Null si no se sabe. */
    suspend fun read(room: String): Map<String, Presence>?
}

/** Para una computadora de desarrollo sin Realtime Database. */
object NoPresence : PresenceStore {
    override suspend fun update(room: String, joined: Map<String, String>, left: Map<String, String>) = Unit
    override suspend fun close(room: String) = Unit
    override suspend fun read(room: String): Map<String, Presence>? = null
}

/**
 * En Realtime Database: `rooms/{sala}/{uid}` dice con qué nombre puede avisar cada uno, y en `presence/{sala}/{nombre}`
 * avisa la app. Así las demás personas ven nombres y nunca un uid.
 */
internal class RealtimePresenceStore(private val url: String, private val namespace: String?, private val token: () -> String) : PresenceStore {
    private val http = HttpClient.newBuilder().connectTimeout(TIMEOUT).build()

    override suspend fun update(room: String, joined: Map<String, String>, left: Map<String, String>) {
        if (joined.isEmpty() && left.isEmpty()) return
        patch(
            joined.entries.associate { (uid, name) -> "rooms/$room/$uid" to JsonPrimitive(name) } +
                left.keys.associate { "rooms/$room/$it" to JsonNull } +
                // Si volviera a entrar, una conexión vieja lo mostraría conectado para siempre.
                left.values.associate { "presence/$room/$it" to JsonNull },
        )
    }

    override suspend fun close(room: String) = patch(mapOf("rooms/$room" to JsonNull, "presence/$room" to JsonNull))

    override suspend fun read(room: String): Map<String, Presence> =
        JSON.decodeFromString<Map<String, Presence>?>(send("presence/$room") { GET() }).orEmpty()

    private suspend fun patch(changes: Map<String, JsonElement>) {
        send("") { method("PATCH", HttpRequest.BodyPublishers.ofString(JsonObject(changes).toString())) }
    }

    private suspend fun send(path: String, method: HttpRequest.Builder.() -> Unit): String = runInterruptible(Dispatchers.IO) {
        val request = HttpRequest.newBuilder(URI("$url/$path.json" + namespace?.let { "?ns=$it" }.orEmpty()))
            .timeout(TIMEOUT)
            .header("Authorization", "Bearer ${token()}")
            .header("Content-Type", "application/json")
            .apply(method)
            .build()
        val response = http.send(request, HttpResponse.BodyHandlers.ofString())
        if (response.statusCode() !in 200..299) throw IOException("Realtime Database contestó ${response.statusCode()}: ${response.body()}")
        response.body()
    }

    companion object {
        private val TIMEOUT: Duration = Duration.ofSeconds(5)
        private val JSON = Json { ignoreUnknownKeys = true }

        /** El emulador si está prendido; si no, la base de `DATABASE_URL`, que en Cloud Run tiene que estar. */
        fun fromEnvironment(project: String): PresenceStore {
            val isCloud = System.getenv("K_SERVICE") != null
            System.getenv("FIREBASE_DATABASE_EMULATOR_HOST")?.let {
                check(!isCloud) { "El emulador de la presencia no se usa en Cloud Run" }
                return RealtimePresenceStore("http://$it", "$project-default-rtdb") { "owner" }
            }
            val url = System.getenv("DATABASE_URL") ?: run {
                check(!isCloud) { "Falta DATABASE_URL" }
                return NoPresence
            }
            val credentials by lazy {
                GoogleCredentials.getApplicationDefault()
                    .createScoped("https://www.googleapis.com/auth/firebase.database", "https://www.googleapis.com/auth/userinfo.email")
            }
            return RealtimePresenceStore(url.trimEnd('/'), null) {
                credentials.refreshIfExpired()
                credentials.accessToken!!.tokenValue
            }
        }
    }
}
