package ovejasyladrillos.server

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlinx.coroutines.runBlocking
import ovejasyladrillos.core.Bot
import ovejasyladrillos.core.GameCommand
import ovejasyladrillos.core.GameConfig
import ovejasyladrillos.core.PauseAction
import ovejasyladrillos.core.PauseResult
import ovejasyladrillos.core.Phase
import ovejasyladrillos.core.PlayResult
import ovejasyladrillos.core.ResourceCounts
import ovejasyladrillos.core.SeededRng

private const val HOUR = 60 * 60_000L

/** Las partidas con 24 horas por turno. */
class ByTurnsTest {
    private val store = MemoryGameStore()
    private var now = 1_000_000L
    private val pulses = MemoryPulseStore()
    private val people = listOf("ana", "beto")
    private var plays = 0

    private fun service(seed: Long = 1) = GameService(store, SeededRng(seed), clock = { now }, pulses = pulses)

    private suspend fun game(): OnlineGame = store.transact("g") { Decision(it!!) }
    private suspend fun table(uid: String) = store.sentTo("g", uid).last().table
    private suspend fun GameService.play(uid: String, command: GameCommand) = play("g", uid, "c${plays++}", command)
    private suspend fun uidOf(seat: Int) = game().state.players[seat].id
    private suspend fun edit(change: (OnlineGame) -> OnlineGame) = store.transact("g") { Decision(Unit, GameChange(change(it!!), emptyMap())) }

    /** Juega como la compu hasta el turno de una persona, que ya tiró o no según [hasRolled]. */
    private suspend fun GameService.start(vararg rivals: String, hasRolled: Boolean = true): Int {
        create("g", GameConfig(), named(people), bots(*rivals), isByTurns = true)
        while (true) {
            val state = game().state
            if (state.phase == Phase.Turn && state.hasRolled == hasRolled && state.tradeOffer == null) return state.activePlayer
            val (uid, command) = people.firstNotNullOf { uid -> Bot.nextCommand(table(uid).view)?.let { uid to it } }
            assertIs<PlayResult.Accepted>(play(uid, command))
        }
    }

    private suspend fun give(vararg hands: Pair<Int, ResourceCounts>) = edit { g ->
        g.copy(state = g.state.copy(players = g.state.players.mapIndexed { i, p -> p.copy(hand = hands.toMap()[i] ?: ResourceCounts.NONE) }))
    }

    /** Hace salir un 7 con ocho cartas en la mano del otro, cuando al turno le quedan [left]. */
    private suspend fun GameService.rollSeven(left: Long): Int {
        val active = start(hasRolled = false)
        val ends = table("ana").clock.turnEndsAt!!
        now = ends - left
        while (game().state.phase !is Phase.Discard) {
            edit { g ->
                g.copy(
                    state = g.state.copy(
                        phase = Phase.Turn, activePlayer = active, hasRolled = false,
                        players = g.state.players.mapIndexed { i, p -> p.copy(hand = if (i != active) ResourceCounts(4, 4, 0, 0, 0) else ResourceCounts.NONE) },
                    ),
                )
            }
            assertIs<PlayResult.Accepted>(play(uidOf(active), GameCommand.RollDice(active)))
        }
        return active
    }

    @Test
    fun `O07 cada turno tiene 24 horas y vence aunque nadie abra la app`() = runBlocking {
        val service = service()
        val active = service.start()
        assertTrue(table("ana").isByTurns)
        val ends = table("ana").clock.turnEndsAt!!
        assertEquals(now + 24 * HOUR, ends)
        now = ends - 1
        service.expire("g")
        assertEquals(active, game().state.activePlayer)

        now = ends
        service.expire("g")
        assertEquals(1 - active, game().state.activePlayer)
        assertEquals(1, game().state.players[active].missedTurns)
        assertEquals(now + 24 * HOUR, table("ana").clock.turnEndsAt)
    }

    @Test
    fun `O09 el 7 da 12 horas para descartar y despues quedan al menos 4`() = runBlocking {
        val service = service(3)
        val active = service.rollSeven(left = HOUR)
        val other = uidOf(1 - active)
        assertEquals(now + 12 * HOUR, table(other).clock.answerBy)
        assertNull(table(other).clock.turnEndsAt)

        now += 12 * HOUR
        service.expire("g")
        assertEquals(4, game().state.players[1 - active].hand.total)
        assertEquals(active, game().state.activePlayer)
        assertEquals(now + 4 * HOUR, table(other).clock.turnEndsAt)
    }

    @Test
    fun `O09 si le quedaba mas de 4 horas lo conserva`() = runBlocking {
        val service = service(3)
        val active = service.rollSeven(left = 20 * HOUR)
        val other = 1 - active
        now += HOUR
        assertIs<PlayResult.Accepted>(service.play(uidOf(other), GameCommand.Discard(other, ResourceCounts(4, 0, 0, 0, 0))))
        assertEquals(now + 20 * HOUR, table("ana").clock.turnEndsAt)
    }

    @Test
    fun `O09 si el turno ya habia vencido, despues de los descartes termina`() = runBlocking {
        val service = service(3)
        val active = service.rollSeven(left = HOUR)
        edit { g ->
            val state = g.state.copy(turnExpired = true)
            g.copy(state = state, clock = g.clock.after(state, g.bots, TurnTimes.BY_TURNS, now))
        }
        now += 12 * HOUR
        service.expire("g")
        assertEquals(1 - active, game().state.activePlayer)
    }

    @Test
    fun `O24 si vence durante una caida quedan 4 horas, sin castigo`() = runBlocking {
        val service = service()
        val active = service.start()
        now = table("ana").clock.turnEndsAt!! + 60_001
        service.expire("g")
        assertEquals(active, game().state.activePlayer)
        assertEquals(0, game().state.players[active].missedTurns)
        assertEquals(now + 4 * HOUR, table("ana").clock.turnEndsAt)
    }

    @Test
    fun `O24 si se cae durante un descarte hay 4 horas mas`() = runBlocking {
        val service = service(3)
        val other = 1 - service.rollSeven(left = HOUR)
        now += 12 * HOUR + 60_001
        service.expire("g")
        assertEquals(8, game().state.players[other].hand.total)
        assertEquals(now + 4 * HOUR, table(uidOf(other)).clock.answerBy)
    }

    @Test
    fun `C06 la compu contesta en el momento, aunque la oferta tambien sea para otra persona`() = runBlocking {
        val service = service(4)
        val active = service.start("Yorch")
        val bot = game().bots.single()
        val other = (setOf(0, 1, 2) - active - bot).single()
        // A la compu no le alcanza, así que la rechaza y queda esperando solo la persona.
        give(active to ResourceCounts(1, 0, 0, 0, 0), other to ResourceCounts(0, 0, 0, 0, 1))
        val offer = GameCommand.OfferTrade(active, ResourceCounts(1, 0, 0, 0, 0), ResourceCounts(0, 0, 0, 0, 1), setOf(bot, other))
        assertIs<PlayResult.Accepted>(service.play(uidOf(active), offer))
        assertEquals(setOf(other), game().state.waitingFor.toSet())
        assertNull(game().clock.wait)
        assertNotNull(table("ana").clock.turnEndsAt)
    }

    @Test
    fun `C06 la compu nunca frena el turno esperando a una persona`() = runBlocking {
        for (seed in 1L..4L) {
            val service = service(seed)
            val id = "g$seed"
            service.create(id, GameConfig(), named(people), bots("Yorch", "Turco"), isByTurns = true)
            suspend fun current(): OnlineGame = store.transact(id) { Decision(it!!) }
            while (current().state.winner == null) {
                val game = current()
                // Los descartes sí se esperan, y tienen su plazo.
                assertTrue(game.state.activePlayer !in game.bots || game.state.phase is Phase.Discard, "La compu quedó esperando en ${game.state.phase}")
                val (uid, command) = people.firstNotNullOf { uid -> Bot.nextCommand(store.sentTo(id, uid).last().table.view)?.let { uid to it } }
                assertIs<PlayResult.Accepted>(service.play(id, uid, "c${plays++}", command))
            }
        }
    }

    @Test
    fun `por turnos no se pausa`() = runBlocking {
        val service = service()
        service.start()
        assertEquals(PauseResult.NOT_NOW, service.pause("g", "ana", PauseAction.ASK))
        assertNull(game().pause.vote)
    }
}
