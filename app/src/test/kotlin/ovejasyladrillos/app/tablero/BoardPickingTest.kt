package ovejasyladrillos.app.tablero

import ovejasyladrillos.core.BoardFactory
import ovejasyladrillos.core.HexSide
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class BoardPickingTest {
    private val board = BoardFactory.beginner()

    @Test
    fun `los vertices de un hexagono estan a distancia 1 y las aristas miden 1`() {
        for (tile in board.tiles) {
            tile.hex.vertices.forEach { assertEquals(1f, it.point.distanceTo(tile.hex.center), 0.001f) }
        }
        board.edges.forEach { edge ->
            val (a, b) = edge.endpoints
            assertEquals(1f, a.point.distanceTo(b.point), 0.001f)
        }
    }

    @Test
    fun `tocar el centro de cada cosa la encuentra, tambien con el dedo corrido`() {
        val nudges = listOf(Point(0f, 0f), Point(0.12f, 0f), Point(0f, 0.12f), Point(-0.08f, -0.08f))
        for (d in nudges) {
            board.tiles.forEach { assertEquals(BoardTarget.OnHex(it.hex), board.targetAt(it.hex.center + d)) }
            board.vertices.forEach { assertEquals(BoardTarget.OnVertex(it), board.targetAt(it.point + d)) }
            board.edges.forEach { edge ->
                val (a, b) = edge.endpoints.map { it.point }
                assertEquals(BoardTarget.OnEdge(edge), board.targetAt((a + b) * 0.5f + d))
            }
        }
    }

    @Test
    fun `en el mar no hay nada`() {
        val coast = board.tiles.map { it.hex }.first { board.tile(it.neighbor(HexSide.NW)) == null }
        assertNull(board.targetAt(coast.neighbor(HexSide.NW).center))
        assertNull(board.targetAt(Point(20f, 0f)))
    }

    @Test
    fun `el centro de la pantalla es el punto al que mira la camara`() {
        for (camera in listOf(BoardCamera(), BoardCamera().zoomedAt(Point(2f, -1f)))) {
            val p = assertNotNull(camera.groundAt(1200f, 540f, 2400, 1080))
            assertEquals(0f, p.distanceTo(camera.target), 0.001f)
        }
    }

    @Test
    fun `el tablero entero entra en pantallas anchas y angostas`() {
        for ((w, h) in listOf(2400 to 1080, 1920 to 1080, 1280 to 720)) {
            val camera = BoardCamera()
            val top = assertNotNull(camera.groundAt(w / 2f, 0f, w, h))
            val bottom = assertNotNull(camera.groundAt(w / 2f, h.toFloat(), w, h))
            val left = assertNotNull(camera.groundAt(0f, h.toFloat(), w, h))
            assertTrue(top.z < -4.9f, "arriba ${top.z}")
            assertTrue(bottom.z > 4.7f, "abajo ${bottom.z}")
            assertTrue(left.x < -4.4f, "costado ${left.x}")
        }
    }

    @Test
    fun `arrastrar sigue al dedo y no se va del tablero`() {
        val zoomed = BoardCamera().zoomedAt(Point(0f, 0f))
        val from = assertNotNull(zoomed.groundAt(1000f, 500f, 2400, 1080))
        val to = assertNotNull(zoomed.groundAt(1100f, 560f, 2400, 1080))
        val after = assertNotNull(zoomed.panBy(from - to).groundAt(1100f, 560f, 2400, 1080))
        assertEquals(0f, after.distanceTo(from), 0.001f)

        assertTrue(zoomed.panBy(Point(100f, 100f)).target.distanceTo(Point(0f, 0f)) < 6f)
        assertEquals(BoardCamera(), BoardCamera().panBy(Point(3f, 3f)))
    }

    @Test
    fun `pellizcar deja quieto lo que esta entre los dedos y respeta los limites`() {
        val camera = BoardCamera().zoomedAt(Point(0f, 0f))
        val from = assertNotNull(camera.groundAt(1500f, 400f, 2400, 1080))
        val scaled = camera.zoomedBy(1.2f)
        val to = assertNotNull(scaled.groundAt(1500f, 400f, 2400, 1080))
        val after = assertNotNull(scaled.panBy(from - to).groundAt(1500f, 400f, 2400, 1080))
        assertEquals(0f, after.distanceTo(from), 0.001f)

        assertEquals(BoardCamera.MAX_ZOOM, camera.zoomedBy(50f).zoom)
        assertEquals(BoardCamera(), camera.zoomedBy(0.01f))
    }

    @Test
    fun `al alejar vuelve al centro sin saltos`() {
        var camera = BoardCamera().zoomedAt(Point(4f, -3f))
        while (camera.zoom > 1f) {
            val next = camera.zoomedBy(0.98f)
            assertTrue(next.target.distanceTo(camera.target) < 0.25f, "salto en ${camera.zoom}")
            camera = next
        }
        assertEquals(BoardCamera.HOME, camera.target)
    }

    @Test
    fun `con lugares marcados elige el mas cercano y descarta un toque lejano`() {
        val board = BoardFactory.beginner()
        val spots = board.vertices.take(1).map(BoardTarget::OnVertex)
        val at = spots.single().vertex.point
        assertEquals<BoardTarget?>(spots.single(), nearestSpot(at + Point(0.4f, 0f), spots))
        assertEquals(null, nearestSpot(at + Point(0.9f, 0f), spots))
        val hexes = board.tiles.map { BoardTarget.OnHex(it.hex) }
        for (hex in hexes) assertEquals<BoardTarget?>(hex, nearestSpot(hex.hex.center + Point(0.5f, 0.3f), hexes))
    }

    @Test
    fun `con caminos y poblados marcados, la esquina es del poblado y el medio es del camino`() {
        val board = BoardFactory.beginner()
        // En los dos órdenes: antes ganaba el primero de la lista.
        val roads = board.edges.map(BoardTarget::OnEdge)
        val corners = board.vertices.map(BoardTarget::OnVertex)
        for (spots in listOf(roads + corners, corners + roads)) {
            for (corner in corners) for (dx in listOf(-0.15f, 0f, 0.15f)) {
                assertEquals<BoardTarget?>(corner, nearestSpot(corner.vertex.point + Point(dx, 0.1f), spots))
            }
            for (road in roads) {
                val (a, b) = road.edge.endpoints.map { it.point }
                assertEquals<BoardTarget?>(road, nearestSpot((a + b) * 0.5f, spots))
            }
        }
    }
}
