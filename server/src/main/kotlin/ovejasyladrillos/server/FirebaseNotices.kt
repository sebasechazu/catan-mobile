package ovejasyladrillos.server

import com.google.auth.oauth2.GoogleCredentials
import com.google.cloud.firestore.Firestore
import java.io.IOException
import java.net.URI
import java.net.http.HttpClient
import java.net.http.HttpRequest
import java.net.http.HttpResponse
import java.security.MessageDigest
import java.time.Duration
import java.util.HexFormat
import java.util.concurrent.ExecutionException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runInterruptible
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import kotlinx.serialization.json.putJsonObject
import org.slf4j.LoggerFactory
import ovejasyladrillos.core.Notice

/** En `devices/{huella del token}`: de quién es cada celular. No los lee nadie más que el servidor. */
class FirestoreDeviceStore(private val db: Firestore) : DeviceStore {
    private val devices = db.collection("devices")

    override suspend fun add(uid: String, token: String) {
        io { devices.document(token.key()).set(mapOf("uid" to uid, "token" to token, "seenAt" to System.currentTimeMillis())).get() }
    }

    override suspend fun remove(uid: String, token: String) {
        val device = devices.document(token.key())
        io { db.runTransaction { if (it.get(device).get().getString("uid") == uid) it.delete(device) }.get() }
    }

    override suspend fun of(uid: String): List<String> = io { devices.whereEqualTo("uid", uid).limit(MAX_DEVICES).get().get().documents.map { it.getString("token")!! } }

    override suspend fun forget(uid: String) {
        io {
            val found = devices.whereEqualTo("uid", uid).get().get().documents
            if (found.isNotEmpty()) db.batch().apply { found.forEach { delete(it.reference) } }.commit().get()
        }
    }

    private fun String.key(): String = HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(toByteArray()))

    private suspend fun <T> io(action: () -> T): T = runInterruptible(Dispatchers.IO) {
        try {
            action()
        } catch (e: ExecutionException) {
            throw e.cause ?: e
        }
    }

    private companion object {
        /** A cuántos celulares de la misma persona se avisa. */
        const val MAX_DEVICES = 10
    }
}

/** Manda por Firebase Cloud Messaging. Van solo los datos: el texto lo arma la app, que decide si hace falta mostrarlo. */
internal class CloudNoticeSender(project: String, private val token: () -> String) : NoticeSender {
    private val url = URI("https://fcm.googleapis.com/v1/projects/$project/messages:send")
    private val http = HttpClient.newBuilder().connectTimeout(TIMEOUT).build()

    override suspend fun send(token: String, notice: Notice, seconds: Long): Boolean = runInterruptible(Dispatchers.IO) {
        val request = HttpRequest.newBuilder(url)
            .timeout(TIMEOUT)
            .header("Authorization", "Bearer ${this.token()}")
            .header("Content-Type", "application/json")
            .POST(HttpRequest.BodyPublishers.ofString(messageFor(token, notice, seconds)))
            .build()
        val response = http.send(request, HttpResponse.BodyHandlers.ofString())
        when {
            response.statusCode() in 200..299 -> true
            "UNREGISTERED" in response.body() -> false
            else -> throw IOException("FCM contestó ${response.statusCode()}: ${response.body()}")
        }
    }

    companion object {
        private val TIMEOUT: Duration = Duration.ofSeconds(3)
        private val log = LoggerFactory.getLogger(CloudNoticeSender::class.java)

        /** En una computadora de desarrollo no hay a quién mandarle: queda anotado. */
        fun fromEnvironment(project: String): NoticeSender {
            if (System.getenv("K_SERVICE") == null) return NoticeSender { _, notice, seconds ->
                log.info("Aviso por $seconds s: ${Json.encodeToString(notice)}")
                true
            }
            val credentials by lazy { GoogleCredentials.getApplicationDefault().createScoped("https://www.googleapis.com/auth/firebase.messaging") }
            return CloudNoticeSender(project) {
                synchronized(credentials) {
                    credentials.refreshIfExpired()
                    credentials.accessToken!!.tokenValue
                }
            }
        }
    }
}

internal fun messageFor(token: String, notice: Notice, seconds: Long): String = buildJsonObject {
    putJsonObject("message") {
        put("token", token)
        putJsonObject("data") { put(Notice.KEY, Json.encodeToString(notice)) }
        putJsonObject("android") {
            // Sin esto, con el celular quieto llegaría cuando Android quiera.
            put("priority", "HIGH")
            put("ttl", "${seconds}s")
        }
    }
}.toString()
