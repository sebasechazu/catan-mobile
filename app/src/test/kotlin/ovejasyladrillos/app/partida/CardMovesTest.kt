package ovejasyladrillos.app.partida

import ovejasyladrillos.core.DevCard
import ovejasyladrillos.core.GameConfig
import ovejasyladrillos.core.GameEvent
import ovejasyladrillos.core.Resource
import ovejasyladrillos.core.ResourceCounts
import ovejasyladrillos.core.TradeTerms
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class CardMovesTest {
    private val wool = CardFace.OfResource(Resource.WOOL)
    private val ore = CardFace.OfResource(Resource.ORE)
    private val hidden = CardFace.OfResource(null)

    private fun steps(vararg events: GameEvent) = events.toList().cardSteps(human = 0)

    @Test
    fun `al comerciar las cartas se cruzan`() {
        val terms = TradeTerms(ResourceCounts.of(Resource.WOOL, 2), ResourceCounts.of(Resource.ORE))
        assertEquals(
            listOf(CardStep.Fly(listOf(FlyingCard(1, 2, wool), FlyingCard(1, 2, wool), FlyingCard(2, 1, ore)))),
            steps(GameEvent.TradeCompleted(1, active = 1, rival = 2, terms)),
        )
        assertEquals(
            listOf(CardStep.Fly(List(4) { FlyingCard(0, null, wool) } + FlyingCard(null, 0, ore))),
            steps(GameEvent.BankTraded(0, ResourceCounts.of(Resource.WOOL, 4), ResourceCounts.of(Resource.ORE))),
        )
    }

    @Test
    fun `lo que descarta un rival va boca abajo`() {
        val cards = ResourceCounts.of(Resource.WOOL)
        assertEquals(listOf(CardStep.Fly(listOf(FlyingCard(0, null, wool)))), steps(GameEvent.CardsDiscarded(0, cards)))
        assertEquals(listOf(CardStep.Fly(listOf(FlyingCard(1, null, hidden)))), steps(GameEvent.CardsDiscarded(1, cards)))
    }

    @Test
    fun `nunca se ve que carta de desarrollo se compro`() {
        for (player in 0..1) {
            assertEquals(
                listOf(CardStep.Fly(listOf(FlyingCard(null, player, CardFace.Development)))),
                steps(GameEvent.DevCardBought(player, DevCard.MONOPOLY)),
            )
        }
    }

    @Test
    fun `el monopolio muestra la carta y despues junta`() {
        val played = GameEvent.DevCardPlayed(1, DevCard.MONOPOLY)
        val show = CardStep.Show(1, DevCard.MONOPOLY)
        assertEquals(
            listOf(show, CardStep.Fly(listOf(FlyingCard(0, 1, wool), FlyingCard(2, 1, wool)))),
            steps(played, GameEvent.MonopolyTaken(1, Resource.WOOL, mapOf(0 to 1, 2 to 1))),
        )
        assertEquals(listOf<CardStep>(show), steps(played, GameEvent.MonopolyTaken(1, Resource.WOOL, emptyMap())))
    }

    @Test
    fun `la ficha suma las cartas cuando llegan`() {
        val view = Match.start(GameConfig(), listOf("Turco", "Yorch"), seed = 1).view
        val moves = CardMoves(1, listOf(CardStep.Fly(listOf(FlyingCard(1, 2, wool), FlyingCard(null, 0, CardFace.Development)))))
        assertEquals(listOf(0, 0, -1), view.players.indices.map { view.shownCards(it, null, moves) - view.players[it].handSize })
    }

    @Test
    fun `van en fila y llegan todas`() {
        val cards = List(12) { FlyingCard(0, null, wool) }
        assertTrue(cards.flightTime() < 700)
        assertEquals(1f, cards.progressOf(4, 1f), 0.001f)
        assertEquals(0f, cards.progressOf(4, 0.2f))
        assertTrue(cards.progressOf(0, 0.4f) > cards.progressOf(1, 0.4f))
    }
}
