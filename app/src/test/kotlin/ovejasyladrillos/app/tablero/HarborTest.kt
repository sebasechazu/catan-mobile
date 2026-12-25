package ovejasyladrillos.app.tablero

import ovejasyladrillos.app.partida.LocalMatch
import ovejasyladrillos.core.GameConfig
import ovejasyladrillos.core.Resource
import kotlin.math.abs
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class HarborTest {
    private val boards = (0L until 30L).map { LocalMatch.start(GameConfig(), listOf("Turco", "Yorch"), it).view.board }

    @Test
    fun `cada puerto tiene su botecito contra la costa y el cartel mar adentro`() {
        for (board in boards) {
            val moored = boats(board).takeLast(board.ports.size)
            for ((port, boat) in board.ports.zip(moored)) {
                val land = port.landHex.center
                assertTrue(boat.at.distanceTo(land) + 0.5f < port.sign.distanceTo(land), "$port con el cartel adentro")
                for (tile in board.tiles) {
                    assertTrue(tile.hex.center.distanceTo(boat.at) > 1.3f, "$port con el barco en tierra")
                    assertTrue(tile.hex.center.distanceTo(port.sign) > 1.7f, "$port con el cartel en tierra")
                }
            }
        }
    }

    @Test
    fun `los carteles no se tapan entre ellos`() {
        for (board in boards) for (a in board.ports) for (b in board.ports) {
            if (a != b) assertTrue(abs(a.sign.x - b.sign.x) > 1.45f || abs(a.sign.z - b.sign.z) > 0.8f, "$a y $b")
        }
    }

    @Test
    fun `el cartel sin dibujo es más angosto y todos entran en su celda`() {
        assertTrue(portLabelWidth(null) < portLabelWidth(Resource.WOOL))
        assertTrue(PORT_LABELS.all { portLabelWidth(it) <= PORT_CELL_WIDTH })
    }

    @Test
    fun `hay un cartel para cada tipo de puerto`() {
        assertEquals(listOf(null) + Resource.entries, PORT_LABELS)
        assertTrue(PORT_LABELS.size <= PORT_COLUMNS * PORT_ROWS)
    }

    @Test
    fun `los barcos se mecen poco y a destiempo`() {
        for (step in 0..200) {
            val sway = sway(index = 3, time = step / 10f)
            assertTrue(abs(sway.height) <= 0.03f && abs(sway.pitch) <= 5f && abs(sway.roll) <= 7f)
        }
        assertTrue(sway(0, 1f) != sway(1, 1f))
    }
}
