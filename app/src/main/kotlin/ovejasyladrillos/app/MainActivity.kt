package ovejasyladrillos.app

import android.media.AudioManager
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import ovejasyladrillos.app.ajustes.Settings
import ovejasyladrillos.app.perfil.Profile

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        // Los botones de volumen mueven el de la app aunque no esté sonando nada.
        volumeControlStream = AudioManager.STREAM_MUSIC
        WindowCompat.getInsetsController(window, window.decorView).apply {
            hide(WindowInsetsCompat.Type.systemBars())
            systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        }
        val settings = Settings(getSharedPreferences("ajustes", MODE_PRIVATE))
        val profile = Profile(getSharedPreferences("perfil", MODE_PRIVATE))
        setContent {
            GameTheme(settings.isTextLarge) {
                App(settings, profile)
            }
        }
    }
}
