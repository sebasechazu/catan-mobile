package ovejasyladrillos.app.cuenta

import android.app.Activity
import android.content.SharedPreferences
import android.util.Log
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import kotlin.time.Duration.Companion.seconds
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import ovejasyladrillos.app.avisos.Devices
import ovejasyladrillos.app.version.explain

/** Con qué cuenta se juega. Queda guardado, así la app abre igual sin internet. */
class Session(private val identity: Identity?, private val api: AccountApi, private val store: SharedPreferences, private val devices: Devices? = null) {
    sealed interface Status {
        /** Todavía no eligió cómo entrar. */
        data object New : Status

        data object Guest : Status

        /** Entró con Google por primera vez y le falta el nombre. */
        data object ChoosingName : Status

        data class Player(val username: String) : Status
    }

    var status by mutableStateOf(saved())
        private set
    var isBusy by mutableStateOf(false)
        private set

    /** Lo último que no salió, para mostrarlo. */
    var problem by mutableStateOf<String?>(null)
        private set

    private fun saved(): Status {
        val name = store.getString(NAME, null)
        return when {
            name != null && identity?.uid != null && identity.uid == store.getString(UID, null) -> Status.Player(name)
            store.getBoolean(GUEST, false) -> Status.Guest
            else -> Status.New
        }
    }

    fun playAsGuest() {
        store.edit().putBoolean(GUEST, true).apply()
        problem = null
        status = Status.Guest
    }

    suspend fun signIn(activity: Activity) = attempt("No se pudo entrar con Google. Probá de nuevo o jugá sin cuenta.") {
        checkNotNull(identity) { "Falta google-services.json" }
        if (!identity.signIn(activity)) return@attempt
        val account = try {
            val token = identity.token()
            withContext(Dispatchers.IO) { api.me(token) }
        } catch (e: Exception) {
            // Sin saber si ya tiene nombre no se puede seguir.
            identity.signOut()
            throw e
        }
        account.username?.let(::enter) ?: run { status = Status.ChoosingName }
    }

    /** Elige el nombre la primera vez, o lo cambia. Devuelve si quedó. */
    suspend fun rename(name: String): Boolean {
        var isDone = false
        attempt("No se pudo guardar el nombre. Fijate si tenés internet.") {
            val token = checkNotNull(identity).token()
            isDone = withContext(Dispatchers.IO) { api.rename(token, name) }
            if (isDone) enter(name) else problem = "Ese nombre ya lo usa otra persona."
        }
        return isDone
    }

    suspend fun signOut() {
        // Después ya no podría decirle al servidor que deje de avisarle a este celular.
        if (devices != null && uid != null) {
            val token = try {
                withTimeoutOrNull(3.seconds) { token() }
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                null
            }
            devices.release(token)
        }
        identity?.signOut()
        store.edit().putString(NAME, null).putString(UID, null).apply()
        problem = null
        // Si no llegó a elegir nombre, vuelve a donde estaba.
        status = saved()
    }

    /** Borra la cuenta para siempre. Devuelve si se pudo: si no, sigue adentro y puede probar de nuevo. */
    suspend fun delete(): Boolean {
        var isDone = false
        attempt("No se pudo eliminar la cuenta. Fijate si tenés internet y probá de nuevo.") {
            val token = checkNotNull(identity).token()
            withContext(Dispatchers.IO) { api.delete(token) }
            isDone = true
        }
        if (isDone) signOut()
        return isDone
    }

    fun clearProblem() {
        problem = null
    }

    val uid: String? get() = identity?.uid

    /** La prueba de quién sos, para pedirle cosas al servidor. */
    suspend fun token(): String = checkNotNull(identity).token()

    private fun enter(name: String) {
        store.edit().putString(NAME, name).putString(UID, identity?.uid).putBoolean(GUEST, false).apply()
        status = Status.Player(name)
    }

    private suspend fun attempt(message: String, action: suspend () -> Unit) {
        if (isBusy) return
        isBusy = true
        problem = null
        try {
            action()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.w("Cuenta", message, e)
            problem = e.explain(message)
        } finally {
            isBusy = false
        }
    }

    private companion object {
        const val NAME = "usuario"
        const val UID = "uid"
        const val GUEST = "invitado"
    }
}
