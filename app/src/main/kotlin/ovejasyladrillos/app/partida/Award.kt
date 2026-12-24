package ovejasyladrillos.app.partida

import androidx.annotation.DrawableRes
import ovejasyladrillos.app.R
import ovejasyladrillos.core.GameEvent

/** Un premio que un jugador acaba de tomar. [id] distingue dos veces el mismo. */
data class Award(val id: Int, val player: Int, @param:DrawableRes val image: Int, val text: String)

/** El premio que se tomó con este evento, si es de eso. Que alguien lo pierda sin que nadie lo tome no se festeja. */
internal fun GameEvent.award(human: Int, names: List<String>, id: Int): Award? {
    val (player, image) = when (this) {
        is GameEvent.LongestRoadChanged -> to to R.drawable.gran_ruta
        is GameEvent.LargestArmyChanged -> to to R.drawable.gran_ejercito
        else -> return null
    }
    if (player == null) return null
    val text = describe(names, human, player)!!.text
    // Un neutral no gana, así que sus puntos no importan.
    return Award(id, player, image, if (player in names.indices) "$text: +2 PV" else text)
}

/** El aviso de arriba. */
internal fun Award.notice() = PlaceNotice(listOf(image), text)
