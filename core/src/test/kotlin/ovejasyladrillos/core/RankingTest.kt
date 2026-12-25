package ovejasyladrillos.core

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class RankingTest {
    /** Una partida terminada, con [points] cartas de Punto de Victoria cada uno. */
    private fun finished(points: List<Int>, winner: Int?, replaced: Set<Int> = emptySet()): GameState {
        val state = GameEngine.newGame(GameConfig(), List(points.size) { "j$it" }, SeededRng(1))
        return state.copy(
            phase = winner?.let(Phase::GameOver) ?: Phase.Turn,
            players = state.players.mapIndexed { i, player -> player.copy(devCards = List(points[i]) { DevCard.VICTORY_POINT }, isReplaced = i in replaced) },
        )
    }

    private fun points(vararg points: Int, winner: Int? = 0, replaced: Set<Int> = emptySet(), bots: Set<Int> = emptySet()) =
        finished(points.toList(), winner, replaced).rankingPoints(bots)

    @Test
    fun `O17 cada puesto suma lo de la tabla`() {
        assertEquals(listOf(3, 0), points(10, 9))
        assertEquals(listOf(3, 0, 1), points(10, 4, 7))
        assertEquals(listOf(3, 1, 0, 2), points(10, 5, 4, 8))
        assertEquals(listOf(0, 1, 3), points(4, 7, 10, winner = 2))
    }

    @Test
    fun `O17 los que empatan cobran el puesto mas alto`() {
        assertEquals(listOf(3, 2, 2, 0), points(10, 6, 6, 5))
        assertEquals(listOf(3, 2, 1, 1), points(10, 7, 6, 6))
        assertEquals(listOf(3, 2, 2, 2), points(10, 6, 6, 6))
        // Se gana en el turno propio: otro puede tener los mismos puntos.
        assertEquals(listOf(3, 1, 0), points(10, 10, 6))
    }

    @Test
    fun `O17 el reemplazado cobra 0 pero ocupa su puesto`() {
        assertEquals(listOf(3, 0, 1, 0), points(10, 8, 6, 5, replaced = setOf(1)))
        // Si gana la compu en su lugar, los demás van del segundo para abajo.
        assertEquals(listOf(0, 2, 1, 0), points(10, 8, 6, 5, replaced = setOf(0)))
    }

    @Test
    fun `O17 con la compu desde el principio, o sin terminar, no suma`() {
        assertNull(points(10, 8, 6, bots = setOf(2)))
        assertNull(points(9, 8, 6, winner = null))
    }

    @Test
    fun `la tabla ordena por puntos, comparte puestos y deja afuera a quien no jugo`() {
        val ranking = Ranking.of(
            mapOf("dani" to Score(), "caro" to Score(4, 1, 3), "Beto" to Score(4, 1, 2), "ana" to Score(4, 0, 4), "eva" to Score(9, 3, 3), "flor" to Score(0, 0, 1)),
            you = "ana",
        )
        assertEquals(listOf("eva" to 1, "Beto" to 2, "caro" to 2, "ana" to 2, "flor" to 5), ranking.entries.map { it.name to it.place })
        assertEquals(listOf("ana"), ranking.entries.filter { it.isYou }.map { it.name })
    }
}
