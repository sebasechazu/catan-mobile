package ovejasyladrillos.server

import com.auth0.jwk.JwkProvider
import com.auth0.jwk.JwkProviderBuilder
import com.google.auth.oauth2.GoogleCredentials
import java.io.IOException
import java.net.URI
import java.net.http.HttpClient
import java.net.http.HttpRequest
import java.net.http.HttpResponse
import java.time.Duration
import java.time.Instant
import java.time.temporal.ChronoUnit
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runInterruptible
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import kotlinx.serialization.json.putJsonObject

/**
 * Cómo llaman Cloud Tasks y Cloud Scheduler a este servidor.
 * [queue] es el nombre completo de la cola, [account] la cuenta de servicio con la que llaman y [url] la de este servidor.
 */
internal data class CloudAlarmConfig(val queue: String, val account: String, val url: String) {
    companion object {
        /** En Cloud Run tiene que estar todo: sin despertador, los turnos no vencerían. */
        fun fromEnvironment(): CloudAlarmConfig? {
            if (System.getenv("K_SERVICE") == null) return null
            fun read(name: String) = checkNotNull(System.getenv(name)) { "Falta $name" }
            return CloudAlarmConfig(read("TASKS_QUEUE"), read("TASKS_ACCOUNT"), read("SERVICE_URL"))
        }
    }
}

/** Crea una tarea de Cloud Tasks, que llama a `/internal/games/{id}/expire` a la hora indicada. */
internal class CloudTasksAlarm(private val config: CloudAlarmConfig) : Alarm {
    private val http = HttpClient.newBuilder().connectTimeout(TIMEOUT).build()
    private val credentials by lazy {
        GoogleCredentials.getApplicationDefault().createScoped("https://www.googleapis.com/auth/cloud-platform")
    }

    override suspend fun set(gameId: String, at: Long) = runInterruptible(Dispatchers.IO) {
        credentials.refreshIfExpired()
        val request = HttpRequest.newBuilder(URI("https://cloudtasks.googleapis.com/v2/${config.queue}/tasks"))
            .timeout(TIMEOUT)
            .header("Authorization", "Bearer ${credentials.accessToken!!.tokenValue}")
            .header("Content-Type", "application/json")
            .POST(HttpRequest.BodyPublishers.ofString(taskFor(config, gameId, at)))
            .build()
        val response = http.send(request, HttpResponse.BodyHandlers.ofString())
        if (response.statusCode() !in 200..299) throw IOException("Cloud Tasks contestó ${response.statusCode()}: ${response.body()}")
    }

    private companion object {
        val TIMEOUT: Duration = Duration.ofSeconds(5)
    }
}

internal fun taskFor(config: CloudAlarmConfig, gameId: String, at: Long): String = buildJsonObject {
    putJsonObject("task") {
        // Para arriba: si sonara antes de tiempo no habría nada vencido.
        put("scheduleTime", Instant.ofEpochMilli(at + 999).truncatedTo(ChronoUnit.SECONDS).toString())
        putJsonObject("httpRequest") {
            put("httpMethod", "POST")
            put("url", "${config.url}/internal/games/$gameId/expire")
            putJsonObject("oidcToken") {
                put("serviceAccountEmail", config.account)
                put("audience", config.url)
            }
        }
    }
}.toString()

/** Controla que llame la cuenta de servicio de las tareas y no otra. */
internal fun taskTokens(config: CloudAlarmConfig, keys: JwkProvider = googleAccountKeys()) = TokenVerifier {
    verifier(keys, "https://accounts.google.com") {
        withAudience(config.url)
        withClaim("email", config.account)
        withClaim("email_verified", true)
    }
}

private fun googleAccountKeys(): JwkProvider =
    JwkProviderBuilder(URI("https://www.googleapis.com/oauth2/v3/certs").toURL())
        .cached(10, 6, TimeUnit.HOURS)
        .rateLimited(10, 1, TimeUnit.MINUTES)
        .build()
