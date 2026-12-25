package ovejasyladrillos.app.cuenta

import android.annotation.SuppressLint
import android.app.Activity
import android.content.Context
import android.os.Build
import androidx.credentials.ClearCredentialStateRequest
import androidx.credentials.CredentialManager
import androidx.credentials.GetCredentialRequest
import androidx.credentials.exceptions.GetCredentialCancellationException
import com.google.android.gms.tasks.Tasks
import com.google.android.libraries.identity.googleid.GetSignInWithGoogleOption
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential
import com.google.firebase.FirebaseApp
import com.google.firebase.FirebaseOptions
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.GoogleAuthProvider
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runInterruptible
import kotlinx.coroutines.withContext
import ovejasyladrillos.app.BuildConfig

/** Quién sos, según Google. */
interface Identity {
    /** Null si no se entró. */
    val uid: String?

    /** Abre la ventana de Google. Devuelve false si la persona la cerró. */
    suspend fun signIn(activity: Activity): Boolean

    /** La prueba de quién sos, para el servidor. */
    suspend fun token(): String

    suspend fun signOut()
}

class FirebaseIdentity private constructor(private val context: Context, app: FirebaseApp) : Identity {
    private val auth = FirebaseAuth.getInstance(app).apply {
        if (BuildConfig.EMULATORS) useEmulator("localhost", 9099)
    }
    private val credentials = CredentialManager.create(context)

    override val uid: String? get() = auth.currentUser?.uid

    override suspend fun signIn(activity: Activity): Boolean {
        val token = if (BuildConfig.EMULATORS) TEST_ACCOUNT else {
            try {
                googleToken(activity)
            } catch (_: GetCredentialCancellationException) {
                return false
            }
        }
        withContext(Dispatchers.IO) { Tasks.await(auth.signInWithCredential(GoogleAuthProvider.getCredential(token, null))) }
        return true
    }

    private suspend fun googleToken(activity: Activity): String {
        val request = GetCredentialRequest(listOf(GetSignInWithGoogleOption.Builder(webClientId()).build()))
        return GoogleIdTokenCredential.createFrom(credentials.getCredential(activity, request).credential.data).idToken
    }

    /** Sale de google-services.json, así que puede no estar al compilar. */
    @SuppressLint("DiscouragedApi")
    private fun webClientId(): String {
        val id = context.resources.getIdentifier("default_web_client_id", "string", context.packageName)
        check(id != 0) { "Falta activar Google en Firebase y bajar de nuevo google-services.json" }
        return context.getString(id)
    }

    override suspend fun token(): String = runInterruptible(Dispatchers.IO) {
        checkNotNull(Tasks.await(checkNotNull(auth.currentUser).getIdToken(false)).token)
    }

    override suspend fun signOut() {
        auth.signOut()
        // Para que la próxima vez vuelva a preguntar con qué cuenta. Si falla, igual ya se salió.
        if (!BuildConfig.EMULATORS) runCatching { credentials.clearCredentialState(ClearCredentialStateRequest()) }
    }

    companion object {
        /** El emulador de cuentas acepta una inventada: una por modelo, así dos celulares son dos personas. */
        private val TEST_ACCOUNT = Build.MODEL.filter(Char::isLetterOrDigit).let {
            """{"sub":"$it","email":"$it@example.com","email_verified":true}"""
        }

        /** Null si la app se compiló sin google-services.json: queda solo jugar sin cuenta. */
        fun create(context: Context): FirebaseIdentity? =
            firebaseApp(context)?.let { FirebaseIdentity(context.applicationContext, it) }

        /** Null si la app se compiló sin google-services.json. */
        fun firebaseApp(context: Context): FirebaseApp? {
            val apps = FirebaseApp.getApps(context)
            if (!BuildConfig.EMULATORS) return apps.firstOrNull()
            // Los emuladores no controlan la clave ni el identificador, así que alcanza con unos inventados.
            val options = FirebaseOptions.Builder().setProjectId("ovejas-y-ladrillos").setApiKey("prueba").setApplicationId("1:1:android:1").build()
            return apps.find { it.name == "prueba" } ?: FirebaseApp.initializeApp(context, options, "prueba")
        }
    }
}
