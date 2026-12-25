package ovejasyladrillos.server

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.runBlocking
import ovejasyladrillos.core.Bot
import ovejasyladrillos.core.GameCommand
import ovejasyladrillos.core.GameConfig
import ovejasyladrillos.core.GameEvent
import ovejasyladrillos.core.PlayResult
import ovejasyladrillos.core.PlayerGameView
import ovejasyladrillos.core.RejectReason
import ovejasyladrillos.core.SeededRng
import ovejasyladrillos.core.refusal

class GameServiceTest {
    private val store = MemoryGameStore()
    private val people = listOf("ana", "beto")

    private fun service(seed: Long) = GameService(store, SeededRng(seed))

    private suspend fun view(uid: String, game: String = "g"): PlayerGameView = store.sentTo(game, uid).last().table.view

    private suspend fun game(id: String = "g"): OnlineGame = store.transact(id) { Decision(it!!) }

    /** La próxima jugada de alguna persona, elegida como la compu, solo con lo que recibió. */
    private suspend fun next(game: String = "g", uids: List<String> = people): Pair<String, GameCommand>? =
        uids.firstNotNullOfOrNull { uid -> Bot.nextCommand(view(uid, game))?.let { uid to it } }

    @Test
    fun `O13 dos personas y dos compus llegan al final`() = runBlocking {
        for (seed in 1L..10L) {
            val id = "g$seed"
            val service = service(seed)
            service.create(id, GameConfig(), named(people), bots("Yorch", "Turco"))
            var plays = 0
            var offers = 0
            while (view("ana", id).winner == null) {
                // La app no ofrece aceptar lo que no se tiene: nadie puede quedar esperando por eso.
                for (person in people) assertNull(view(person, id).refusal())
                if (view("ana", id).tradeOffer != null) offers++
                val (uid, command) = assertNotNull(next(id), "Semilla $seed: nadie juega")
                assertIs<PlayResult.Accepted>(service.play(id, uid, "c${plays++}", command), "Semilla $seed: $command")
                assertTrue(plays < 5_000, "Semilla $seed: no termina")
            }
            assertEquals(100, game(id).processed.size)
            assertTrue(offers > 0)
            val state = game(id).state
            for (uid in people) {
                val updates = store.sentTo(id, uid)
                // Lo último de cada avance es lo que ve quien abre la partida recién ahí.
                for (update in updates.drop(1)) assertEquals(update.table.view, update.change!!.steps.last().view)
                val end = assertNotNull(updates.last().change!!.end)
                assertEquals(state.players.indices.map(state::totalPoints), end.points)
                assertEquals(updates.last().table.end, end)
                // O18: queda anotada una vez, y recibe solo lo suyo.
                val seat = state.players.indexOfFirst { it.id == uid }
                val result = assertNotNull(end.result)
                assertEquals(listOf(true, 4, seat == state.winner, end.points[seat]), listOf(result.online, result.playerCount, result.won, result.points))
                assertEquals(game(id).stats[seat], result.stats)
                assertEquals(result, store.history(uid).games.single { it.id == id })
                assertEquals(seed.toInt(), store.history(uid).games.size)
                assertTrue(updates.dropLast(1).all { it.change?.end == null })
                val rolls = updates.flatMap { it.change?.steps.orEmpty() }.flatMap { it.events }.count { it.event is GameEvent.DiceRolled }
                assertEquals(rolls, end.facts.rolls.values.sum())
            }
        }
    }

    @Test
    fun `O01 y O02 cada persona recibe solo lo suyo, numerado sin saltos`() = runBlocking {
        val uids = listOf("ana", "beto", "caro")
        var hiddenThefts = 0
        for (seed in 1L..10L) {
            val id = "g$seed"
            val service = service(seed)
            service.create(id, GameConfig(), named(uids), bots("Yorch"))
            var plays = 0
            while (view("ana", id).winner == null) {
                val (uid, command) = assertNotNull(next(id, uids))
                assertIs<PlayResult.Accepted>(service.play(id, uid, "c${plays++}", command))
                val state = game(id).state
                for (person in uids) {
                    val seen = view(person, id)
                    val seat = seen.player
                    assertEquals(person, state.players[seat].id)
                    assertEquals(state.players[seat].hand, seen.hand)
                    assertEquals(state.players.map { it.hand.total.toInt() }, seen.players.map { it.handSize })
                }
            }
            for (person in uids) {
                val seat = view(person, id).player
                val events = store.sentTo(id, person).flatMap { it.change?.steps.orEmpty() }.flatMap { step -> step.events.map { step.active to it } }
                assertEquals((1L..events.size).toList(), events.map { it.second.seq })
                for ((active, numbered) in events) when (val event = numbered.event) {
                    is GameEvent.CardStolen -> {
                        assertEquals(seat == event.thief || seat == event.victim, event.resource != null)
                        if (event.resource == null) hiddenThefts++
                    }
                    is GameEvent.DevCardBought -> assertEquals(seat == event.player, event.card != null)
                    is GameEvent.TradeOffered -> assertTrue(seat == active || event.to == setOf(seat))
                    else -> Unit
                }
            }
        }
        assertTrue(hiddenThefts > 0)
    }

    @Test
    fun `O05 no se juega por otro, fuera de turno ni en una partida ajena`() = runBlocking {
        val service = service(1)
        service.create("g", GameConfig(), named(people), emptyList())
        val before = game()
        val (uid, command) = assertNotNull(next())
        val other = people.single { it != uid }

        // La jugada vale, pero es del otro.
        assertEquals(PlayResult.Rejected(RejectReason.NOT_YOUR_TURN), service.play("g", other, "1", command))
        val own = GameCommand.RollDice(view(other).player)
        assertEquals(PlayResult.Rejected(RejectReason.NOT_YOUR_TURN), service.play("g", other, "2", own))
        assertEquals(PlayResult.NotPlaying, service.play("g", "intruso", "3", command))
        assertEquals(PlayResult.NotPlaying, service.play("otra", uid, "4", command))
        assertEquals(before, game())
    }

    @Test
    fun `O05 nadie juega por la compu`() = runBlocking {
        val service = service(1)
        service.create("g", GameConfig(), named(people), bots("Yorch"))
        assertNull(game().seatOf("Yorch"))
        assertEquals(PlayResult.NotPlaying, service.play("g", "Yorch", "1", GameCommand.RollDice(0)))
    }

    @Test
    fun `O06 una jugada reenviada cuenta una sola vez`() = runBlocking {
        val service = service(1)
        service.create("g", GameConfig(), named(people), bots("Yorch"))
        val (uid, command) = assertNotNull(next())
        // Varias a la vez, como con dos celulares o un reenvío que se cruza.
        val results = List(8) { async { service.play("g", uid, "misma", command) } }.awaitAll()
        assertIs<PlayResult.Accepted>(results.first())
        assertEquals(1, results.distinct().size)
        assertEquals(1, game().processed.size)

        // Más adelante, tampoco.
        val (nextUid, nextCommand) = assertNotNull(next())
        service.play("g", nextUid, "otra", nextCommand)
        val after = game()
        assertEquals(results.first(), service.play("g", uid, "misma", command))
        assertEquals(after, game())
    }

    @Test
    fun `O06 la misma cuenta en dos celulares no juega dos veces`() = runBlocking {
        val service = service(1)
        service.create("g", GameConfig(), named(people), emptyList())
        val (uid, command) = assertNotNull(next())
        // Cada celular manda su propia jugada, mirando el mismo tablero.
        val results = listOf("celular-1", "celular-2").map { async { service.play("g", uid, it, command) } }.awaitAll()
        assertEquals(1, results.count { it is PlayResult.Accepted })
        assertEquals(1, results.count { it is PlayResult.Rejected })
        assertEquals(1, game().state.stateVersion)
    }

    @Test
    fun `O06 el mismo commandId de otra persona es otra jugada`() = runBlocking {
        val service = service(1)
        service.create("g", GameConfig(), named(people), emptyList())
        val (uid, command) = assertNotNull(next())
        assertIs<PlayResult.Accepted>(service.play("g", uid, "1", command))
        val other = people.single { it != uid }
        assertIs<PlayResult.Rejected>(service.play("g", other, "1", GameCommand.RollDice(view(other).player)))
        Unit
    }

    @Test
    fun `una jugada rechazada no guarda ni manda nada`() = runBlocking {
        val service = service(1)
        service.create("g", GameConfig(), named(people), emptyList())
        val (uid, _) = assertNotNull(next())
        val before = game()
        val sent = store.sentTo("g", uid)
        assertIs<PlayResult.Rejected>(service.play("g", uid, "1", GameCommand.RollDice(view(uid).player)))
        assertEquals(before, game())
        assertEquals(sent, store.sentTo("g", uid))
    }
}
