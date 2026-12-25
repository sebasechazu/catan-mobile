package ovejasyladrillos.app.partida

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlinx.coroutines.runBlocking
import ovejasyladrillos.app.fakePreferences
import ovejasyladrillos.core.Bot
import ovejasyladrillos.core.CommandResult
import ovejasyladrillos.core.DevCard
import ovejasyladrillos.core.DiceRoll
import ovejasyladrillos.core.EdgeId
import ovejasyladrillos.core.GameConfig
import ovejasyladrillos.core.GameEngine
import ovejasyladrillos.core.GameEvent
import ovejasyladrillos.core.Hex
import ovejasyladrillos.core.NumberedEvent
import ovejasyladrillos.core.OnlineChange
import ovejasyladrillos.core.OnlineStep
import ovejasyladrillos.core.PlayerGameView
import ovejasyladrillos.core.Resource
import ovejasyladrillos.core.ResourceCounts
import ovejasyladrillos.core.SeededRng
import ovejasyladrillos.core.TradeTerms
import ovejasyladrillos.core.viewFor
import ovejasyladrillos.core.visibleTo

class RecapTest {
    private val start = GameEngine.newGame(GameConfig(), listOf("Vos", "Beto", "Caro"), SeededRng(1)).viewFor(0)
        .let { view -> view.copy(players = view.players.mapIndexed { i, it -> it.copy(id = listOf("Vos", "Beto", "Caro")[i]) }) }

    private fun view(active: Int) = start.copy(activePlayer = active)
    private fun step(active: Int, vararg events: GameEvent) = OnlineStep(active, events.map { NumberedEvent(0, it) }, start)
    private fun roll(player: Int, a: Int, b: Int) = GameEvent.DiceRolled(player, DiceRoll(a, b))
    private val robber = GameEvent.RobberMoved(1, Hex(0, 0), Hex(1, 0))
    private val brick = ResourceCounts.of(Resource.BRICK)
    private val wool = ResourceCounts.of(Resource.WOOL)

    private fun texts(vararg steps: OnlineStep, active: Int = 0) = recap(steps.toList(), view(active), isAll = true)!!.map { "${it.player}: ${it.text}" }

    @Test
    fun `cuenta un renglon por turno desde el ultimo propio`() {
        val road = GameEvent.RoadBuilt(2, EdgeId(0, 0, EdgeId.Side.E))
        assertEquals(
            listOf("1: Sacó 6. Cobraste 1 arcilla.", "2: Sacó 5. Puso 2 caminos. Tiene la Gran Ruta."),
            texts(
                step(1, roll(1, 1, 1)),
                step(0, roll(0, 1, 2)), step(0, GameEvent.TurnStarted(1, 5)),
                step(1, roll(1, 2, 4), GameEvent.ResourcesProduced(mapOf(0 to brick, 2 to wool))), step(1, GameEvent.TurnStarted(2, 6)),
                step(2, roll(2, 2, 3), GameEvent.ResourcesProduced(emptyMap())), step(2, road), step(2, road, GameEvent.LongestRoadChanged(null, 2)),
                step(2, GameEvent.TurnStarted(0, 7)),
            ),
        )
    }

    @Test
    fun `lo que le hicieron a la persona se dice, y un robo ajeno no dice que carta fue`() {
        assertEquals(
            listOf("1: Sacó 7. Descartaste 1 lana. Te robó 1 arcilla.", "2: Jugó Caballero. Le robó una carta a Beto. Te sacó el Gran Ejército."),
            texts(
                step(1, roll(1, 3, 4)), step(1, GameEvent.CardsDiscarded(2, wool)), step(1, GameEvent.CardsDiscarded(0, wool)),
                step(1, robber, GameEvent.CardStolen(1, 0, Resource.BRICK)),
                step(2, GameEvent.DevCardPlayed(2, DevCard.KNIGHT), robber, GameEvent.CardStolen(2, 1, null), GameEvent.LargestArmyChanged(0, 2)),
            ),
        )
        assertEquals(
            listOf("1: Jugó Monopolio. Se llevó 3 lana, 2 de las tuyas. Te dio 1 lana por 1 arcilla. Cambió con Caro. Compró una carta de desarrollo."),
            texts(
                step(1, GameEvent.DevCardPlayed(1, DevCard.MONOPOLY), GameEvent.MonopolyTaken(1, Resource.WOOL, mapOf(0 to 2, 2 to 1))),
                step(1, GameEvent.TradeCompleted(1, 1, 0, TradeTerms(wool, brick))), step(1, GameEvent.TradeCompleted(2, 1, 2, TradeTerms(wool, brick))),
                step(1, GameEvent.DevCardBought(1, null)),
            ),
        )
    }

    @Test
    fun `el turno que se vencio se cuenta, y el que esta jugando no`() {
        val expired = arrayOf(step(0, roll(0, 5, 5)), step(1, roll(1, 1, 1)), step(0, GameEvent.TurnExpired(0), roll(0, 4, 4), GameEvent.CardLost(0, Resource.WOOL)), step(2, roll(2, 6, 6)))
        val rows = listOf("1: Sacó 2.", "0: Sacaste 8. Se te terminó el tiempo. Perdiste 1 lana.", "2: Sacó 12.")
        assertEquals(rows, texts(*expired))
        assertEquals(rows, texts(*expired, step(0, roll(0, 3, 3))))
        // Recién terminó el suyo.
        assertEquals(emptyList(), texts(step(1, roll(1, 1, 1)), step(0, roll(0, 5, 5)), active = 1))
        assertEquals(emptyList(), texts())
    }

    @Test
    fun `si faltan jugadas pide mas viejas, y no mas de las que hacen falta`() = runBlocking {
        // El principio del turno propio puede no estar: no se sabe si se venció.
        assertNull(recap(listOf(step(0, roll(0, 1, 1)), step(1, roll(1, 1, 1))), view(2), isAll = false))
        assertNotNull(recap(listOf(step(2), step(0, roll(0, 1, 1)), step(1, roll(1, 1, 1))), view(2), isAll = false))

        // Una partida de verdad, que va jugando la compu.
        val rng = SeededRng(3)
        var state = GameEngine.newGame(GameConfig(), listOf("Vos", "Beto", "Caro"), rng)
        val me = state.players.indexOfFirst { it.id == "Vos" }
        val changes = mutableListOf<OnlineChange>()
        repeat(300) {
            if (state.winner != null) return@repeat
            val active = state.activePlayer
            val command = state.waitingFor.firstNotNullOf { Bot.nextCommand(state.viewFor(it)) }
            val result = GameEngine.apply(state, command, rng) as CommandResult.Accepted
            state = result.state
            changes += OnlineChange(listOf(OnlineStep(active, result.events.visibleTo(me, active).map { NumberedEvent(0, it) }, state.viewFor(me))))
        }
        var asked = 0
        val past = loadPast(state.viewFor(me)) { until, count ->
            asked++
            changes.filter { it.steps.last().view.stateVersion <= until }.takeLast(count)
        }
        val all: PlayerGameView = state.viewFor(me)
        assertEquals(recap(changes.flatMap { it.steps }, all, isAll = true), past.rows)
        assertTrue(past.rows.size <= 2 && past.rows.none { it.player == me })
        assertTrue(asked in 1..3, "$asked")
        assertEquals(changes.flatMap { it.steps }.takeLast(past.steps.size), past.steps)
    }

    @Test
    fun `lo que ya se vio en este celular no se cuenta de nuevo`() {
        val seen = SeenGames(fakePreferences(mutableMapOf()), "ana")
        assertTrue(seen.isNew("g", 5))
        seen.save("g", 5)
        assertFalse(seen.isNew("g", 5))
        assertTrue(seen.isNew("g", 6))
        assertTrue(seen.isNew("otra", 5))
    }
}
