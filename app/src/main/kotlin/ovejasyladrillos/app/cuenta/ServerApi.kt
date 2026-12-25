package ovejasyladrillos.app.cuenta

import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
import kotlinx.serialization.DeserializationStrategy
import kotlinx.serialization.json.Json
import ovejasyladrillos.app.amigos.FriendsApi
import ovejasyladrillos.app.avisos.DeviceApi
import ovejasyladrillos.app.partida.PlayApi
import ovejasyladrillos.app.sala.LobbyApi
import ovejasyladrillos.app.version.OutdatedException
import ovejasyladrillos.core.Account
import ovejasyladrillos.core.ChatRequest
import ovejasyladrillos.core.DeviceUpdate
import ovejasyladrillos.core.FriendLink
import ovejasyladrillos.core.FriendList
import ovejasyladrillos.core.FriendRequest
import ovejasyladrillos.core.FriendRequestResult
import ovejasyladrillos.core.GameState
import ovejasyladrillos.core.LobbyAction
import ovejasyladrillos.core.LobbyResponse
import ovejasyladrillos.core.LobbyView
import ovejasyladrillos.core.NewLobby
import ovejasyladrillos.core.PauseAction
import ovejasyladrillos.core.PauseRequest
import ovejasyladrillos.core.PauseResponse
import ovejasyladrillos.core.PauseResult
import ovejasyladrillos.core.PlayRequest
import ovejasyladrillos.core.PlayResult
import ovejasyladrillos.core.PlayerProgress
import ovejasyladrillos.core.Ranking
import ovejasyladrillos.core.ProgressUpload

/** Lo que el servidor sabe de la cuenta. Si no se puede consultar, tira [IOException]. */
interface AccountApi {
    fun me(token: String): Account

    /** Devuelve false si el nombre ya es de otra persona. */
    fun rename(token: String, name: String): Boolean

    /** Borra la cuenta y todo lo suyo. */
    fun delete(token: String)
}

/** El progreso de la cuenta. Si no se puede consultar, tira [IOException]. */
interface ProgressApi {
    /** Manda lo jugado contra la compu, si hay algo, y devuelve cómo quedó la cuenta. */
    fun sync(token: String, upload: ProgressUpload): PlayerProgress
}

/** El servidor, por la red. Hay que llamarlo fuera del hilo de la pantalla. */
class ServerApi(private val url: String, private val clock: ServerClock, private val onOutdated: () -> Unit) : AccountApi, ProgressApi, FriendsApi, LobbyApi, PlayApi, DeviceApi {
    override fun me(token: String): Account = request("GET", "/me", token).read(Account.serializer())

    override fun rename(token: String, name: String): Boolean =
        request("PUT", "/me/username", token, account(name), HttpURLConnection.HTTP_CONFLICT).code == HttpURLConnection.HTTP_OK

    override fun delete(token: String) {
        request("DELETE", "/me", token)
    }

    override fun device(token: String, device: String, isActive: Boolean) {
        request("POST", "/me/devices", token, json.encodeToString(DeviceUpdate.serializer(), DeviceUpdate(device, isActive)))
    }

    override fun friends(token: String): FriendList = request("GET", "/friends", token).read(FriendList.serializer())

    override fun ranking(token: String): Ranking = request("GET", "/ranking", token).read(Ranking.serializer())

    override fun ask(token: String, name: String): FriendRequest =
        request("POST", "/friends", token, account(name)).read(FriendRequestResult.serializer()).result

    override fun accept(token: String, name: String) {
        // 404: la otra persona la retiró. Al volver a pedir la lista ya no está.
        request("POST", "/friends/$name/accept", token, allowed = intArrayOf(HttpURLConnection.HTTP_NOT_FOUND))
    }

    override fun remove(token: String, name: String) {
        request("DELETE", "/friends/$name", token)
    }

    override fun createLink(token: String): FriendLink = request("POST", "/friend-links", token).read(FriendLink.serializer())

    override fun linkOwner(token: String, link: String): String? =
        request("GET", "/friend-links/$link", token, allowed = intArrayOf(HttpURLConnection.HTTP_NOT_FOUND))
            .takeIf { it.code == HttpURLConnection.HTTP_OK }?.read(Account.serializer())?.username

    override fun useLink(token: String, link: String): FriendRequest =
        request("POST", "/friend-links/$link", token).read(FriendRequestResult.serializer()).result

    override fun findLobby(token: String, id: String): LobbyView? =
        request("GET", "/lobbies/$id", token, allowed = intArrayOf(HttpURLConnection.HTTP_NOT_FOUND))
            .takeIf { it.code == HttpURLConnection.HTTP_OK }?.read(LobbyView.serializer())

    override fun rematch(token: String, game: String): LobbyResponse =
        request("POST", "/games/$game/rematch", token).read(LobbyResponse.serializer())

    override fun createLobby(token: String, lobby: NewLobby): LobbyResponse =
        request("POST", "/lobbies", token, json.encodeToString(NewLobby.serializer(), lobby)).read(LobbyResponse.serializer())

    override fun act(token: String, lobby: String, action: LobbyAction): LobbyResponse =
        request("POST", "/lobbies/$lobby/actions", token, json.encodeToString(LobbyAction.serializer(), action)).read(LobbyResponse.serializer())

    override fun sync(token: String, upload: ProgressUpload): PlayerProgress =
        request("POST", "/me/progress", token, json.encodeToString(ProgressUpload.serializer(), upload)).read(PlayerProgress.serializer())

    override fun play(token: String, game: String, request: PlayRequest): PlayResult =
        request("POST", "/games/$game/commands", token, json.encodeToString(PlayRequest.serializer(), request), HttpURLConnection.HTTP_CONFLICT, HttpURLConnection.HTTP_NOT_FOUND)
            .read(PlayResult.serializer())

    override fun abandon(token: String, game: String): PlayResult =
        request("POST", "/games/$game/abandon", token, allowed = intArrayOf(HttpURLConnection.HTTP_NOT_FOUND)).read(PlayResult.serializer())

    override fun say(token: String, game: String, request: ChatRequest): Boolean =
        request("POST", "/games/$game/chat", token, json.encodeToString(ChatRequest.serializer(), request), TOO_MANY_REQUESTS).code != TOO_MANY_REQUESTS

    override fun pause(token: String, game: String, action: PauseAction): PauseResult =
        request("POST", "/games/$game/pause", token, json.encodeToString(PauseRequest.serializer(), PauseRequest(action))).read(PauseResponse.serializer()).result

    private fun account(name: String) = json.encodeToString(Account.serializer(), Account(name))

    private class Response(val code: Int, private val body: String) {
        fun <T> read(type: DeserializationStrategy<T>): T = json.decodeFromString(type, body)
    }

    /** [allowed] son códigos de error que quien llama sabe interpretar. */
    private fun request(method: String, path: String, token: String, body: String? = null, vararg allowed: Int): Response {
        val connection = URL(url + path).openConnection() as HttpURLConnection
        connection.requestMethod = method
        connection.connectTimeout = TIMEOUT
        connection.readTimeout = TIMEOUT
        connection.setRequestProperty("Authorization", "Bearer $token")
        connection.setRequestProperty(GameState.VERSION_HEADER, GameState.RULES_VERSION.toString())
        val sentAt = System.currentTimeMillis()
        try {
            if (body != null) {
                connection.doOutput = true
                connection.setRequestProperty("Content-Type", "application/json")
                connection.outputStream.use { it.write(body.toByteArray()) }
            }
            val code = connection.responseCode
            connection.getHeaderField("X-Hora")?.toLongOrNull()?.let { clock.heard(it, sentAt) }
            if (code in 200..299) return Response(code, connection.inputStream.bufferedReader().use { it.readText() })
            if (code in allowed) return Response(code, connection.errorStream?.bufferedReader()?.use { it.readText() }.orEmpty())
            if (code == UPGRADE_REQUIRED) {
                onOutdated()
                throw OutdatedException()
            }
            throw IOException("El servidor contestó $code")
        } finally {
            connection.disconnect()
        }
    }

    private companion object {
        // Apagado, el servidor tarda unos 4 segundos en contestar.
        const val TIMEOUT = 15_000
        const val UPGRADE_REQUIRED = 426
        const val TOO_MANY_REQUESTS = 429
        val json = Json {
            ignoreUnknownKeys = true
            encodeDefaults = true
        }
    }
}
