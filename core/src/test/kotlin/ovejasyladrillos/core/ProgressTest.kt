package ovejasyladrillos.core

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class ProgressTest {
    private fun history(vararg games: FinishedGame) = PlayerHistory(games.toList())

    /** Una partida de 3 perdida y con una ciudad: no alcanza para ningún logro. */
    private fun game(
        won: Boolean = false,
        playerCount: Int = 3,
        victoryCards: Int = 0,
        stats: PlayerStats = PlayerStats(cities = 1),
    ) = FinishedGame("x", playerCount, won, points = 5, victoryCards, stats)

    @Test
    fun `50 por terminar y 50 mas por ganar`() {
        assertEquals(0, history().xp)
        assertEquals(50, history(game()).xp)
        assertEquals(150, history(game(), game(won = true)).xp)
    }

    @Test
    fun `O18 online da 25 mas`() {
        assertEquals(75, game().copy(online = true).xp)
        assertEquals(125, game(won = true).copy(online = true).xp)
    }

    @Test
    fun `cada nivel cuesta 100 mas que el anterior`() {
        assertEquals(Level(1, 0, 100), Level.of(0))
        assertEquals(Level(1, 99, 100), Level.of(99))
        assertEquals(Level(2, 0, 200), Level.of(100))
        assertEquals(Level(2, 199, 200), Level.of(299))
        assertEquals(Level(3, 0, 300), Level.of(300))
    }

    /** Lo que le falta un poco, y lo que ya alcanza. */
    private val cases: Map<Achievement, Pair<PlayerHistory, PlayerHistory>> = mapOf(
        Achievement.FIRST_COLONY to (history(game()) to history(game(won = true))),
        Achievement.MINIMALIST to
            (history(game(won = true), game(stats = PlayerStats())) to history(game(won = true, stats = PlayerStats()))),
        Achievement.THIEF to accumulated(4 to 5, 5 to 5) { copy(stolen = it) },
        Achievement.ROAD_LORD to accumulated(1 to 1, 2 to 1) { copy(longestRoads = it) },
        Achievement.COMMANDER to accumulated(1 to 1, 2 to 1) { copy(largestArmies = it) },
        Achievement.TRADER to accumulated(4 to 5, 5 to 5) { copy(trades = it) },
        // En una sola partida: 4 y 4 no alcanzan.
        Achievement.BANK_KING to accumulated(4 to 4, 0 to 5) { copy(bankTrades = it) },
        Achievement.HIDDEN_STRATEGIST to
            (history(game(victoryCards = 2), game(won = true, victoryCards = 1)) to history(game(won = true, victoryCards = 2))),
        Achievement.DUELIST to
            (history(game(playerCount = 2), game(won = true)) to history(game(won = true, playerCount = 2))),
        Achievement.MARATHON to (history(*Array(9) { game() }) to history(*Array(10) { game() })),
    )

    private fun accumulated(short: Pair<Int, Int>, enough: Pair<Int, Int>, set: PlayerStats.(Int) -> PlayerStats) =
        listOf(short, enough).map { (a, b) -> history(*listOf(a, b).map { game(stats = PlayerStats(cities = 1).set(it)) }.toTypedArray()) }
            .let { it[0] to it[1] }

    @Test
    fun `cada logro se consigue en su momento y no antes`() {
        assertEquals(Achievement.entries.toSet(), cases.keys)
        for ((achievement, case) in cases) {
            val (short, enough) = case
            assertFalse(achievement in short.achievements, "$achievement antes de tiempo")
            assertTrue(achievement in enough.achievements, "$achievement no se consiguió")
        }
    }

    @Test
    fun `lo juntado no pasa de lo que se pide`() {
        val history = history(game(stats = PlayerStats(stolen = 25)))
        assertEquals(10, Achievement.THIEF.progress(history))
        assertEquals(0, Achievement.THIEF.progress(history()))
    }

    @Test
    fun `sin partidas no hay logros`() {
        assertEquals(emptySet(), history().achievements)
    }
}
