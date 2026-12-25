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
import ovejasyladrillos.core.GameEvent
import ovejasyladrillos.core.Phase
import ovejasyladrillos.core.PlayResult
import ovejasyladrillos.core.RejectReason
import ovejasyladrillos.core.ResourceCounts
import ovejasyladrillos.core.SeededRng

class GameClockTest {
    private val store = MemoryGameStore()
    private val times = TurnTimes()
    private var now = 1_000_000L
    private val alarms = mutableListOf<Long>()
    private val people = listOf("ana", "beto")
    private var plays = 0

    private fun service(seed: Long = 1) = GameService(store, SeededRng(seed), times, { now }, { _, at -> alarms += at })

    private suspend fun game(): OnlineGame = store.transact("g") { Decision(it!!) }
    private suspend fun table(uid: String) = store.sentTo("g", uid).last().table
    private suspend fun events(uid: String) = store.sentTo("g", uid).last().change!!.steps.flatMap { it.events }.map { it.event }
    private suspend fun GameService.play(uid: String, command: GameCommand) = play("g", uid, "c${plays++}", command)
    private suspend fun uidOf(seat: Int) = game().state.players[seat].id

    /** Juega como la compu hasta que se cumpla [stop]. */
    private suspend fun GameService.playUntil(stop: suspend (OnlineGame) -> Boolean): OnlineGame {
        while (true) {
            val game = game()
            if (stop(game)) return game
            check(game.state.winner == null) { "Terminó sin llegar" }
            val (uid, command) = people.firstNotNullOf { uid -> Bot.nextCommand(table(uid).view)?.let { uid to it } }
            assertIs<PlayResult.Accepted>(play(uid, command))
        }
    }

    /** Cambia el estado a mano, para llegar rápido a una situación. */
    private suspend fun edit(change: (OnlineGame) -> OnlineGame) =
        store.transact("g") { Decision(Unit, GameChange(change(it!!), emptyMap())) }

    private fun OnlineGame.isTurnOf(isPerson: Boolean) =
        state.phase == Phase.Turn && state.hasRolled && state.tradeOffer == null && (state.activePlayer !in bots) == isPerson

    @Test
    fun `O07 cada turno tiene 5 minutos y jugar no los renueva`() = runBlocking {
        val service = service()
        service.create("g", GameConfig(), named(people), emptyList())
        val start = now
        assertEquals(start + times.turn, table("ana").clock.turnEndsAt)
        val first = game().state.activePlayer

        now += 60_000
        service.playUntil { it.state.phase is Phase.SetupRoad }
        assertEquals(first, game().state.activePlayer)
        assertEquals(start + times.turn, table("beto").clock.turnEndsAt)
        // El próximo empieza con el reloj entero.
        service.playUntil { it.state.activePlayer != first }
        assertEquals(now + times.turn, table("ana").clock.turnEndsAt)
        assertEquals(listOf(start + times.turn, now + times.turn), alarms)
    }

    @Test
    fun `O07 al vencer pierde el turno, y antes no pasa nada`() = runBlocking {
        val service = service()
        service.create("g", GameConfig(), named(people), emptyList())
        val active = service.playUntil { it.isTurnOf(isPerson = true) }.state.activePlayer
        val ends = table("ana").clock.turnEndsAt!!

        now = ends - 1
        val before = game()
        service.expire("g")
        assertEquals(before, game())

        now = ends
        service.expire("g")
        assertEquals(1 - active, game().state.activePlayer)
        for (uid in people) assertTrue(GameEvent.TurnExpired(active) in events(uid))
        assertEquals(now + times.turn, table("ana").clock.turnEndsAt)
        // El despertador puede sonar dos veces.
        val after = game()
        service.expire("g")
        assertEquals(after, game())
    }

    @Test
    fun `O08 una jugada despues del plazo se rechaza y vale el vencimiento`() = runBlocking {
        val service = service()
        service.create("g", GameConfig(), named(people), emptyList())
        val active = service.playUntil { it.isTurnOf(isPerson = true) }.state.activePlayer
        val uid = uidOf(active)
        val ends = table(uid).clock.turnEndsAt!!
        val turn = game().state.turnId

        now = ends
        assertEquals(PlayResult.Rejected(RejectReason.TIME_OVER), service.play(uid, GameCommand.EndTurn(active)))
        assertEquals(turn + 1, game().state.turnId)
        assertTrue(GameEvent.TurnExpired(active) in events(uid))
    }

    @Test
    fun `O08 un instante antes vale la jugada`() = runBlocking {
        val service = service()
        service.create("g", GameConfig(), named(people), emptyList())
        val active = service.playUntil { it.isTurnOf(isPerson = true) }.state.activePlayer
        now = table("ana").clock.turnEndsAt!! - 1
        assertIs<PlayResult.Accepted>(service.play(uidOf(active), GameCommand.EndTurn(active)))
        assertTrue(GameEvent.TurnExpired(active) !in events("ana"))
    }

    @Test
    fun `si el servidor estuvo caido no hay castigo y quedan 2 minutos`() = runBlocking {
        val service = service()
        service.create("g", GameConfig(), named(people), emptyList())
        val active = service.playUntil { it.isTurnOf(isPerson = true) }.state.activePlayer
        val state = game().state
        now = table("ana").clock.turnEndsAt!! + 60_001
        service.sweep()
        assertEquals(state, game().state)
        // Se corre el plazo para todos, sin nada que mostrar.
        assertEquals(now + 120_000, table("beto").clock.turnEndsAt)
        assertNull(store.sentTo("g", "beto").last().change)
        assertEquals(now + 120_000, alarms.last())
        assertIs<PlayResult.Accepted>(service.play(uidOf(active), GameCommand.EndTurn(active)))
        Unit
    }

    @Test
    fun `O10 el 7 frena el turno y da 1 minuto para descartar`() = runBlocking {
        // Con distintos azares, hasta que en un turno de una persona tenga que descartar solo la otra.
        val service = service(3)
        service.create("g", GameConfig(), named(people), emptyList())
        service.playUntil { it.state.phase == Phase.Turn && !it.state.hasRolled }
        val active = game().state.activePlayer
        val other = 1 - active
        // Tirar hasta un 7, con la mano llena.
        val start = now
        while (game().state.phase !is Phase.Discard) {
            edit { g ->
                g.copy(state = g.state.copy(
                    phase = Phase.Turn, activePlayer = active, hasRolled = false,
                    players = g.state.players.mapIndexed { i, p -> p.copy(hand = if (i == other) ResourceCounts(4, 4, 0, 0, 0) else ResourceCounts.NONE) },
                ))
            }
            now = start + 100_000
            assertIs<PlayResult.Accepted>(service.play(uidOf(active), GameCommand.RollDice(active)))
        }
        val left = times.turn - 100_000
        assertEquals(now + 60_000, table(uidOf(other)).clock.answerBy)
        assertNull(table(uidOf(active)).clock.answerBy)
        for (uid in people) {
            assertNull(table(uid).clock.turnEndsAt)
            assertEquals(left, table(uid).clock.turnLeft)
        }

        now += 60_000
        service.expire("g")
        assertEquals(4, game().state.players[other].hand.total.toInt())
        // Sigue el mismo turno, con lo que le quedaba.
        assertEquals(active, game().state.activePlayer)
        assertEquals(now + left, table("ana").clock.turnEndsAt)
        assertNull(table("ana").clock.turnLeft)
    }

    @Test
    fun `la compu espera 30 segundos que le contesten una oferta`() = runBlocking {
        val service = service(2)
        service.create("g", GameConfig(), named(people), bots("Yorch", "Turco"))
        val game = service.playUntil { g -> g.state.tradeOffer != null && g.state.activePlayer in g.bots }
        val offer = game.state.tradeOffer!!
        val asked = game.state.waitingFor.first { it !in game.bots }
        assertEquals(now + 30_000, table(uidOf(asked)).clock.answerBy)
        assertNull(table("ana").clock.turnEndsAt)

        now += 30_000
        service.expire("g")
        assertTrue(game().state.tradeOffer?.id != offer.id)
        Unit
    }

    @Test
    fun `la compu contesta a los 10 segundos una oferta que tambien es para otra persona`() = runBlocking {
        val service = service(4)
        service.create("g", GameConfig(), named(people), bots("Yorch"))
        val start = service.playUntil { it.isTurnOf(isPerson = true) }
        val active = start.state.activePlayer
        val bot = start.bots.single()
        val other = (setOf(0, 1, 2) - active - bot).single()
        edit { g -> g.copy(state = g.state.copy(players = g.state.players.map { it.copy(hand = ResourceCounts(3, 3, 3, 3, 3)) })) }
        val offer = GameCommand.OfferTrade(active, ResourceCounts(1, 0, 0, 0, 0), ResourceCounts(0, 0, 0, 0, 1), setOf(bot, other))
        assertIs<PlayResult.Accepted>(service.play(uidOf(active), offer))
        val waiting = assertNotNull(game().clock.wait)
        assertEquals(WaitKind.BOT_ANSWER, waiting.kind)
        assertEquals(now + 10_000, waiting.endsAt)
        // Nadie ve ese plazo: el turno sigue corriendo.
        for (uid in people) assertNull(table(uid).clock.answerBy)
        assertNotNull(table("ana").clock.turnEndsAt)
        assertTrue(bot in game().state.waitingFor)

        now += 10_000
        service.expire("g")
        assertTrue(bot !in game().state.waitingFor)
    }

    /** Deja vencer lo que haya que esperar. */
    private suspend fun GameService.letExpire() {
        now = game().clock.nextAt!!
        expire("g")
    }

    @Test
    fun `M42 a la tercera vez seguida la compu lo reemplaza y el otro sigue`() = runBlocking {
        val service = service()
        service.create("g", GameConfig(), named(people), emptyList())
        val gone = service.playUntil { it.isTurnOf(isPerson = true) }.state.activePlayer
        val goneUid = uidOf(gone)
        val other = people.single { it != goneUid }
        repeat(3) { missed ->
            assertEquals(false, game().state.players[gone].isReplaced)
            assertEquals(missed, game().state.players[gone].missedTurns)
            service.playUntilTurnOf(gone, other)
            while (game().state.let { it.activePlayer == gone && !it.players[gone].isReplaced }) service.letExpire()
        }
        assertTrue(game().state.players[gone].isReplaced)
        assertTrue(store.sentTo("g", other).flatMap { it.change?.steps.orEmpty() }.flatMap { it.events }.any { it.event == GameEvent.PlayerReplaced(gone, abandoned = false) })
        assertEquals(PlayResult.NotPlaying, service.play(goneUid, GameCommand.RollDice(gone)))

        // O04: mira hasta el final sin ver cartas de nadie, y el que queda juega contra la compu.
        var plays = 0
        while (game().state.winner == null) {
            val seen = table(goneUid).view
            assertTrue(seen.isWatching)
            assertTrue(seen.hand.isEmpty && seen.devCards.isEmpty() && seen.newDevCards.isEmpty() && seen.tradeOffer == null && seen.offersThisTurn.isEmpty())
            val command = assertNotNull(Bot.nextCommand(table(other).view), "Se trabó en ${game().state.phase}")
            assertIs<PlayResult.Accepted>(service.play(other, command))
            assertTrue(plays++ < 3_000)
        }
        val replacedAt = game().let { store.sentTo("g", goneUid).indexOfFirst { it.table.view.isWatching } }
        for (event in store.sentTo("g", goneUid).drop(replacedAt + 1).flatMap { it.change?.steps.orEmpty() }.flatMap { it.events }.map { it.event }) when (event) {
            is GameEvent.CardStolen -> assertNull(event.resource)
            is GameEvent.DevCardBought -> assertNull(event.card)
            is GameEvent.ForcedTradeTaken -> assertNull(event.cards)
            is GameEvent.ForcedTradeGiven -> assertNull(event.cards)
            is GameEvent.TradeOffered, is GameEvent.TradeCountered, is GameEvent.TradeRejected -> error("No tenía que verlo: $event")
            else -> Unit
        }
    }

    private suspend fun GameService.playUntilTurnOf(seat: Int, other: String) {
        while (game().state.let { it.activePlayer != seat }) {
            val command = Bot.nextCommand(table(other).view)
            // Falta que descarte el que no está.
            if (command == null) letExpire() else assertIs<PlayResult.Accepted>(play(other, command))
        }
    }

    @Test
    fun `O12 abandonar en cualquier momento no traba la partida`() = runBlocking {
        for (seed in 1L..12L) {
            val store = MemoryGameStore()
            val service = GameService(store, SeededRng(seed), times, { now }, { _, _ -> })
            suspend fun state() = store.transact("g") { Decision(it!!) }
            suspend fun view(uid: String) = store.sentTo("g", uid).last().table.view
            service.create("g", GameConfig(), named(people), if (seed % 2 == 0L) bots("Yorch") else emptyList())
            var count = 0
            // Cada azar abandona en otro momento: colocando, con una oferta abierta, a mitad de una carta.
            while (state().state.winner == null) {
                if (count == seed.toInt() * 7) assertIs<PlayResult.Accepted>(service.abandon("g", "beto"))
                val next = people.firstNotNullOfOrNull { uid -> view(uid).takeIf { !it.isWatching }?.let(Bot::nextCommand)?.let { uid to it } }
                if (next == null) {
                    // La compu espera la respuesta de una oferta que quedó abierta.
                    now = assertNotNull(state().clock.nextAt, "Semilla $seed trabada en ${state().state.phase}")
                    service.expire("g")
                } else assertIs<PlayResult.Accepted>(service.play("g", next.first, "a$count", next.second), "Semilla $seed: $next")
                count++
                assertTrue(count < 5_000)
            }
            assertTrue(view("beto").isWatching)
            // O18: quien fue reemplazado no cobra nada, aunque la compu gane en su lugar.
            assertEquals(emptyList(), store.history("beto").games)
            assertNull(store.sentTo("g", "beto").last().table.end!!.result)
            assertEquals(1, store.history("ana").games.size)
            assertEquals(PlayResult.NotPlaying, service.abandon("g", "beto"))
        }
    }

    @Test
    fun `M42 sin ninguna persona la partida se cierra`() = runBlocking {
        val service = service()
        service.create("g", GameConfig(), named(people), bots("Yorch"))
        assertEquals(false, service.canLeave("g", "ana"))
        assertIs<PlayResult.Accepted>(service.abandon("g", "ana"))
        assertEquals(true, service.canLeave("g", "ana"))
        assertEquals(false, service.canLeave("g", "beto"))
        assertEquals(false, game().isClosed)
        assertIs<PlayResult.Accepted>(service.abandon("g", "beto"))
        val closed = game()
        assertTrue(closed.isClosed)
        assertNull(closed.clock.nextAt)
        assertNull(closed.state.winner)
        service.expire("g")
        assertEquals(closed, game())
        assertEquals(PlayResult.NotPlaying, service.abandon("g", "intruso"))
    }

    @Test
    fun `aunque no juegue nadie, la partida avanza sola`() = runBlocking {
        for (config in listOf(GameConfig(), GameConfig(friendlyRobber = true))) for (rivals in listOf(emptyList(), bots("Yorch"))) {
            val store = MemoryGameStore()
            val service = GameService(store, SeededRng(5), times, { now }, { _, _ -> })
            service.create("g", config, named(people), rivals)
            repeat(300) {
                val game = store.transact("g") { Decision(it!!) }
                if (game.state.winner != null || game.isClosed) return@repeat
                now = assertNotNull(game.clock.nextAt)
                service.expire("g")
                val after = store.transact("g") { Decision(it!!) }
                assertTrue(after.state.stateVersion > game.state.stateVersion, "Se trabó en ${game.state.phase}")
                assertTrue(after.state.winner != null || after.isClosed || after.clock.nextAt!! > now)
            }
        }
    }
}
