package ovejasyladrillos.app.amigos

import android.util.Log
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import ovejasyladrillos.core.FriendList
import ovejasyladrillos.core.FriendRequest

/** Los amigos en el servidor. Si no se puede consultar, tira un error de red. */
interface FriendsApi {
    fun friends(token: String): FriendList

    fun ask(token: String, name: String): FriendRequest

    fun accept(token: String, name: String)

    /** Elimina a un amigo, rechaza su solicitud o retira la propia. */
    fun remove(token: String, name: String)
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

    /** Devuelve si quedó pedido, o si ya son amigos. */
    suspend fun ask(name: String): Boolean {
        var result: FriendRequest? = null
        update { result = api.ask(it, name) }
        message = when (result ?: return false) {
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
            message = "No se pudo conectar. Fijate si tenés internet."
        } finally {
            isBusy = false
        }
    }
}
