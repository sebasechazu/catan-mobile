package ovejasyladrillos.app.amigos

import android.util.Log
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import ovejasyladrillos.app.version.explain
import ovejasyladrillos.core.FriendLink
import ovejasyladrillos.core.FriendList
import ovejasyladrillos.core.FriendRequest
import ovejasyladrillos.core.Ranking

/** Los amigos en el servidor. Si no se puede consultar, tira un error de red. */
interface FriendsApi {
    fun friends(token: String): FriendList

    /** Los puntos propios y los de cada amigo. */
    fun ranking(token: String): Ranking

    fun ask(token: String, name: String): FriendRequest

    fun accept(token: String, name: String)

    /** Elimina a un amigo, rechaza su solicitud o retira la propia. */
    fun remove(token: String, name: String)

    /** Un link para que otro se haga amigo. */
    fun createLink(token: String): FriendLink

    /** De quién es un link. Null si ya no sirve. */
    fun linkOwner(token: String, link: String): String?

    fun useLink(token: String, link: String): FriendRequest
}

/** La lista de amigos de la cuenta con la que se entró. */
class Friends(private val api: FriendsApi, private val token: suspend () -> String) {
    /** Null si todavía no se pudo traer. */
    var list by mutableStateOf<FriendList?>(null)
        private set
    var isBusy by mutableStateOf(false)
        private set

    /** Cómo salió lo último, para mostrarlo. */
    var message by mutableStateOf<String?>(null)
        private set

    suspend fun load() = update { }

    /** Null si todavía no se pudo traer. */
    var ranking by mutableStateOf<Ranking?>(null)
        private set
    var rankingProblem by mutableStateOf<String?>(null)
        private set

    /** Si falla y ya había uno, queda el que estaba. */
    suspend fun loadRanking() {
        rankingProblem = null
        try {
            val token = token()
            ranking = withContext(Dispatchers.IO) { api.ranking(token) }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.w("Amigos", "No se pudo traer el ranking", e)
            if (ranking == null) rankingProblem = e.explain("No se pudo conectar. Fijate si tenés internet.")
        }
    }

    /** Devuelve si quedó pedido, o si ya son amigos. */
    suspend fun ask(name: String): Boolean {
        var result: FriendRequest? = null
        update { result = api.ask(it, name) }
        return explain(result ?: return false, name)
    }

    /** Null si no se pudo crear. */
    suspend fun createLink(): String? {
        var link: FriendLink? = null
        update { link = api.createLink(it) }
        return link?.id
    }

    /** De quién es un link. Null si ya no sirve. Si no hay conexión, tira un error de red. */
    suspend fun owner(link: String): String? {
        val token = token()
        return withContext(Dispatchers.IO) { api.linkOwner(token, link) }
    }

    /** Acepta el link de [name]. Devuelve si quedaron amigos. */
    suspend fun befriend(link: String, name: String): Boolean {
        var result: FriendRequest? = null
        update { result = api.useLink(it, link) }
        when (result) {
            FriendRequest.NOT_FOUND -> message = "Ese link ya no sirve."
            FriendRequest.YOURSELF -> message = "Ese link es tuyo: mandáselo a otra persona."
            else -> return explain(result ?: return false, name)
        }
        return false
    }

    private fun explain(result: FriendRequest, name: String): Boolean {
        message = when (result) {
            FriendRequest.SENT -> "Le mandaste la solicitud a $name."
            FriendRequest.FRIENDS -> "Ya son amigos con $name."
            FriendRequest.NOT_FOUND -> "No hay nadie con ese nombre."
            FriendRequest.YOURSELF -> "Ese es tu nombre."
            FriendRequest.FULL -> "No entra: alguno de los dos llegó al máximo de amigos."
        }
        return result == FriendRequest.SENT || result == FriendRequest.FRIENDS
    }

    suspend fun accept(name: String) = update { api.accept(it, name) }

    suspend fun remove(name: String) = update { api.remove(it, name) }

    fun clearMessage() {
        message = null
    }

    /** Hace [change] y vuelve a traer la lista. */
    private suspend fun update(change: (token: String) -> Unit) {
        if (isBusy) return
        isBusy = true
        message = null
        try {
            val token = token()
            list = withContext(Dispatchers.IO) {
                change(token)
                api.friends(token)
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.w("Amigos", "No se pudo", e)
            message = e.explain("No se pudo conectar. Fijate si tenés internet.")
        } finally {
            isBusy = false
        }
    }
}
