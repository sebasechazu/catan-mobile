package ovejasyladrillos.core

import org.junit.jupiter.params.ParameterizedTest
import org.junit.jupiter.params.provider.ValueSource
import java.util.concurrent.atomic.AtomicInteger
import java.util.stream.LongStream
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertNotEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** Decide por un asiento. */
private typealias Seat = (GameState, Int) -> GameCommand?

private val bot: Seat = { state, player -> Bot.nextCommand(state.viewFor(player)) }
private val simple: Seat = { state, player -> SimplePlayer.nextCommand(state.viewFor(player)) }

private class Step(val before: GameState, val command: GameCommand, val after: GameState, val events: List<GameEvent>)

/** Juega hasta el final. Un rechazo o una partida trabada hacen fallar la prueba, con la semilla para repetirla. */
private fun playOut(
    seed: Long,
    start: GameState,
    rng: SeededRng,
    seat: (GameState, Int) -> Seat = { _, _ -> bot },
    onStep: (Step) -> Unit = {},
): GameState {
    var state = start
    while (state.winner == null) {
        val command = state.waitingFor.firstNotNullOfOrNull { seat(state, it)(state, it) }
            ?: error("Semilla $seed, turno ${state.turnId}: nadie juega en ${state.phase}")
        val result = GameEngine.apply(state, command, rng)
        assertIs<CommandResult.Accepted>(result, "Semilla $seed, turno ${state.turnId}: $command -> $result")
        onStep(Step(state, command, result.state, result.events))
        state = result.state
        assertTrue(state.turnId < 1_000, "Semilla $seed: la partida no termina")
    }
    return state
}

class BotTest {
    // C01, C02 y C03
    @ParameterizedTest
    @ValueSource(ints = [0, 1, 2, 3, 4, 5, 6, 7])
    fun `mil partidas entre compus terminan sin jugadas invalidas y con las cuentas en orden`(group: Int) {
        for (seed in group * 125L until (group + 1) * 125L) {
            val (start, rng) = mixedGame(seed)
            playOut(seed, start, rng) { step ->
                val message = "Semilla $seed, turno ${step.after.turnId}, ${step.command}"
                assertCardsAddUp(step.after, message)
                if (step.before.buildings != step.after.buildings) assertBoardIsValid(step.after, message)
            }
        }
    }

    // C06
    @Test
    fun `solo le ofrece intercambios a quien puede`() {
        var others = 0
        for (seed in 0L until 20L) {
            val (start, rng) = mixedGame(seed)
            playOut(seed, start, rng) { step ->
                val offer = step.command as? GameCommand.OfferTrade ?: return@playOut
                val view = step.before.viewFor(offer.player)
                assertTrue(Bot.nextCommand(view, partners = emptySet()) !is GameCommand.OfferTrade)
                val only = offer.to.first()
                assertEquals(setOf(only), assertIs<GameCommand.OfferTrade>(Bot.nextCommand(view, partners = setOf(only))).to)
                if (offer.to.size > 1) others++
            }
        }
        assertTrue(others > 100)
    }

    // C04
    @Test
    fun `decide lo mismo si solo cambian las cartas ocultas`() {
        var changed = 0
        for (seed in 0L until 30L) {
            val (start, rng) = mixedGame(seed)
            val shuffler = SeededRng(seed + 5_000)
            playOut(seed, start, rng) { step ->
                val state = step.before
                for (player in state.waitingFor) {
                    val other = state.withOtherHiddenCards(player, shuffler)
                    if (other != state) changed++
                    assertEquals(state.viewFor(player), other.viewFor(player), "Semilla $seed")
                    assertEquals(bot(state, player), bot(other, player), "Semilla $seed")
                }
            }
        }
        assertTrue(changed > 1_000)
    }

    // C05
    @Test
    fun `una partida guardada y retomada en cada jugada sigue igual`() {
        for (seed in 0L until 8L) {
            val (start, rng) = mixedGame(seed)
            var saved = SavedGame(start, rng.state).toJson()
            playOut(seed, start, rng) { step ->
                val loaded = SavedGame.fromJson(saved)
                val command = loaded.state.waitingFor.firstNotNullOf { bot(loaded.state, it) }
                assertEquals(step.command, command, "Semilla $seed")
                val loadedRng = SeededRng(loaded.rngState)
                val next = assertIs<CommandResult.Accepted>(GameEngine.apply(loaded.state, command, loadedRng)).state
                assertEquals(step.after, next, "Semilla $seed")
                saved = SavedGame(next, loadedRng.state).toJson()
            }
        }
    }

    // C06 y C07
    @Test
    fun `usa todas sus opciones y no ofrece mas de dos veces por turno`() {
        val seen = HashMap<String, Int>()
        for (seed in 0L until 100L) {
            val (start, rng) = mixedGame(seed)
            playOut(seed, start, rng) { step ->
                step.events.forEach { seen.merge(it::class.simpleName!!, 1, Int::plus) }
                (step.events.firstOrNull { it is GameEvent.DevCardPlayed } as? GameEvent.DevCardPlayed)
                    ?.let { seen.merge(it.card.name, 1, Int::plus) }
                assertTrue(step.after.offersThisTurn.size <= 2, "Semilla $seed")
            }
        }
        val expected = listOf(
            "CardsDiscarded", "CityBuilt", "BankTraded", "TradeOffered", "TradeCountered", "TradeRejected",
            "TradeCompleted", "LongestRoadChanged", "LargestArmyChanged",
            "KNIGHT", "ROAD_BUILDING", "YEAR_OF_PLENTY", "MONOPOLY",
            "NeutralSettlementPlaced", "NeutralRoadPlaced", "ForcedTradeGiven", "TokensPaid", "TokensGained",
            "RobberActivated",
        )
        assertEquals(emptyList(), expected.filter { (seen[it] ?: 0) < 5 }, "$seen")
    }

    @Test
    fun `rechaza una oferta si no tiene lo que le piden y espera si no le toca`() {
        val state = midGame().give(0, cards(wood = 1)).give(1, cards(grain = 1))
            .play(GameCommand.OfferTrade(0, cards(wood = 1), cards(ore = 1), setOf(1)))
        assertEquals(setOf(1), state.waitingFor)
        assertEquals(GameCommand.RejectTrade(1, 1, 1), bot(state, 1))
        assertNull(bot(state, 0))
        assertNull(bot(state, 2))
    }

    @Test
    fun `no le cambia nada a quien esta por ganar`() {
        val spots = midGame().board.let { board ->
            board.vertices.fold(emptyList<VertexId>()) { chosen, v ->
                if (chosen.size == 4 || board.neighborsOf(v).any { it in chosen }) chosen else chosen + v
            }
        }
        // Al jugador 1 le falta justo la madera para un poblado.
        fun offer(points: GameState.() -> GameState): GameCommand? {
            val free = midGame().board.vertices.last()
            val state = midGame().points()
                .settlement(1, free).road(1, midGame().board.path(free, 2))
                .give(0, cards(wood = 1)).give(1, cards(brick = 1, wool = 1, grain = 1, ore = 1))
                .play(GameCommand.OfferTrade(0, cards(wood = 1), cards(ore = 1), setOf(1)))
            return bot(state, 1)
        }
        assertIs<GameCommand.AcceptTrade>(offer { settlement(0, spots[0]) })
        assertIs<GameCommand.RejectTrade>(offer { city(0, *spots.toTypedArray()) })
    }

    @Test
    fun `no regala cartas aunque le falte una para construir`() {
        val free = midGame().board.let { board -> board.vertices.first { board.portAt(it) == null && board.tilesAt(it).size == 3 } }
        val ready = midGame().settlement(1, free).road(1, midGame().board.path(free, 2))
            .give(0, cards(wood = 1)).give(1, cards(brick = 1, wool = 4, grain = 1))
        fun answer(wool: Int) = bot(ready.play(GameCommand.OfferTrade(0, cards(wood = 1), cards(wool = wool), setOf(1))), 1)
        assertIs<GameCommand.AcceptTrade>(answer(2))
        assertIs<GameCommand.RejectTrade>(answer(3))
    }

    @Test
    fun `acepta un cambio que le da igual si le empareja la mano, salvo a quien le va ganando`() {
        fun answer(hand: ResourceCounts, start: GameState = midGame()) = bot(
            start.give(0, cards(wood = 1)).give(1, hand)
                .play(GameCommand.OfferTrade(0, cards(wood = 1), cards(brick = 1), setOf(1))),
            1,
        )
        assertIs<GameCommand.AcceptTrade>(answer(cards(brick = 3)))
        assertIs<GameCommand.RejectTrade>(answer(cards(brick = 1, wood = 2)))
        assertIs<GameCommand.RejectTrade>(answer(cards(brick = 3), midGame().settlement(0, midGame().board.vertices.first())))
    }

    @Test
    fun `gana en el momento en que puede`() {
        val board = midGame().board
        val spots = board.vertices.fold(emptyList<VertexId>()) { chosen, v ->
            if (chosen.size == 5 || board.neighborsOf(v).any { it in chosen }) chosen else chosen + v
        }
        val state = midGame().city(0, *spots.take(4).toTypedArray()).settlement(0, spots[4])
            .changePlayer(0) { it.copy(newDevCards = emptyList()) }
            .road(0, board.path(spots[4], 2) { edge -> edge.endpoints.none { it in spots.take(4) } })
        val open = state.settlementSpots(0)
        assertTrue(open.isNotEmpty())
        val ready = state.give(0, Rules.SETTLEMENT_COST)
        val command = assertIs<GameCommand.BuildSettlement>(bot(ready, 0))
        assertEquals(0, ready.play(command).winner)
    }

    // C08
    @Test
    fun `le gana al menos el 80 por ciento a tres jugadores al azar`() {
        val wins = winsOutOfThousand { seed ->
            val random = RandomPlayer(SeededRng(seed + 1_000_000));
            { state, _ -> random.nextCommand(state) }
        }
        assertTrue(wins >= 800, "Ganó $wins de 1.000")
    }

    @Test
    fun `le gana al menos el 35 por ciento a tres jugadores con la estrategia simple`() {
        val wins = winsOutOfThousand { simple }
        assertTrue(wins >= 350, "Ganó $wins de 1.000")
    }

    @Test
    fun `en Duelo en la isla le gana al menos el 80 por ciento a un jugador al azar`() {
        val wins = winsOutOfThousand(listOf("compu", "a")) { seed ->
            val random = RandomPlayer(SeededRng(seed + 1_000_000));
            { state, _ -> random.nextCommand(state) }
        }
        assertTrue(wins >= 800, "Ganó $wins de 1.000")
    }

    @Test
    fun `cada decision tarda mucho menos de dos segundos`() {
        var slowest = 0L
        for (seed in 0L until 40L) {
            val (start, rng) = mixedGame(seed)
            playOut(seed, start, rng, seat = { _, _ ->
                { state, player ->
                    val begin = System.nanoTime()
                    bot(state, player).also { slowest = maxOf(slowest, System.nanoTime() - begin) }
                }
            })
        }
        println("Decisión más lenta: ${slowest / 1_000_000} ms")
        assertTrue(slowest < 1_000_000_000, "Tardó ${slowest / 1_000_000} ms")
    }

    /** Partidas de 4, si no se dice otra cosa, con la compu en un asiento sorteado. */
    private fun winsOutOfThousand(ids: List<String> = listOf("compu", "a", "b", "c"), rival: (Long) -> Seat): Int {
        val wins = AtomicInteger()
        LongStream.range(0, 1_000).parallel().forEach { seed ->
            val rng = SeededRng(seed)
            val start = GameEngine.newGame(GameConfig(), ids, rng)
            val opponent = rival(seed)
            val end = playOut(seed, start, rng, seat = { state, i -> if (state.players[i].id == "compu") bot else opponent })
            if (end.players[end.winner!!].id == "compu") wins.incrementAndGet()
        }
        println("Ganó ${wins.get()} de 1.000")
        return wins.get()
    }
}

class PlayerGameViewTest {
    @Test
    fun `muestra lo propio y de los demas solo las cantidades`() {
        val state = midGame().give(0, cards(wood = 2)).give(1, cards(ore = 3))
            .giveDev(0, DevCard.VICTORY_POINT).giveDev(1, DevCard.VICTORY_POINT, DevCard.KNIGHT)
        val view = state.viewFor(0)
        assertEquals(cards(wood = 2), view.hand)
        assertEquals(1, view.totalPoints)
        assertEquals(3, view.players[1].handSize)
        assertEquals(2, view.players[1].devCardCount)
        assertEquals(0, view.visiblePoints(1))
    }

    @Test
    fun `cada rival ve solo su negociacion`() {
        val state = midGame(4).give(0, cards(wood = 1))
            .play(GameCommand.OfferTrade(0, cards(wood = 1), cards(ore = 1), setOf(1, 2)))
        assertEquals(setOf(1, 2), state.viewFor(0).tradeOffer?.threads?.keys)
        assertEquals(setOf(1), state.viewFor(1).tradeOffer?.threads?.keys)
        assertNull(state.viewFor(3).tradeOffer)
    }

    @Test
    fun `las ofertas del turno se olvidan al pasar`() {
        val offered = midGame().give(0, cards(wood = 1))
            .play(GameCommand.OfferTrade(0, cards(wood = 1), cards(ore = 1), setOf(1)))
        assertNotEquals(emptyList(), offered.offersThisTurn)
        assertEquals(emptyList(), offered.play(GameCommand.EndTurn(0)).offersThisTurn)
    }
}

/** La misma mesa, con las cartas que [player] no ve repartidas de otra manera. */
private fun GameState.withOtherHiddenCards(player: Int, rng: Rng): GameState {
    val rivals = players.indices - player
    val hands = ArrayDeque(rng.shuffled(rivals.flatMap { players[it].hand.toCards() }))
    val devs = ArrayDeque(rng.shuffled(rivals.flatMap { players[it].allDevCards } + devDeck))
    fun <T> ArrayDeque<T>.take(count: Int) = List(count) { removeFirst() }
    val mixed = players.mapIndexed { i, p ->
        if (i == player) return@mapIndexed p
        val hand = hands.take(p.hand.total.toInt())
        p.copy(
            hand = ResourceCounts.build { resource -> hand.count { it == resource } },
            devCards = devs.take(p.devCards.size),
            newDevCards = devs.take(p.newDevCards.size),
        )
    }
    return copy(players = mixed, devDeck = devs.toList(), diceDeck = rng.shuffled(diceDeck))
}
