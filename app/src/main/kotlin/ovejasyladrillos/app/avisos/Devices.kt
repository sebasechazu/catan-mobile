package ovejasyladrillos.app.avisos

import android.content.Context
import android.content.SharedPreferences
import android.util.Log
import com.google.android.gms.tasks.Tasks
import com.google.firebase.messaging.FirebaseMessaging
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import ovejasyladrillos.app.BuildConfig
import ovejasyladrillos.app.cuenta.FirebaseIdentity
import ovejasyladrillos.app.cuenta.ServerApi
import ovejasyladrillos.app.cuenta.ServerClock

/** A qué celulares les avisa el servidor. Si no se puede consultar, tira un error de red. */
fun interface DeviceApi {
    fun device(token: String, device: String, isActive: Boolean)
}

/** Con qué identificador le llegan los avisos a este celular. */
interface PushAddress {
    /** Hay que llamarlo fuera del hilo de la pantalla. */
    fun current(): String

    /** Deja de recibir. El próximo [current] es otro. */
    fun forget()
}

private object FirebaseAddress : PushAddress {
    override fun current(): String = Tasks.await(FirebaseMessaging.getInstance().token, 10, TimeUnit.SECONDS)

    override fun forget() {
        Tasks.await(FirebaseMessaging.getInstance().deleteToken(), 3, TimeUnit.SECONDS)
    }
}

/** Le dice al servidor que este celular es de quien entró. Si no sale, se intenta al volver a abrir la app. */
class Devices(private val api: DeviceApi, private val address: PushAddress?, private val store: SharedPreferences, private val now: () -> Long = System::currentTimeMillis) {
    private val background = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    /** Si se sale y se vuelve a entrar rápido, lo segundo espera a lo primero. */
    private val turn = Mutex()

    suspend fun register(uid: String, token: String) {
        if (address == null) return
        turn.withLock { attempt { renew(uid, token, address.current()) } }
    }

    /** Lo mismo, con el identificador [device]. Si ya lo sabía, no se lo repite hasta dentro de unos días. */
    internal suspend fun renew(uid: String, token: String, device: String) = withContext(Dispatchers.IO) {
        val isKnown = store.getString(UID, null) == uid && store.getString(DEVICE, null) == device
        if (isKnown && now() - store.getLong(TOLD_AT, 0) < REPEAT) return@withContext
        api.device(token, device, true)
        store.edit().putString(UID, uid).putString(DEVICE, device).putLong(TOLD_AT, now()).apply()
    }

    /** Antes de salir de la cuenta. Sigue en segundo plano: sin internet, salir no espera, y lo que llegue después no se muestra. */
    fun release(token: String?): Job? {
        val device = store.getString(DEVICE, null) ?: return null
        store.edit().putString(UID, null).putString(DEVICE, null).apply()
        return background.launch {
            turn.withLock {
                if (token != null) attempt { api.device(token, device, false) }
                attempt { address?.forget() }
            }
        }
    }

    /** Si todavía no se le pidió permiso para avisarle. Se le pide una sola vez. */
    fun shouldAsk(): Boolean {
        if (store.getBoolean(ASKED, false)) return false
        store.edit().putBoolean(ASKED, true).apply()
        return true
    }

    private suspend fun attempt(action: suspend () -> Unit) = try {
        withContext(Dispatchers.IO) { action() }
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        Log.w("Avisos", "No se pudo", e)
    }

    companion object {
        private const val UID = "uid"
        private const val DEVICE = "celular"
        private const val TOLD_AT = "avisado"
        private const val ASKED = "permiso_pedido"
        private const val REPEAT = 7 * 24 * 60 * 60_000L

        internal fun create(context: Context, api: DeviceApi = ServerApi(BuildConfig.SERVER_URL, ServerClock()) {}): Devices {
            // Con los emuladores no hay de dónde recibir avisos.
            val address = FirebaseAddress.takeIf { !BuildConfig.EMULATORS && FirebaseIdentity.firebaseApp(context) != null }
            return Devices(api, address, context.getSharedPreferences("avisos", Context.MODE_PRIVATE))
        }
    }
}
