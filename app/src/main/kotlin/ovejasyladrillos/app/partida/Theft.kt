package ovejasyladrillos.app.partida

import ovejasyladrillos.app.R
import ovejasyladrillos.core.GameEvent
import ovejasyladrillos.core.PlayerGameView
import ovejasyladrillos.core.Resource

/** Un robo como lo ve la persona: [resource] falta si no participó. [id] distingue dos robos iguales. */
data class Theft(val id: Int, val thief: Int, val victim: Int, val resource: Resource?, val text: String)

internal fun GameEvent.CardStolen.seenBy(human: Int, names: List<String>, id: Int): Theft {
    val involved = human == thief || human == victim
    return Theft(id, thief, victim, resource.takeIf { involved }, describe(names, human, thief)!!.text)
}

/** El aviso de arriba. */
internal fun Theft.notice() = PlaceNotice(listOf(resource?.image ?: R.drawable.pieza_ladron), text)

/** Cuántas cartas se muestran en la ficha de [player]: las que están en camino, por un robo o en [moves], se suman al llegar. */
internal fun PlayerGameView.shownCards(player: Int, flying: Theft?, moves: TableMoves? = null): Int =
    (
        players[player].handSize - (moves?.arriving(player) ?: 0) + when (player) {
            flying?.thief -> -1
            flying?.victim -> 1
            else -> 0
        }
        ).coerceAtLeast(0)

internal val Theft.card: FlyingCard get() = FlyingCard(victim, thief, CardFace.OfResource(resource))
