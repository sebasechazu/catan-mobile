package ovejasyladrillos.app.tablero

import ovejasyladrillos.core.BoardFactory
import ovejasyladrillos.core.Building
import kotlin.test.Test
import kotlin.test.assertEquals

class RoadEndTest {
    private val board = BoardFactory.beginner()

    // Un vértice del medio de la isla, donde se juntan tres aristas.
    private val vertex = board.vertices.first { v -> board.edges.count { v in it.endpoints } == 3 }
    private val edges = board.edges.filter { vertex in it.endpoints }

    @Test
    fun `se une con otro camino del mismo jugador y no con el de otro`() {
        val roads = mapOf(edges[0] to 0, edges[1] to 0, edges[2] to 1)
        assertEquals(
            listOf(RoadEnd.JOINED, RoadEnd.JOINED, RoadEnd.OPEN),
            edges.map { roadEnd(it, vertex, emptyMap(), roads) },
        )
    }

    @Test
    fun `llega a la construccion propia y frena ante la ajena, aunque siga del otro lado`() {
        val roads = mapOf(edges[0] to 0, edges[1] to 0, edges[2] to 1)
        val buildings = mapOf(vertex to Building(1, isCity = false))
        assertEquals(
            listOf(RoadEnd.BLOCKED, RoadEnd.BLOCKED, RoadEnd.JOINED),
            edges.map { roadEnd(it, vertex, buildings, roads) },
        )
    }

    @Test
    fun `un camino solo queda abierto`() {
        assertEquals(RoadEnd.OPEN, roadEnd(edges[0], vertex, emptyMap(), mapOf(edges[0] to 0)))
    }
}
