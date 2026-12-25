package ovejasyladrillos.app

import android.content.Intent
import android.media.AudioManager
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import ovejasyladrillos.app.ajustes.Settings
import ovejasyladrillos.app.avisos.Devices
import ovejasyladrillos.app.avisos.Watching
import ovejasyladrillos.app.avisos.clearNotices
import ovejasyladrillos.app.cuenta.FirebaseIdentity
import ovejasyladrillos.app.cuenta.ServerApi
import ovejasyladrillos.app.cuenta.ServerClock
import ovejasyladrillos.app.cuenta.Session
import ovejasyladrillos.app.enlace.AppLink
import ovejasyladrillos.app.perfil.Profile
import ovejasyladrillos.app.sala.FirestoreFeed
import ovejasyladrillos.app.sala.RealtimePresence
import ovejasyladrillos.app.version.OnlineGate

class MainActivity : ComponentActivity() {
    /** El link con el que se abrió la app, hasta que se conteste. */
    private var link by mutableStateOf<AppLink?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        // Los botones de volumen mueven el de la app aunque no esté sonando nada.
        volumeControlStream = AudioManager.STREAM_MUSIC
        WindowCompat.getInsetsController(window, window.decorView).apply {
            hide(WindowInsetsCompat.Type.systemBars())
            systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        }
        // Al volver desde la lista de recientes llega otra vez el mismo.
        val isAgain = savedInstanceState != null || intent.flags and Intent.FLAG_ACTIVITY_LAUNCHED_FROM_HISTORY != 0
        if (!isAgain) link = AppLink.parse(intent.dataString)
        val settings = Settings(getSharedPreferences("ajustes", MODE_PRIVATE))
        val profile = Profile(getSharedPreferences("perfil", MODE_PRIVATE))
        val clock = ServerClock()
        val gate = OnlineGate()
        val api = ServerApi(BuildConfig.SERVER_URL, clock, gate::refuse)
        val feed = FirestoreFeed.create(this)
        val presence = RealtimePresence.create(this)
        val devices = Devices.create(this, api)
        val session = Session(FirebaseIdentity.create(this), api, getSharedPreferences("cuenta", MODE_PRIVATE), devices)
        setContent {
            GameTheme(settings.isTextLarge) {
                App(settings, profile, session, api, api, api, api, feed, presence, clock, gate, devices, link) { link = null }
            }
        }
    }

    override fun onStart() {
        super.onStart()
        Watching.now = Watching.now.copy(isVisible = true)
        // Lo que decían se ve en el inicio.
        clearNotices()
    }

    override fun onStop() {
        Watching.now = Watching.now.copy(isVisible = false)
        super.onStop()
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        AppLink.parse(intent.dataString)?.let { link = it }
    }
}
