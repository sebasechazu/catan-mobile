package ovejasyladrillos.app.tablero

import ovejasyladrillos.app.partida.LocalMatch
import ovejasyladrillos.app.partida.pieces
import ovejasyladrillos.core.Building
import ovejasyladrillos.core.GameConfig
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class PieceDropTest {
    private val empty = LocalMatch.start(GameConfig(), listOf("Turco", "Yorch"), 1).view.pieces()
    private val vertex = empty.robber.vertices.first()
    private val village = empty.copy(buildings = mapOf(vertex to Building(0, isCity = false)))
    private val city = empty.copy(buildings = mapOf(vertex to Building(0, isCity = true)))

    @Test
    fun `cae, rebota una vez y queda apoyada`() {
        val heights = (0..420).map { dropHeight(it / 420f) }
        assertTrue(heights.first() > 1f)
        assertTrue(heights.all { it >= 0f })
        assertEquals(0f, heights.last(), 0.001f)
        val peaks = heights.zipWithNext().zipWithNext().count { (a, b) -> a.second > a.first && b.second < b.first }
        assertEquals(1, peaks)
    }

    @Test
    fun `solo cae lo nuevo`() {
        assertFalse(village.hasNewPieces(village))
        assertNull(village.fallingMeshes(village))
        assertNotNull(village.fallingMeshes(empty))
        assertNull(village.copy(robber = empty.robber.neighbors.first()).fallingMeshes(village))
    }

    @Test
    fun `al mejorar, el poblado se retira y cae la ciudad`() {
        assertTrue(city.standingMeshes(null, settled = village).byColor.isEmpty())
        assertNotNull(city.fallingMeshes(village))
    }
}
