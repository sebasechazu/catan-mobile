package ovejasyladrillos.core

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class GameFactsTest {
    private val start = GameEngine.newGame(GameConfig(), listOf("a", "b", "c"), SeededRng(1))

    private fun rolled(first: Int, second: Int) = GameEvent.DiceRolled(0, DiceRoll(first, second))

    @Test
    fun `cuenta cuantas veces salio cada numero, tambien los que no salieron`() {
        val rolls = emptyMap<Int, Int>().afterRolls(listOf(rolled(1, 1), rolled(3, 4))).afterRolls(listOf(rolled(2, 5)))
        val facts = GameFacts.of(start, rolls, List(3) { PlayerStats() })
        assertEquals((2..12).toList(), facts.rolls.keys.toList())
        assertEquals(mapOf(2 to 1, 7 to 2), facts.rolls.filterValues { it > 0 })
    }

    @Test
    fun `suma lo que cobraron todos`() {
        val events = listOf(
            GameEvent.ResourcesProduced(mapOf(0 to ResourceCounts(wood = 2), 2 to ResourceCounts(wood = 1, ore = 1))),
            GameEvent.ResourcesProduced(mapOf(0 to ResourceCounts(wool = 1))),
        )
        val stats = List(3) { PlayerStats() }.after(events)
        assertEquals(ResourceCounts(wood = 2, wool = 1), stats[0].produced)
        assertEquals(ResourceCounts(wood = 3, wool = 1, ore = 1), GameFacts.of(start, emptyMap(), stats).produced)
    }

    @Test
    fun `los que empatan van todos, y sin robos no hay nadie`() {
        val stolen = listOf(2, 0, 2).map { PlayerStats(stolen = it) }
        assertEquals(Leaders(listOf(0, 2), 2), GameFacts.of(start, emptyMap(), stolen).thieves)
        assertNull(GameFacts.of(start, emptyMap(), List(3) { PlayerStats() }).thieves)
    }

    @Test
    fun `el camino mas largo sale del tablero`() {
        assertNull(GameFacts.of(start, emptyMap(), List(3) { PlayerStats() }).roads)
        val hex = Hex(0, 0)
        val roads = mapOf(hex.edge(HexSide.NE) to 1, hex.edge(HexSide.E) to 1, hex.edge(HexSide.W) to 0)
        assertEquals(Leaders(listOf(1), 2), GameFacts.of(start.copy(roads = roads), emptyMap(), List(3) { PlayerStats() }).roads)
    }
}
