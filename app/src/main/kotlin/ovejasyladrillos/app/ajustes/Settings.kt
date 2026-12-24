package ovejasyladrillos.app.ajustes

import android.content.SharedPreferences
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import ovejasyladrillos.app.tablero.PlayerPalette
import ovejasyladrillos.app.tablero.playerPalette

/** Lo que cada uno elige de la app. Queda guardado en el celular. */
class Settings(private val store: SharedPreferences) {
    private var paletteState by mutableStateOf(
        PlayerPalette.entries.find { it.name == store.getString(PALETTE, null) } ?: PlayerPalette.STANDARD,
    )
    private var largeTextState by mutableStateOf(store.getBoolean(LARGE_TEXT, false))
    private var soundState by mutableStateOf(store.getBoolean(SOUND, true))
    private var volumeState by mutableIntStateOf(store.getInt(VOLUME, MAX_VOLUME).coerceIn(1, MAX_VOLUME))

    init {
        playerPalette = paletteState
    }

    var palette: PlayerPalette
        get() = paletteState
        set(value) {
            paletteState = value
            playerPalette = value
            store.edit().putString(PALETTE, value.name).apply()
        }

    var isTextLarge: Boolean
        get() = largeTextState
        set(value) {
            largeTextState = value
            store.edit().putBoolean(LARGE_TEXT, value).apply()
        }

    var isSoundOn: Boolean
        get() = soundState
        set(value) {
            soundState = value
            store.edit().putBoolean(SOUND, value).apply()
        }

    /** De 1 a [MAX_VOLUME]. Para el silencio está [isSoundOn]. */
    var volume: Int
        get() = volumeState
        set(value) {
            volumeState = value.coerceIn(1, MAX_VOLUME)
            store.edit().putInt(VOLUME, volumeState).apply()
        }

    companion object {
        const val MAX_VOLUME = 10
        private const val PALETTE = "paleta"
        private const val LARGE_TEXT = "letra_grande"
        private const val SOUND = "sonido"
        private const val VOLUME = "volumen"
    }
}
