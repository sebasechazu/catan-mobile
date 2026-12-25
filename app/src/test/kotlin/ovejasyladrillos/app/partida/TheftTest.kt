package ovejasyladrillos.app.partida

import ovejasyladrillos.app.R
import ovejasyladrillos.core.GameConfig
import ovejasyladrillos.core.GameEvent
import ovejasyladrillos.core.Resource
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class TheftTest {
    private val names = listOf("Vos", "Turco", "Yorch")

    @Test
    fun `solo quien participo ve que carta era`() {
        val other = GameEvent.CardStolen(thief = 2, victim = 1, Resource.WOOL).seenBy(human = 0, names, id = 1)
        assertNull(other.resource)
        assertEquals(PlaceNotice(listOf(R.drawable.pieza_ladron), "Yorch le robó una carta a Turco"), other.notice())

        val mine = GameEvent.CardStolen(thief = 0, victim = 1, Resource.BRICK).seenBy(human = 0, names, id = 2)
        assertEquals(PlaceNotice(listOf(R.drawable.recurso_arcilla), "Le robaste 1 arcilla a Turco"), mine.notice())

        val lost = GameEvent.CardStolen(thief = 2, victim = 0, Resource.WOOL).seenBy(human = 0, names, id = 3)
        assertEquals(PlaceNotice(listOf(R.drawable.recurso_lana), "Yorch te robó 1 lana"), lost.notice())
    }

    @Test
    fun `la carta cambia de mano recien cuando llega`() {
        val start = LocalMatch.start(GameConfig(), listOf("Turco", "Yorch"), seed = 1).view
        val view = start.copy(players = start.players.map { it.copy(handSize = 2) })
        val theft = Theft(1, thief = 2, victim = 1, resource = null, text = "")
        assertEquals(listOf(0, 1, -1), view.players.indices.map { view.shownCards(it, theft) - view.players[it].handSize })
        assertEquals(view.players.map { it.handSize }, view.players.indices.map { view.shownCards(it, null) })
        assertEquals(0, start.shownCards(2, theft))
    }
}
