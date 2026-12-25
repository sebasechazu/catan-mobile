package ovejasyladrillos.app.perfil

import android.content.SharedPreferences
import androidx.annotation.DrawableRes
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import ovejasyladrillos.app.R
import ovejasyladrillos.app.tablero.PieceDesign
import ovejasyladrillos.app.tablero.PlayerPalette
import ovejasyladrillos.app.tablero.humanDesigns
import ovejasyladrillos.app.tablero.preferredColor
import ovejasyladrillos.core.Achievement

/** Las caras para elegir. Las que tienen [achievement] hay que ganarlas. */
enum class Avatar(val label: String, @DrawableRes val image: Int, val achievement: Achievement? = null) {
    SHEEP("Oveja", R.drawable.avatar_oveja),
    BEARD("Barba", R.drawable.avatar_barba),
    CAP("Gorra", R.drawable.avatar_gorra),
    WAVES("Ondas", R.drawable.avatar_ondas),
    GRAY_HAIR("Canas", R.drawable.avatar_canas),
    BRAID("Trenza", R.drawable.avatar_trenza),
    SETTLER("Colono", R.drawable.avatar_colono, Achievement.FIRST_COLONY),
    RACCOON("Mapache", R.drawable.avatar_mapache, Achievement.THIEF),
    COMMANDER("Caballero", R.drawable.avatar_comandante, Achievement.COMMANDER),
    MERCHANT("Mercader", R.drawable.avatar_mercader, Achievement.TRADER),
    KING("Rey", R.drawable.avatar_rey, Achievement.BANK_KING),
    OWL("Búho", R.drawable.avatar_buho, Achievement.HIDDEN_STRATEGIST),
    DUELIST("Duelista", R.drawable.avatar_duelista, Achievement.DUELIST),
}

/** El que eligió otra persona. Si es de una versión más nueva, la oveja. */
internal fun avatarNamed(name: String?): Avatar = Avatar.entries.find { it.name == name } ?: Avatar.SHEEP

/** La cara de la persona en toda la app. La cambia el perfil. */
internal var humanAvatar by mutableStateOf(Avatar.SHEEP)
    private set

/** El perfil de quien juega sin cuenta. Queda guardado en el celular. */
class Profile(private val store: SharedPreferences) {
    init {
        humanAvatar = Avatar.entries.find { it.name == store.getString(AVATAR, null) } ?: Avatar.SHEEP
        preferredColor = store.getInt(COLOR, 0).takeIf { it in 0 until PlayerPalette.COLORS } ?: 0
        val names = store.getString(DESIGNS, null).orEmpty().split(',')
        humanDesigns = PieceDesign.entries.filterTo(LinkedHashSet()) { it.name in names }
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

    val designs: Set<PieceDesign>
        get() = humanDesigns

    /** Pone o saca [design]. El dorado es para todas las piezas, así que no se combina con los otros. */
    fun toggle(design: PieceDesign) {
        humanDesigns = when {
            design in humanDesigns -> humanDesigns - design
            design == PieceDesign.GOLD -> setOf(design)
            else -> humanDesigns - PieceDesign.GOLD + design
        }
        store.edit().putString(DESIGNS, humanDesigns.joinToString(",") { it.name }).apply()
    }

    private companion object {
        const val DESIGNS = "piezas"
        const val AVATAR = "avatar"
        const val COLOR = "color"
    }
}
