package ovejasyladrillos.core

import kotlin.test.Test
import kotlin.test.assertEquals

class EventVisibilityTest {
    private fun GameEvent.seenBy(viewer: Int?) = listOf(this).visibleTo(viewer, active = 0).singleOrNull()

    @Test
    fun `O02 el recurso robado lo saben solo los dos involucrados`() {
        val theft = GameEvent.CardStolen(thief = 0, victim = 1, Resource.ORE)
        assertEquals(theft, theft.seenBy(0))
        assertEquals(theft, theft.seenBy(1))
        for (other in listOf(2, null)) assertEquals(theft.copy(resource = null), theft.seenBy(other))
    }

    @Test
    fun `O02 la carta comprada la sabe solo quien la compro`() {
        val bought = GameEvent.DevCardBought(0, DevCard.VICTORY_POINT)
        assertEquals(bought, bought.seenBy(0))
        for (other in listOf(1, null)) assertEquals(bought.copy(card = null), bought.seenBy(other))
    }

    @Test
    fun `O02 un comercio forzado no le muestra las cartas a un espectador`() {
        val taken = GameEvent.ForcedTradeTaken(0, 1, cards(ore = 2))
        val given = GameEvent.ForcedTradeGiven(0, 1, cards(wood = 2))
        for (player in 0..1) {
            assertEquals(taken, taken.seenBy(player))
            assertEquals(given, given.seenBy(player))
        }
        assertEquals(taken.copy(cards = null), taken.seenBy(null))
        assertEquals(given.copy(cards = null), given.seenBy(null))
    }

    @Test
    fun `O02 una oferta la ven quien la hizo y a quienes va`() {
        val terms = TradeTerms(cards(wood = 1), cards(ore = 1))
        val offer = GameEvent.TradeOffered(1, terms, setOf(1, 2))
        assertEquals(offer, offer.seenBy(0))
        assertEquals(offer.copy(to = setOf(1)), offer.seenBy(1))
        for (other in listOf(3, null)) assertEquals(null, offer.seenBy(other))

        for (event in listOf(GameEvent.TradeCountered(1, by = 1, rival = 1, terms), GameEvent.TradeRejected(1, by = 1, rival = 1))) {
            for (player in 0..1) assertEquals(event, event.seenBy(player))
            for (other in listOf(2, null)) assertEquals(null, event.seenBy(other))
        }
    }

    @Test
    fun `O02 lo publico lo ven todos`() {
        val public = listOf(
            GameEvent.CardsDiscarded(0, cards(wood = 4)),
            GameEvent.BankTraded(0, cards(wood = 4), cards(ore = 1)),
            GameEvent.TradeCompleted(1, 0, 1, TradeTerms(cards(wood = 1), cards(ore = 1))),
            GameEvent.YearOfPlentyTaken(0, cards(ore = 2)),
            GameEvent.MonopolyTaken(0, Resource.ORE, mapOf(1 to 2)),
            GameEvent.CardLost(0, Resource.ORE),
        )
        for (viewer in listOf(0, 1, 2, null)) assertEquals(public, public.visibleTo(viewer, active = 0))
    }
}
