package ovejasyladrillos.app.tablero

import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue
import ovejasyladrillos.app.partida.LocalMatch
import ovejasyladrillos.app.partida.pieces
import ovejasyladrillos.core.Building
import ovejasyladrillos.core.GameConfig
import ovejasyladrillos.core.HexSide

class PieceDesignTest {
    private val empty = LocalMatch.start(GameConfig(), listOf("Turco", "Yorch"), 1).view.pieces()

    @AfterTest
    fun restore() {
        humanDesigns = emptySet()
        humanSeat = 0
    }

    private fun colors(owner: Int, isCity: Boolean) = empty.copy(
        buildings = mapOf(empty.robber.vertices.first() to Building(owner, isCity)),
        roads = mapOf(empty.robber.edge(HexSide.NE) to owner),
    ).standingMeshes(null).byColor.keys.toSet()

    @Test
    fun `con cualquier diseno se siguen viendo el color y el simbolo`() {
        for (design in PieceDesign.entries) for (isCity in listOf(false, true)) {
            humanDesigns = setOf(design)
            val shown = colors(owner = 0, isCity)
            assertTrue(PLAYER_COLORS[0] in shown, "$design")
            assertTrue(symbolColor(PLAYER_COLORS[0]) in shown, "$design")
        }
    }

    @Test
    fun `cada diseno cambia las piezas de la persona y no las de los demas`() {
        val plain = List(2) { colors(it, isCity = false) }
        for (design in PieceDesign.entries) {
            humanDesigns = setOf(design)
            assertTrue(colors(owner = 0, isCity = false) != plain[0], "$design")
            assertEquals(plain[1], colors(owner = 1, isCity = false), "$design")
        }
    }
}
