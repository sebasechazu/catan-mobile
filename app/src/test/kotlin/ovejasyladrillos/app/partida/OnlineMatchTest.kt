package ovejasyladrillos.app.partida

import java.io.IOException
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runBlocking
import ovejasyladrillos.app.version.OutdatedException
import ovejasyladrillos.core.Bot
import ovejasyladrillos.core.CommandResult
import ovejasyladrillos.core.GameBreak
import ovejasyladrillos.core.GameConfig
import ovejasyladrillos.core.GameEngine
import ovejasyladrillos.core.LobbySeat
import ovejasyladrillos.core.NumberedEvent
import ovejasyladrillos.core.OnlineChange
import ovejasyladrillos.core.OnlineStep
import ovejasyladrillos.core.OnlineTable
import ovejasyladrillos.core.PauseAction
import ovejasyladrillos.core.PauseResult
import ovejasyladrillos.core.PauseVote
import ovejasyladrillos.core.PlayRequest
import ovejasyladrillos.core.PlayResult
import ovejasyladrillos.core.PlayerGameView
import ovejasyladrillos.core.RejectReason
import ovejasyladrillos.core.SeededRng
import ovejasyladrillos.core.TableClock
import ovejasyladrillos.core.TablePause
import ovejasyladrillos.core.spectatorViewFrom
import ovejasyladrillos.core.viewFor
import ovejasyladrillos.core.visibleTo

class OnlineMatchTest {
    private val rng = SeededRng(1)
    private var state = GameEngine.newGame(GameConfig(), listOf("ana", "beto", "Yorch"), rng)
    private val me = state.players.indexOfFirst { it.id == "ana" }
    private val sent = mutableListOf<PlayRequest>()
    private var pauseAnswer: () -> PauseResult = { PauseResult.OK }
    private var answer: suspend () -> PlayResult = { PlayResult.Accepted(1) }

    private val match = OnlineMatch(
        "g",
        OnlineTable(state.players.mapIndexed { i, it -> LobbySeat(it.id, i, isBot = it.id == "Yorch") }, state.viewFor(me)),
        // Sin despachar: lo que se manda corre en el momento, hasta la primera espera.
        CoroutineScope(Dispatchers.Unconfined),
        quit = { PlayResult.Accepted(1) },
        sendPause = { pauseAnswer() },
    ) { request ->
        sent += request
        answer()
    }

    /** Las próximas jugadas de la partida, como las manda el servidor. */
    private fun steps(count: Int): List<OnlineStep> = List(count) {
        val active = state.activePlayer
        val command = state.waitingFor.firstNotNullOf { Bot.nextCommand(state.viewFor(it)) }
        val result = GameEngine.apply(state, command, rng) as CommandResult.Accepted
        state = result.state
        OnlineStep(active, result.events.visibleTo(me, active).map { NumberedEvent(0, it) }, state.viewFor(me))
    }

    private fun PlayerGameView.named() = copy(players = players.mapIndexed { i, it -> if (i == me) it.copy(id = "Vos") else it })

    @Test
    fun `muestra de a una jugada y en orden, y la persona es Vos`() {
        assertEquals("Vos", match.view.players[me].id)
        val steps = steps(6)
        match.receive(OnlineChange(steps.take(2)))
        match.receive(OnlineChange(steps.drop(2)))
        assertEquals(6, match.version)
        for (step in steps) {
            assertEquals(step, match.next)
            match.showNext()
            assertEquals(step.view.named(), match.view)
        }
        assertNull(match.next)
        assertTrue(match.log.isNotEmpty())
    }

    @Test
    fun `lo que llega repetido no se muestra dos veces`() {
        val steps = steps(3)
        match.receive(OnlineChange(steps.take(2)))
        match.receive(OnlineChange(steps))
        repeat(3) { match.showNext() }
        assertNull(match.next)
        assertEquals(3, match.view.stateVersion)
    }

    @Test
    fun `despues de mucho afuera se saltea casi todo`() {
        val steps = steps(60)
        match.receive(OnlineChange(steps))
        assertEquals(steps[55], match.next)
        assertEquals(steps[54].view.named(), match.view)
        // Lo salteado no se mueve, pero queda anotado.
        assertNull(match.moves)
        assertTrue(match.log.size > 20)
    }

    @Test
    fun `no deja jugar de nuevo hasta que se ve la jugada`() {
        val command = assertNotNull(Bot.nextCommand(state.viewFor(state.activePlayer)))
        match.play(command)
        assertTrue(match.isBusy)
        match.play(command)
        assertEquals(1, sent.size)
        match.receive(OnlineChange(steps(1)))
        assertTrue(match.isBusy)
        match.showNext()
        assertFalse(match.isBusy)
    }

    @Test
    fun `el reloj nuevo se ve recien con la ultima jugada`() {
        val first = TableClock(turnEndsAt = 5)
        match.receive(OnlineChange(steps(1), clock = first))
        match.showNext()
        assertEquals(first, match.clock)

        val second = TableClock(turnEndsAt = 9)
        match.receive(OnlineChange(steps(2), clock = second))
        match.showNext()
        assertTrue(match.clock != second)
        match.showNext()
        assertEquals(second, match.clock)

        // El servidor corrió el plazo sin que pase nada en la mesa. Una respuesta vieja no cuenta.
        val moved = TableClock(turnEndsAt = 20)
        match.refresh(OnlineTable(match.seats, state.viewFor(me).copy(stateVersion = 1), clock = first))
        assertEquals(second, match.clock)
        match.refresh(OnlineTable(match.seats, state.viewFor(me), clock = moved))
        assertEquals(moved, match.clock)
    }

    @Test
    fun `O11 la votacion frena el reloj, y se avisa como termino`() {
        val frozen = TableClock(turnLeft = 9)
        val vote = PauseVote(by = me, endsAt = 5, voters = setOf(0, 1), yes = setOf(me))
        match.receive(TablePause(0, frozen, vote = vote))
        assertEquals(frozen, match.clock)
        assertNull(match.note)
        val running = TableClock(turnEndsAt = 20)
        match.receive(TablePause(0, running))
        assertEquals(running, match.clock)
        assertNotNull(match.note)

        match.receive(TablePause(0, frozen, rest = GameBreak(closesAt = 90)))
        assertNull(match.note)
        // El reloj de una versión que todavía no llegó viene con ella.
        match.receive(TablePause(7, running))
        assertEquals(frozen, match.clock)
        assertEquals("La partida sigue", match.note)

        match.receive(TablePause(0, TableClock(), hasLapsed = true))
        assertTrue(match.isClosed)
    }

    @Test
    fun `O11 si no se puede pausar dice por que, salvo que se vaya a repetir`() {
        for (result in PauseResult.entries - PauseResult.OK) {
            pauseAnswer = { result }
            match.pause(PauseAction.ASK)
            assertNotNull(match.note, "$result")
            assertFalse(match.isAnswering)
        }
        match.clearNote()
        pauseAnswer = { throw IOException() }
        match.pause(PauseAction.RESUME, quietly = true)
        assertNull(match.note)
        match.pause(PauseAction.RESUME)
        assertNotNull(match.note)
        pauseAnswer = { PauseResult.OK }
        match.pause(PauseAction.RESUME)
        assertNull(match.note)
    }

    @Test
    fun `los dias y los nombres se escriben bien`() {
        val day = 24 * 60 * 60_000L
        assertEquals(listOf("1 día", "1 día", "2 días", "30 días"), listOf(-5, day, day + 1, 30 * day).map(::daysText))
        assertEquals(listOf("48 h", "3 días"), listOf(2 * day, 2 * day + 1).map(::waitText))
        assertEquals(listOf("ana", "ana y beto", "ana, beto y caro"), (1..3).map { listOf("ana", "beto", "caro").take(it).inWords() })
    }

    /** Lo que recibe la persona cuando la reemplazan, con lo que ya jugó la compu en su lugar. */
    private fun leave(player: Int): OnlineChange {
        val active = state.activePlayer
        val gone = GameEngine.abandon(state, player, rng) as CommandResult.Accepted
        state = gone.state
        val view = if (state.players[me].isReplaced) state.spectatorViewFrom(me) else state.viewFor(me)
        return OnlineChange(listOf(OnlineStep(active, gone.events.map { NumberedEvent(0, it) }, view)))
    }

    @Test
    fun `quien abandona queda mirando y deja de ser Vos`() {
        match.abandon()
        assertTrue(match.isBusy)
        assertTrue(sent.isEmpty())
        match.receive(leave(me))
        match.showNext()
        assertFalse(match.isBusy)
        assertTrue(match.view.isWatching)
        assertEquals("ana", match.view.players[me].id)
        assertTrue(match.self != match.human)
        assertEquals("ana abandonó: sigue la compu", match.log.last().text)
        assertFalse(match.isClosed)

        match.receive(leave(state.players.indexOfFirst { it.id == "beto" }))
        match.showNext()
        assertTrue(match.isClosed)
    }

    @Test
    fun `un rechazo libera la pantalla sin cambiar nada`() {
        answer = { PlayResult.Rejected(RejectReason.WRONG_PHASE) }
        val before = match.view
        match.play(assertNotNull(Bot.nextCommand(state.viewFor(state.activePlayer))))
        assertFalse(match.isBusy)
        assertEquals(before, match.view)
        assertNull(match.problem)
    }

    @Test
    fun `O15 si hace falta actualizar no insiste, y lo dice`() {
        answer = { throw OutdatedException() }
        match.play(assertNotNull(Bot.nextCommand(state.viewFor(state.activePlayer))))
        assertFalse(match.isBusy)
        assertEquals(1, sent.size)
        assertEquals("Hace falta actualizar la app.", match.problem)
    }

    @Test
    fun `sin conexion reintenta con el mismo commandId y al final avisa`() = runBlocking {
        val done = CompletableDeferred<Unit>()
        var tries = 0
        answer = {
            if (++tries == 3) done.complete(Unit)
            throw IOException()
        }
        match.play(assertNotNull(Bot.nextCommand(state.viewFor(state.activePlayer))))
        done.await()
        assertEquals(1, sent.distinct().size)
        assertEquals(3, sent.size)
        while (match.isBusy) kotlinx.coroutines.delay(5)
        assertNotNull(match.problem)
        Unit
    }
}
