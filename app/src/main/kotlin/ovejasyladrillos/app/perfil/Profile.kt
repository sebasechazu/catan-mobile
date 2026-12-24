package ovejasyladrillos.app.perfil

import android.content.SharedPreferences
import androidx.annotation.DrawableRes
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import ovejasyladrillos.app.R
import ovejasyladrillos.app.tablero.PlayerPalette
import ovejasyladrillos.app.tablero.preferredColor

/** Las caras que se pueden elegir desde el principio. */
enum class Avatar(val label: String, @DrawableRes val image: Int) {
    SHEEP("Oveja", R.drawable.avatar_oveja),
    BEARD("Barba", R.drawable.avatar_barba),
    CAP("Gorra", R.drawable.avatar_gorra),
    WAVES("Ondas", R.drawable.avatar_ondas),
    GRAY_HAIR("Canas", R.drawable.avatar_canas),
    BRAID("Trenza", R.drawable.avatar_trenza),
}

/** La cara de la persona en toda la app. La cambia el perfil. */
internal var humanAvatar by mutableStateOf(Avatar.SHEEP)
    private set

/** El perfil de quien juega sin cuenta. Queda guardado en el celular. */
class Profile(private val store: SharedPreferences) {
    init {
        humanAvatar = Avatar.entries.find { it.name == store.getString(AVATAR, null) } ?: Avatar.SHEEP
        preferredColor = store.getInt(COLOR, 0).takeIf { it in 0 until PlayerPalette.COLORS } ?: 0
    }

    var avatar: Avatar
        get() = humanAvatar
        set(value) {
            humanAvatar = value
            store.edit().putString(AVATAR, value.name).apply()
        }

    /** El lugar en la paleta, así sigue valiendo si se cambia de paleta. */
    var color: Int
        get() = preferredColor
        set(value) {
            preferredColor = value
            store.edit().putInt(COLOR, value).apply()
        }

    private companion object {
        const val AVATAR = "avatar"
        const val COLOR = "color"
    }
}
