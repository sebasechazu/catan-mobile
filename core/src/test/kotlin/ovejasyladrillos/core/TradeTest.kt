package ovejasyladrillos.core

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull

class TradeTest {
    private val orePort = Hex(2, -1).vertices[1]
    private val genericPort = Hex(0, -2).vertices[0]

    private fun bank(give: Resource, rate: Int, get: Resource) = GameCommand.TradeWithBank(0, give, rate, get)

    @Test
    fun `M15 cada puerto da su tasa solo a su dueño`() {
        val base = midGame().give(0, cards(wood = 4, ore = 4))
        assertEquals(cards(ore = 4, wool = 1), base.play(bank(Resource.WOOD, 4, Resource.WOOL)).hand(0))
        base.assertRejected(RejectReason.INVALID_TRADE, bank(Resource.WOOD, 3, Resource.WOOL))

        val generic = base.settlement(0, genericPort)
        assertEquals(cards(wood = 1, ore = 4, wool = 1), generic.play(bank(Resource.WOOD, 3, Resource.WOOL)).hand(0))

        val special = base.settlement(0, orePort)
        assertEquals(cards(wood = 4, ore = 2, wool = 1), special.play(bank(Resource.ORE, 2, Resource.WOOL)).hand(0))
        special.assertRejected(RejectReason.INVALID_TRADE, bank(Resource.WOOD, 2, Resource.WOOL))

        val foreign = base.settlement(1, orePort, genericPort)
        foreign.assertRejected(RejectReason.INVALID_TRADE, bank(Resource.ORE, 2, Resource.WOOL))
        foreign.assertRejected(RejectReason.INVALID_TRADE, bank(Resource.ORE, 3, Resource.WOOL))
    }

    @Test
    fun `M16 la banca no entrega lo que no tiene`() {
        val state = midGame().give(1, cards(wool = 19)).give(0, cards(wood = 4)).giveDev(0, DevCard.YEAR_OF_PLENTY)
        state.assertRejected(RejectReason.BANK_EMPTY, bank(Resource.WOOD, 4, Resource.WOOL))
        state.assertRejected(RejectReason.BANK_EMPTY, GameCommand.PlayYearOfPlenty(0, cards(wool = 1, ore = 1)))
        state.assertRejected(RejectReason.WRONG_AMOUNT, GameCommand.PlayYearOfPlenty(0, cards(ore = 3)))

        val next = state.play(GameCommand.PlayYearOfPlenty(0, cards(ore = 2)))
        assertEquals(cards(wood = 4, ore = 2), next.hand(0))
        assertEquals(emptyList(), next.players[0].devCards)
    }

    @Test
    fun `M17 un cambio aceptado se hace en el momento`() {
        val state = trading().play(GameCommand.OfferTrade(0, cards(wood = 2), cards(ore = 1), setOf(1)))
            .play(GameCommand.AcceptTrade(1, 1, 1))
        assertEquals(cards(wood = 1, ore = 1), state.hand(0))
        assertEquals(cards(wood = 2, ore = 2), state.hand(1))
        assertNull(state.tradeOffer)
    }

    @Test
    fun `M17 se rechazan los intercambios invalidos`() {
        val state = trading()
        fun reject(reason: RejectReason, give: ResourceCounts, get: ResourceCounts, to: Set<Int> = setOf(1)) =
            state.assertRejected(reason, GameCommand.OfferTrade(0, give, get, to))
        reject(RejectReason.INVALID_TRADE, cards(wood = 1), ResourceCounts.NONE)
        reject(RejectReason.INVALID_TRADE, ResourceCounts.NONE, cards(ore = 1))
        reject(RejectReason.INVALID_TRADE, cards(wood = 3), cards(wood = 1))
        reject(RejectReason.INVALID_TRADE, cards(wood = 2), cards(wood = 1, ore = 1))
        reject(RejectReason.NOT_ENOUGH_CARDS, cards(brick = 1), cards(ore = 1))
        reject(RejectReason.INVALID_RECIPIENT, cards(wood = 1), cards(ore = 1), emptySet())
        reject(RejectReason.INVALID_RECIPIENT, cards(wood = 1), cards(ore = 1), setOf(0, 1))
        reject(RejectReason.INVALID_RECIPIENT, cards(wood = 1), cards(ore = 1), setOf(5))
        state.assertRejected(RejectReason.INVALID_TRADE, bank(Resource.WOOD, 4, Resource.WOOD))
    }

    @Test
    fun `M18 solo ofrece el activo y dos rivales no cambian entre ellos`() {
        trading().assertRejected(
            RejectReason.NOT_YOUR_TURN,
            GameCommand.OfferTrade(1, cards(ore = 1), cards(wood = 1), setOf(2)),
        )
        val offered = offerToBoth()
        offered.assertRejected(RejectReason.NOT_YOUR_ANSWER, GameCommand.AcceptTrade(2, 1, 1))
        offered.assertRejected(RejectReason.NOT_YOUR_ANSWER, GameCommand.AcceptTrade(0, 1, 1))
    }

    @Test
    fun `M18 se la lleva el primero que acepta`() {
        val state = offerToBoth().play(GameCommand.AcceptTrade(2, 1, 2))
        assertEquals(cards(wood = 2, ore = 1), state.hand(0))
        state.assertRejected(RejectReason.OFFER_CLOSED, GameCommand.AcceptTrade(1, 1, 1))
    }

    @Test
    fun `M18 se acepta la primera o la segunda contraoferta y no hay tercera`() {
        val first = offerToBoth().play(GameCommand.CounterTrade(1, 1, 1, cards(ore = 1), cards(wood = 2)))
        first.assertRejected(RejectReason.NOT_YOUR_ANSWER, GameCommand.AcceptTrade(1, 1, 1))
        assertEquals(cards(wood = 1, ore = 1), first.play(GameCommand.AcceptTrade(0, 1, 1)).hand(0))

        val second = first.play(GameCommand.CounterTrade(0, 1, 1, cards(wood = 2), cards(ore = 2)))
        assertEquals(cards(wood = 1, ore = 2), second.play(GameCommand.AcceptTrade(1, 1, 1)).hand(0))
        second.assertRejected(
            RejectReason.TOO_MANY_COUNTER_OFFERS,
            GameCommand.CounterTrade(1, 1, 1, cards(ore = 1), cards(wood = 3)),
        )
        // La oferta original sigue en pie para el otro rival.
        assertEquals(cards(wood = 2, ore = 1), second.play(GameCommand.AcceptTrade(2, 1, 2)).hand(0))
    }

    @Test
    fun `M18 la contraoferta cumple las mismas reglas que una oferta`() {
        val offered = offerToBoth()
        fun counter(give: ResourceCounts, get: ResourceCounts) = GameCommand.CounterTrade(1, 1, 1, give, get)
        offered.assertRejected(RejectReason.INVALID_TRADE, counter(cards(ore = 1), ResourceCounts.NONE))
        offered.assertRejected(RejectReason.INVALID_TRADE, counter(cards(ore = 1), cards(ore = 2)))
        offered.assertRejected(RejectReason.NOT_ENOUGH_CARDS, counter(cards(wool = 1), cards(wood = 1)))
    }

    @Test
    fun `M18 se puede retirar, y mandar otra retira la anterior`() {
        val offered = offerToBoth()
        val withdrawn = offered.play(GameCommand.WithdrawTrade(0, 1))
        withdrawn.assertRejected(RejectReason.OFFER_CLOSED, GameCommand.AcceptTrade(1, 1, 1))
        withdrawn.assertRejected(RejectReason.OFFER_CLOSED, GameCommand.WithdrawTrade(0, 1))

        val replaced = offered.playFull(GameCommand.OfferTrade(0, cards(wood = 3), cards(ore = 1), setOf(1)))
        assertEquals(GameEvent.TradeClosed(1, TradeCloseReason.REPLACED), replaced.events.first())
        // Quien contesta la vieja no acepta la nueva sin querer.
        replaced.state.assertRejected(RejectReason.OFFER_CLOSED, GameCommand.AcceptTrade(1, 1, 1))
        assertEquals(cards(ore = 1), replaced.state.play(GameCommand.AcceptTrade(1, 2, 1)).hand(0))
    }

    @Test
    fun `M18 si al aceptar no alcanzan las cartas se cancela sin mover nada`() {
        val spent = offerToBoth().changePlayer(0) { it.copy(hand = ResourceCounts.NONE) }
        val broke = offerToBoth().changePlayer(1) { it.copy(hand = ResourceCounts.NONE) }
        for (state in listOf(spent, broke)) {
            val result = state.playFull(GameCommand.AcceptTrade(1, 1, 1))
            assertEquals(state.players, result.state.players)
            assertNull(result.state.tradeOffer)
            assertEquals<List<GameEvent>>(
                listOf(GameEvent.TradeClosed(1, TradeCloseReason.NOT_ENOUGH_CARDS)),
                result.events,
            )
        }
    }

    @Test
    fun `M18 se cierra cuando todos rechazan o termina el turno`() {
        val one = offerToBoth().play(GameCommand.RejectTrade(1, 1, 1))
        assertNotNull(one.tradeOffer)
        one.assertRejected(RejectReason.OFFER_CLOSED, GameCommand.AcceptTrade(1, 1, 1))
        assertNull(one.play(GameCommand.RejectTrade(2, 1, 2)).tradeOffer)

        val ended = offerToBoth().playFull(GameCommand.EndTurn(0))
        assertNull(ended.state.tradeOffer)
        assertEquals(GameEvent.TradeClosed(1, TradeCloseReason.TURN_ENDED), ended.events.first())
    }

    @Test
    fun `M19 un puerto sirve en el turno en que se construye`() {
        val hex = Hex(2, -1)
        val state = midGame().road(0, hex.ring[1])
            .give(0, cards(wood = 1, brick = 1, wool = 1, grain = 1, ore = 4))
            .play(GameCommand.BuildSettlement(0, orePort))
            .play(bank(Resource.ORE, 2, Resource.WOOD))
            .play(bank(Resource.ORE, 2, Resource.BRICK))
            .play(GameCommand.BuildRoad(0, hex.ring[2]))
        assertEquals(ResourceCounts.NONE, state.hand(0))
    }

    @Test
    fun `M19 no se comercia ni se construye antes de tirar`() {
        val hex = Hex(0, 0)
        val state = midGame().beforeRoll().settlement(0, hex.vertices[0]).road(0, hex.ring[0], hex.ring[1])
            .give(0, cards(5, 5, 5, 5, 5))
        val commands = listOf(
            bank(Resource.WOOD, 4, Resource.ORE),
            GameCommand.OfferTrade(0, cards(wood = 1), cards(ore = 1), setOf(1)),
            GameCommand.BuildRoad(0, hex.ring[2]),
            GameCommand.BuildSettlement(0, hex.vertices[2]),
            GameCommand.BuildCity(0, hex.vertices[0]),
            GameCommand.BuyDevCard(0),
        )
        commands.forEach { state.assertRejected(RejectReason.MUST_ROLL_FIRST, it) }
        commands.forEach { state.copy(hasRolled = true).play(it) }
    }

    private fun trading() =
        midGame().give(0, cards(wood = 3)).give(1, cards(ore = 3)).give(2, cards(ore = 1))

    private fun offerToBoth() =
        trading().play(GameCommand.OfferTrade(0, cards(wood = 1), cards(ore = 1), setOf(1, 2)))
}
