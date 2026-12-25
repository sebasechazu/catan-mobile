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
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put

/** Con qué cuenta de Google entra cada uno. */
fun interface IdentityStore {
    /** Si ya no está, no hace nada. */
    suspend fun delete(uid: String)
}

/** Borra una cuenta y todo lo suyo. Si se corta en el medio, pedirlo de nuevo sigue con lo que falte. */
class AccountDeletion(
    private val accounts: AccountStore,
    private val friends: FriendService,
    private val lobbies: LobbyService,
    private val games: GameService,
    private val chats: ChatService,
    private val progress: ProgressService,
    private val ranking: RankingService,
    private val identities: IdentityStore,
    private val notices: NoticeService? = null,
) {
    suspend fun delete(uid: String) {
        // Primero el nombre: sin él nadie más la puede agregar ni invitar mientras se borra lo demás.
        accounts.delete(uid)
        notices?.forget(uid)
        friends.forget(uid)
        // Antes que las partidas, para que no empiece una nueva después de haberlas revisado.
        lobbies.forget(uid)
        // Antes que las partidas: ahí se borra la copia de lo que leía.
        chats.forget(uid)
        games.forget(uid)
        progress.forget(uid)
        // Después que las partidas: una que termina ya no le suma nada.
        ranking.forget(uid)
        // Al final: sin esto no podría volver a pedirlo.
        identities.delete(uid)
    }
}

/** Las cuentas de Firebase. */
internal class FirebaseIdentityStore(project: String, host: String, private val token: () -> String) : IdentityStore {
    private val url = URI("$host/v1/projects/$project/accounts:delete")
    private val http = HttpClient.newBuilder().connectTimeout(TIMEOUT).build()

    override suspend fun delete(uid: String) = runInterruptible(Dispatchers.IO) {
        val request = HttpRequest.newBuilder(url)
            .timeout(TIMEOUT)
            .header("Authorization", "Bearer ${token()}")
            .header("Content-Type", "application/json")
            .POST(HttpRequest.BodyPublishers.ofString(buildJsonObject { put("localId", uid) }.toString()))
            .build()
        val response = http.send(request, HttpResponse.BodyHandlers.ofString())
        if (response.statusCode() !in 200..299 && "USER_NOT_FOUND" !in response.body()) {
            throw IOException("Firebase contestó ${response.statusCode()}: ${response.body()}")
        }
    }

    companion object {
        private val TIMEOUT: Duration = Duration.ofSeconds(5)

        /** El emulador si está prendido, que en Cloud Run no puede estar. */
        fun fromEnvironment(project: String): IdentityStore {
            System.getenv("FIREBASE_AUTH_EMULATOR_HOST")?.let {
                check(System.getenv("K_SERVICE") == null) { "El emulador de cuentas no se usa en Cloud Run" }
                return FirebaseIdentityStore(project, "http://$it/identitytoolkit.googleapis.com") { "owner" }
            }
            val credentials by lazy { GoogleCredentials.getApplicationDefault().createScoped("https://www.googleapis.com/auth/cloud-platform") }
            return FirebaseIdentityStore(project, "https://identitytoolkit.googleapis.com") {
                credentials.refreshIfExpired()
                credentials.accessToken!!.tokenValue
            }
        }
    }
}
