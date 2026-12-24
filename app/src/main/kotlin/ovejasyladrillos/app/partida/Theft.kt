package ovejasyladrillos.app.partida

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.BiasAlignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import ovejasyladrillos.app.R
import ovejasyladrillos.core.GameEvent
import ovejasyladrillos.core.PlayerGameView
import ovejasyladrillos.core.Resource
import kotlin.math.PI
import kotlin.math.sin

/** Un robo como lo ve la persona: [resource] falta si no participó. [id] distingue dos robos iguales. */
data class Theft(val id: Int, val thief: Int, val victim: Int, val resource: Resource?, val text: String)

internal fun GameEvent.CardStolen.seenBy(human: Int, names: List<String>, id: Int): Theft {
    val involved = human == thief || human == victim
    return Theft(id, thief, victim, resource.takeIf { involved }, describe(names, human, thief)!!.text)
}

/** El aviso de arriba. */
internal fun Theft.notice() = PlaceNotice(listOf(resource?.image ?: R.drawable.pieza_ladron), text)

/** Cuántas cartas se muestran en la ficha de [player]: la robada recién cambia de mano cuando llega. */
internal fun PlayerGameView.shownCards(player: Int, flying: Theft?): Int = players[player].handSize + when (player) {
    flying?.thief -> -1
    flying?.victim -> 1
    else -> 0
}

/** La carta robada, que va de una esquina a la otra según [progress], de 0 a 1. No recibe toques. */
@Composable
internal fun BoxScope.StolenCard(theft: Theft, view: PlayerGameView, progress: () -> Float, modifier: Modifier = Modifier) {
    val seats = corners(view.players.size, view.player)
    val from = seats.getValue(theft.victim)
    val to = seats.getValue(theft.thief)
    val t = progress()
    fun between(a: Boolean, b: Boolean): Float {
        val start = if (a) -1f else 1f
        return start + ((if (b) -1f else 1f) - start) * t
    }
    Box(modifier.matchParentSize().padding(10.dp)) {
        val shape = RoundedCornerShape(8.dp)
        val rise = sin(PI * t).toFloat()
        Box(
            Modifier
                .align(BiasAlignment(between(from.isStart, to.isStart), between(from.isTop, to.isTop)))
                .graphicsLayer {
                    // A mitad de camino se levanta y se agranda, como si pasara por encima de la mesa.
                    translationY = -rise * 28.dp.toPx()
                    scaleX = 1f + rise * 0.3f
                    scaleY = scaleX
                }
                .size(46.dp, 62.dp)
                .background(theft.resource?.color ?: Ui.PanelLight, shape)
                .border(2.dp, Color(0xE6FEF3C7), shape),
            contentAlignment = Alignment.Center,
        ) {
            if (theft.resource != null) Image(painterResource(theft.resource.image), null, Modifier.size(38.dp))
            else Icon(R.drawable.icono_mazo, 26.dp, Ui.Faded)
        }
    }
}
