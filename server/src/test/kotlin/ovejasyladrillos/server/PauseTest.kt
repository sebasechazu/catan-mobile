package ovejasyladrillos.server

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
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
import ovejasyladrillos.core.PausedGame
import ovejasyladrillos.core.Phase
import ovejasyladrillos.core.PlayResult
import ovejasyladrillos.core.Presence
import ovejasyladrillos.core.RejectReason
import ovejasyladrillos.core.ResourceCounts
import ovejasyladrillos.core.SeededRng

private const val MINUTE = 60_000L
private const val DAY = 24 * 60 * MINUTE

class PauseTest {
    private val store = MemoryGameStore()
    private val times = TurnTimes()
    private var now = 1_000_000L
    private val pulses = MemoryPulseStore()
    private val alarms = mutableListOf<Long>()
    private val people = listOf("ana", "beto", "caro")
    private var plays = 0

    /** Desde cuándo no está cada uno, por uid. */
    private val gone = mutableMapOf<String, Long>()
    private var isBroken = false
    private val presence = object : PresenceStore by NoPresence {
        override suspend fun read(room: String) =
            if (isBroken) error("No contesta") else people.associate { "nombre-$it" to (gone[it]?.let { at -> Presence(lastSeenAt = at) } ?: Presence(mapOf("x" to true))) }
    }
    private val service = GameService(store, SeededRng(1), times, { now }, { _, at -> alarms += at }, pulses, presence)

    private suspend fun game(): OnlineGame = store.transact("g") { Decision(it!!) }
    private suspend fun table(uid: String) = store.sentTo("g", uid).last().table
    private suspend fun seen(uid: String) = assertNotNull(store.sentTo("g", uid).last().pause)
    private suspend fun edit(change: (OnlineGame) -> OnlineGame) = store.transact("g") { Decision(Unit, GameChange(change(it!!), emptyMap())) }
    private suspend fun pause(uid: String, action: PauseAction) = service.pause("g", uid, action)
    private suspend fun ok(uid: String, action: PauseAction) = assertEquals(PauseResult.OK, pause(uid, action))
    private suspend fun play(uid: String, command: GameCommand) = service.play("g", uid, "c${plays++}", command)
    private suspend fun seat(uid: String) = game().state.players.indexOfFirst { it.id == uid }

    private suspend fun playUntil(stop: (OnlineGame) -> Boolean): OnlineGame {
        while (true) {
            val game = game()
            if (stop(game)) return game
            check(game.state.winner == null) { "Terminó sin llegar" }
            val (uid, command) = people.firstNotNullOf { uid -> Bot.nextCommand(table(uid).view)?.let { uid to it } }
            assertIs<PlayResult.Accepted>(play(uid, command))
        }
    }

    private fun OnlineGame.isFreeTurn() = state.phase == Phase.Turn && state.hasRolled && state.tradeOffer == null && state.activePlayer !in computers

    /** Llega a un turno de una persona, que ya tiró. Devuelve su uid. */
    private suspend fun start(): String {
        service.create("g", GameConfig(), named(people), bots("Yorch"))
        return playUntil { it.isFreeTurn() }.let { it.state.players[it.state.activePlayer].id }
    }

    private suspend fun stopGame() {
        ok("ana", PauseAction.ASK)
        ok("beto", PauseAction.ACCEPT)
        ok("caro", PauseAction.ACCEPT)
        assertNotNull(game().pause.rest)
    }

    @Test
    fun `O11 con todos de acuerdo se pausa, y sigue cuando estan todos con lo que quedaba del turno`() = runBlocking {
        val active = start()
        val ends = table("ana").clock.turnEndsAt!!
        now += MINUTE
        val left = ends - now

        ok("ana", PauseAction.ASK)
        for (uid in people) assertEquals(left, seen(uid).clock.turnLeft)
        now += 20_000
        ok("beto", PauseAction.ACCEPT)
        assertNull(game().pause.rest)
        ok("caro", PauseAction.ACCEPT)
        val closesAt = now + 30 * DAY
        for (uid in people) {
            assertEquals(closesAt, seen(uid).rest?.closesAt)
            assertEquals(left, seen(uid).clock.turnLeft)
            assertEquals(PausedGame(closesAt), game().pausedFor(seat(uid)))
        }
        // El despertador no llega tan lejos.
        assertFalse(closesAt in alarms)

        now += 3 * DAY
        service.expire("g")
        ok("beto", PauseAction.RESUME)
        assertEquals(PausedGame(closesAt, "nombre-beto", now), game().pausedFor(seat("ana")))
        ok("ana", PauseAction.RESUME)
        assertEquals(setOf(seat("ana"), seat("beto")), seen("caro").rest!!.arrived)
        ok("caro", PauseAction.RESUME)
        assertNull(seen("ana").rest)
        assertEquals(now + left, seen("ana").clock.turnEndsAt)
        assertEquals(now + left, alarms.last())
        assertIs<PlayResult.Accepted>(play(active, GameCommand.EndTurn(seat(active))))
        assertNull(game().pausedFor(seat("ana")))
    }

    @Test
    fun `O11 al volver quedan 2 minutos como minimo`() = runBlocking {
        start()
        now = table("ana").clock.turnEndsAt!! - 5_000
        stopGame()
        now += DAY
        for (uid in people) ok(uid, PauseAction.RESUME)
        assertEquals(now + 2 * MINUTE, seen("ana").clock.turnEndsAt)
    }

    @Test
    fun `O11 mientras se vota o esta en pausa no se juega ni se vence nada`() = runBlocking {
        val active = start()
        val before = game().state
        val end = GameCommand.EndTurn(seat(active))
        now = table("ana").clock.turnEndsAt!! - 1_000
        ok("ana", PauseAction.ASK)
        now += 10_000
        service.expire("g")
        assertEquals(PlayResult.Rejected(RejectReason.WRONG_PHASE), play(active, end))
        ok("beto", PauseAction.ACCEPT)
        ok("caro", PauseAction.ACCEPT)
        now += 10 * DAY
        service.sweep()
        assertEquals(PlayResult.Rejected(RejectReason.WRONG_PHASE), play(active, end))
        assertEquals(before, game().state)
    }

    @Test
    fun `O11 un no, o no votar en un minuto, deja la partida en marcha`() = runBlocking {
        start()
        val ends = table("ana").clock.turnEndsAt!!
        ok("ana", PauseAction.ASK)
        now += 10_000
        ok("beto", PauseAction.REFUSE)
        assertEquals(ends + 10_000, seen("ana").clock.turnEndsAt)
        assertNull(seen("ana").vote)

        ok("beto", PauseAction.ASK)
        assertEquals(now + MINUTE, alarms.last())
        ok("ana", PauseAction.ACCEPT)
        now += MINUTE
        assertEquals(PauseResult.NOT_NOW, pause("caro", PauseAction.ACCEPT))
        assertNull(game().pause.vote)
        assertNull(game().pause.rest)
        assertEquals(ends + 10_000 + MINUTE, seen("ana").clock.turnEndsAt)
        assertEquals(ends + 10_000 + MINUTE, alarms.last())
    }

    @Test
    fun `O11 cada uno la pide una vez entre dos turnos propios`() = runBlocking {
        val active = start()
        ok(active, PauseAction.ASK)
        ok((people - active).first(), PauseAction.REFUSE)
        assertEquals(PauseResult.ALREADY_ASKED, pause(active, PauseAction.ASK))
        val seat = seat(active)
        val turn = game().state.turnId
        playUntil { it.isFreeTurn() && it.state.activePlayer != seat }
        assertEquals(PauseResult.ALREADY_ASKED, pause(active, PauseAction.ASK))
        playUntil { it.isFreeTurn() && it.state.activePlayer == seat && it.state.turnId > turn }
        ok(active, PauseAction.ASK)
    }

    @Test
    fun `O11 no se puede pedir en la colocacion, con un 7 o con algo a medias`() = runBlocking {
        service.create("g", GameConfig(), named(people), bots("Yorch"))
        playUntil { it.state.activePlayer !in it.computers }
        assertEquals(PauseResult.NOT_NOW, pause("ana", PauseAction.ASK))
        val free = playUntil { it.isFreeTurn() }
        for (phase in listOf(Phase.MoveRobber, Phase.RoadBuilding(1), Phase.Discard(mapOf(free.state.activePlayer to 1)))) {
            edit { it.copy(state = it.state.copy(phase = phase)) }
            assertEquals(PauseResult.NOT_NOW, pause("ana", PauseAction.ASK), "$phase")
        }
        edit { free }
        ok("ana", PauseAction.ASK)
        assertEquals(PauseResult.NOT_NOW, pause("beto", PauseAction.ASK))
        assertEquals(PauseResult.NOT_PLAYING, pause("intruso", PauseAction.ACCEPT))
        assertEquals(PauseResult.NOT_PLAYING, service.pause("otra", "ana", PauseAction.ASK))
    }

    @Test
    fun `O11 los desconectados hace mas de 30 segundos no votan, pero hacen falta para volver`() = runBlocking {
        start()
        gone["caro"] = now - 30_001
        gone["beto"] = now - 30_001
        assertEquals(PauseResult.ALONE, pause("ana", PauseAction.ASK))
        // Un corte corto no lo deja afuera.
        gone["beto"] = now - 30_000
        ok("ana", PauseAction.ASK)
        assertEquals(PauseResult.NOT_NOW, pause("caro", PauseAction.REFUSE))
        ok("beto", PauseAction.ACCEPT)
        assertNotNull(game().pause.rest)

        ok("ana", PauseAction.RESUME)
        gone.clear()
        ok("beto", PauseAction.RESUME)
        assertNotNull(game().pause.rest)
        // Beto se cansó de esperar.
        gone["beto"] = now
        ok("caro", PauseAction.RESUME)
        assertNotNull(game().pause.rest)
        gone.clear()
        ok("caro", PauseAction.RESUME)
        assertNull(game().pause.rest)
    }

    @Test
    fun `O11 al pausar se cancela la oferta abierta`() = runBlocking {
        val active = start()
        val seat = seat(active)
        val all = ResourceCounts.build { 3 }
        edit { it.copy(state = it.state.copy(players = it.state.players.map { player -> player.copy(hand = all) })) }
        val gives = ResourceCounts.build { if (it.ordinal == 0) 1 else 0 }
        val gets = ResourceCounts.build { if (it.ordinal == 1) 1 else 0 }
        assertIs<PlayResult.Accepted>(play(active, GameCommand.OfferTrade(seat, gives, gets, game().state.players.indices.toSet() - seat)))
        assertNotNull(game().state.tradeOffer)
        stopGame()
        assertNull(game().state.tradeOffer)
        assertNull(game().clock.wait)
        for (uid in people) assertNull(table(uid).view.tradeOffer)
    }

    @Test
    fun `O11 quien abandona en pausa ya no hace falta, y la compu lo sigue recien al volver`() = runBlocking {
        val active = start()
        stopGame()
        val others = people - active
        assertIs<PlayResult.Accepted>(service.abandon("g", active))
        assertNull(game().pausedFor(seat(active)))
        assertEquals(seat(active), game().state.activePlayer)
        assertTrue(service.canLeave("g", active))
        for (uid in others) ok(uid, PauseAction.RESUME)
        assertNull(game().pause.rest)
        assertTrue(game().state.activePlayer != seat(active) || game().clock.wait != null)
    }

    @Test
    fun `O11 abandonar durante la votacion la cancela`() = runBlocking {
        start()
        ok("ana", PauseAction.ASK)
        assertIs<PlayResult.Accepted>(service.abandon("g", "beto"))
        assertNull(game().pause.vote)
        assertNull(game().clock.freeze)
        ok("ana", PauseAction.ASK)
    }

    @Test
    fun `O11 a los 30 dias se cierra sola, sin sumar para nadie`() = runBlocking {
        start()
        stopGame()
        now += 30 * DAY - 1
        service.sweep()
        assertFalse(game().isClosed)
        now += MINUTE + 2
        service.sweep()
        assertTrue(game().isClosed)
        assertNull(game().clock.nextAt)
        for (uid in people) {
            assertTrue(seen(uid).hasLapsed)
            assertNull(game().pausedFor(seat(uid)))
            assertTrue(service.canLeave("g", uid))
            assertEquals(PauseResult.NOT_PLAYING, pause(uid, PauseAction.RESUME))
            assertEquals(PlayResult.NotPlaying, service.abandon("g", uid))
            assertEquals(emptyList(), store.history(uid).games)
        }
    }

    @Test
    fun `O24 una caida durante la votacion la cancela, y se puede pedir de nuevo`() = runBlocking {
        start()
        val left = table("ana").clock.turnEndsAt!! - now
        ok("ana", PauseAction.ASK)
        now += 3 * MINUTE
        service.sweep()
        assertNull(game().pause.vote)
        assertEquals(now + left, seen("ana").clock.turnEndsAt)
        ok("ana", PauseAction.ASK)
    }

    @Test
    fun `O11 a los 7 dias y con 48 horas de aviso se sigue sin quien no vuelve, si aceptan todos los que estan`() = runBlocking {
        // Todas personas: suma al ranking.
        service.create("g", GameConfig(), named(people), emptyList())
        playUntil { it.isFreeTurn() }
        stopGame()
        val paused = now
        gone["caro"] = now
        // Un aviso de antes del día 5 no cuenta.
        now = paused + 5 * DAY - 1
        ok("ana", PauseAction.RESUME)
        assertEquals(emptyMap(), seen("ana").rest!!.warned)
        now = paused + 6 * DAY
        val warnedAt = now
        ok("ana", PauseAction.RESUME)
        // Repetirlo no reinicia la cuenta.
        now += DAY
        ok("ana", PauseAction.RESUME)
        assertEquals(warnedAt + 2 * DAY, seen("ana").rest!!.skippableAt(seat("caro")))
        assertEquals(PauseResult.NOT_NOW, pause("ana", PauseAction.SKIP))
        now = warnedAt + 2 * DAY - 1
        assertEquals(PauseResult.NOT_NOW, pause("ana", PauseAction.SKIP))

        now += 1
        // Beto está, pero todavía no entró a la sala.
        assertEquals(PauseResult.NOT_NOW, pause("beto", PauseAction.SKIP))
        ok("ana", PauseAction.SKIP)
        assertNotNull(game().pause.rest)
        ok("beto", PauseAction.RESUME)
        assertEquals(setOf(seat("ana")), seen("beto").rest!!.skip!!.yes)
        ok("beto", PauseAction.SKIP)

        val game = game()
        assertNull(game.pause.rest)
        assertTrue(game.state.players[seat("caro")].isReplaced)
        assertFalse(game.state.players[seat("ana")].isReplaced || game.state.players[seat("beto")].isReplaced)
        assertNull(game.pausedFor(seat("caro")))
        assertTrue(service.canLeave("g", "caro"))
        assertEquals(PauseResult.NOT_PLAYING, pause("caro", PauseAction.RESUME))
        assertNull(game.clock.freeze)
        assertTrue(game.clock.nextAt!! > now)
        playUntil { it.state.winner != null }
        assertEquals(0, game().scores.getValue("caro").points)
    }

    @Test
    fun `O11 alcanza con una persona, y nunca antes del dia 7`() = runBlocking {
        val active = start()
        stopGame()
        val paused = now
        val other = (people - active).first()
        for (uid in people - other) gone[uid] = now
        now = paused + 5 * DAY
        ok(other, PauseAction.RESUME)
        now = paused + 7 * DAY - 1
        assertEquals(PauseResult.NOT_NOW, pause(other, PauseAction.SKIP))
        now += 1
        ok(other, PauseAction.SKIP)
        assertNull(game().pause.rest)
        assertEquals(setOf(seat(other)), game().state.players.indices.toSet() - game().computers)
        // El turno era de uno de los que no volvieron: ya lo siguió la compu.
        assertTrue(seat(other) in game().state.waitingFor)
        assertEquals(PauseResult.OK, pause(other, PauseAction.SKIP))
    }

    @Test
    fun `O11 no se sigue sin alguien que esta, que se acaba de cortar, que no recibio el aviso o si no se sabe`() = runBlocking {
        start()
        stopGame()
        val paused = now
        now = paused + 6 * DAY
        // La única que propuso no recibió ningún aviso.
        ok("caro", PauseAction.RESUME)
        now = paused + 9 * DAY
        gone["caro"] = paused
        ok("ana", PauseAction.RESUME)
        ok("beto", PauseAction.RESUME)
        assertEquals(PauseResult.NOT_NOW, pause("ana", PauseAction.SKIP))
        now += 2 * DAY
        for (last in listOf(null, now - 30_000)) {
            if (last == null) gone -= "caro" else gone["caro"] = last
            assertEquals(PauseResult.NOT_NOW, pause("ana", PauseAction.SKIP), "$last")
        }
        gone["caro"] = paused
        isBroken = true
        assertEquals(PauseResult.NOT_NOW, pause("ana", PauseAction.SKIP))
        isBroken = false
        ok("ana", PauseAction.SKIP)
        // Ahora falta otro: lo que aceptó Ana era por Caro.
        gone -= "caro"
        ok("caro", PauseAction.RESUME)
        assertNull(game().pause.rest)
        assertEquals(emptySet(), game().state.replaced)
    }

    @Test
    fun `O11 si cambia quien falta se vuelve a preguntar`() = runBlocking {
        start()
        stopGame()
        now += 7 * DAY
        ok("ana", PauseAction.RESUME)
        now += 1
        gone["caro"] = now
        gone["beto"] = now
        now += 2 * DAY
        gone -= "beto"
        ok("ana", PauseAction.SKIP)
        assertEquals(setOf(seat("caro")), seen("ana").rest!!.skip!!.missing)
        gone["beto"] = 0
        gone -= "caro"
        ok("ana", PauseAction.SKIP)
        assertEquals(setOf(seat("beto")), seen("ana").rest!!.skip!!.missing)
        assertNotNull(game().pause.rest)
        ok("caro", PauseAction.RESUME)
        ok("caro", PauseAction.SKIP)
        assertEquals(setOf(seat("beto")), game().state.replaced)
    }

    @Test
    fun `una propuesta reciente no se repite`() = runBlocking {
        start()
        stopGame()
        ok("ana", PauseAction.RESUME)
        val first = game().pausedFor(seat("beto"))!!
        now += PausedGame.PROPOSAL_LIFE - 1
        assertTrue(first.isProposed(now))
        ok("ana", PauseAction.RESUME)
        assertEquals(first, game().pausedFor(seat("beto")))
        now += 1
        assertFalse(first.isProposed(now))
        ok("ana", PauseAction.RESUME)
        assertEquals(now, game().pausedFor(seat("beto"))!!.proposedAt)
    }
}
