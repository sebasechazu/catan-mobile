package ovejasyladrillos.core

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class BoardTest {
    private val boards = List(1_000) { BoardFactory.random(SeededRng(it.toLong())) }

    @Test
    fun `M01 el tablero esta completo`() {
        for (board in boards + BoardFactory.beginner()) {
            assertEquals(19, board.tiles.map { it.hex }.distinct().size)
            assertEquals(54, board.vertices.size)
            assertEquals(72, board.edges.size)
            assertEquals(
                listOf(2, 3, 3, 4, 4, 5, 5, 6, 6, 8, 8, 9, 9, 10, 10, 11, 11, 12),
                board.tiles.mapNotNull { it.number }.sorted(),
            )
            assertEquals(
                mapOf(
                    Terrain.WOOD to 4, Terrain.WOOL to 4, Terrain.GRAIN to 4,
                    Terrain.BRICK to 3, Terrain.ORE to 3, Terrain.DESERT to 1,
                ),
                board.tiles.groupingBy { it.terrain }.eachCount(),
            )
            assertEquals(null, board.tile(board.desert)!!.number)
            assertEquals(9, board.ports.size)
            assertEquals(4, board.ports.count { it.resource == null })
            assertEquals(Resource.entries.toSet(), board.ports.mapNotNull { it.resource }.toSet())
        }
    }

    @Test
    fun `M01 cada vertice y cada arista tienen un solo nombre y se conectan bien`() {
        val board = BoardFactory.beginner()
        for (tile in board.tiles) {
            assertEquals(tile.hex.vertices.toSet(), tile.hex.ring.flatMap { it.endpoints }.toSet())
            tile.hex.ring.forEachIndexed { i, edge ->
                assertEquals(setOf(tile.hex.vertices[i], tile.hex.vertices[(i + 1) % 6]), edge.endpoints.toSet())
            }
            tile.hex.vertices.forEach { assertTrue(tile.hex in it.hexes) }
        }
        assertTrue(board.vertices.all { board.neighborsOf(it).size in 2..3 })
    }

    @Test
    fun `M01 cada puerto da al mar y no comparte vertices con otro`() {
        val board = BoardFactory.beginner()
        assertTrue(board.ports.all { board.tile(it.landHex) != null && board.tile(it.landHex.neighbor(it.side)) == null })
        assertEquals(18, board.ports.flatMap { it.vertices }.distinct().size)
    }

    @Test
    fun `M02 el tablero de principiantes es siempre el mismo y empieza sin piezas`() {
        val games = List(20) {
            GameEngine.newGame(GameConfig(BoardType.BEGINNER), listOf("a", "b", "c"), SeededRng(it.toLong()))
        }
        assertEquals(1, games.map { it.board }.distinct().size)
        assertTrue(games.all { it.buildings.isEmpty() && it.roads.isEmpty() })

        val board = games.first().board
        assertEquals(HexTile(Hex(0, -2), Terrain.ORE, 10), board.tiles.first())
        assertEquals(HexTile(Hex(0, 2), Terrain.WOOL, 11), board.tiles.last())
        assertEquals(Hex(0, 0), board.desert)
        assertEquals(Port(Hex(-1, -1), HexSide.NW, Resource.WOOD), board.ports.last())
    }

    @Test
    fun `M03 ningun 6 u 8 queda al lado de otro`() {
        boards.forEach(::assertNoRedNeighbors)
    }

    @Test
    fun `M03 tampoco con el desierto en cualquier lugar y la espiral desde cualquier esquina`() {
        val ports = BoardFactory.beginner().ports.map { it.resource }
        for (corner in HexSide.entries) {
            for (desert in 0 until 19) {
                val terrains = List(19) { if (it == desert) Terrain.DESERT else Terrain.WOOD }
                assertNoRedNeighbors(BoardFactory.arrange(terrains, ports, corner))
            }
        }
    }

    @Test
    fun `M03 la espiral va hacia hexagonos vecinos y pasa por todos`() {
        for (corner in HexSide.entries) {
            val spiral = BoardFactory.spiral(corner)
            assertEquals(BoardFactory.beginner().tiles.map { it.hex }.toSet(), spiral.toSet())
            assertTrue(spiral.zipWithNext().all { (a, b) -> b in a.neighbors })
        }
    }

    private fun assertNoRedNeighbors(board: Board) {
        val red = board.tiles.filter { it.number == 6 || it.number == 8 }.map { it.hex }.toSet()
        assertEquals(4, red.size)
        assertTrue(red.none { hex -> hex.neighbors.any { it in red } }, "Rojos vecinos: $red")
    }
}
