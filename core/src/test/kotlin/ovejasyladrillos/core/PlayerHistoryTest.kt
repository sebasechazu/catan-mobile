package ovejasyladrillos.core

import kotlin.test.Test
import kotlin.test.assertEquals

class PlayerHistoryTest {
    private val none = List(2) { PlayerStats() }
    private val terms = TradeTerms(ResourceCounts.NONE, ResourceCounts.NONE)

    private fun game(id: String, won: Boolean = false, points: Int = 5, stats: PlayerStats = PlayerStats()) =
        FinishedGame(id, playerCount = 3, won, points, victoryCards = 0, stats)

    @Test
    fun `cada cosa se le cuenta a quien la hizo`() {
        val stats = none.after(
            listOf(
                GameEvent.CardStolen(thief = 0, victim = 1, Resource.WOOL),
                GameEvent.CardStolen(thief = 0, victim = 1, Resource.ORE),
                GameEvent.BankTraded(1, ResourceCounts.NONE, ResourceCounts.NONE),
                GameEvent.LargestArmyChanged(from = null, to = 1),
            ),
        )
        assertEquals(listOf(PlayerStats(stolen = 2), PlayerStats(bankTrades = 1, largestArmies = 1)), stats)
    }

    @Test
    fun `un intercambio cuenta para los dos`() {
        assertEquals(List(2) { PlayerStats(trades = 1) }, none.after(listOf(GameEvent.TradeCompleted(1, 0, 1, terms))))
    }

    @Test
    fun `recuperar la Gran Ruta cuenta de nuevo y perderla no`() {
        val changes = listOf(null to 0, 0 to 1, 1 to 0, 0 to null).map { (from, to) -> GameEvent.LongestRoadChanged(from, to) }
        assertEquals(listOf(2, 1), none.after(changes).map { it.longestRoads })
    }

    @Test
    fun `los neutrales del duelo no llevan cuenta`() {
        assertEquals(none, none.after(listOf(GameEvent.LongestRoadChanged(from = null, to = 2))))
    }

    @Test
    fun `el historial suma partidas, victorias y totales`() {
        val history = PlayerHistory() +
            game("a", won = true, points = 11, stats = PlayerStats(1, 2, 3, 4, 5, 6)) +
            game("b", points = 7, stats = PlayerStats(1, 1, 1, 1, 1, 1))
        assertEquals(2, history.games.size)
        assertEquals(1, history.wins)
        assertEquals(11, history.bestPoints)
        assertEquals(PlayerStats(2, 3, 4, 5, 6, 7), history.totals)
        assertEquals(history, PlayerHistory.fromJson(history.toJson()))
    }

    @Test
    fun `la misma partida no se cuenta dos veces`() {
        val once = PlayerHistory() + game("a")
        assertEquals(once, once + game("a", won = true))
    }

    @Test
    fun `sin partidas esta todo en cero`() {
        assertEquals(0, PlayerHistory().bestPoints)
        assertEquals(PlayerStats(), PlayerHistory().totals)
    }
}
