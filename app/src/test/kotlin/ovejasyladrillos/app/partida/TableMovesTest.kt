package ovejasyladrillos.app.partida

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue
import ovejasyladrillos.core.DevCard
import ovejasyladrillos.core.DiceRoll
import ovejasyladrillos.core.GameConfig
import ovejasyladrillos.core.GameEvent
import ovejasyladrillos.core.Hex
import ovejasyladrillos.core.HexProduction
import ovejasyladrillos.core.Resource
import ovejasyladrillos.core.ResourceCounts
import ovejasyladrillos.core.TradeTerms

class TableMovesTest {
    private val wool = CardFace.OfResource(Resource.WOOL)
    private val ore = CardFace.OfResource(Resource.ORE)
    private val hidden = CardFace.OfResource(null)

    private fun steps(vararg events: GameEvent) = events.toList().tableSteps(human = 0)

    @Test
    fun `al comerciar las cartas se cruzan`() {
        val terms = TradeTerms(ResourceCounts.of(Resource.WOOL, 2), ResourceCounts.of(Resource.ORE))
        assertEquals(
            listOf(TableStep.Fly(listOf(FlyingCard(1, 2, wool), FlyingCard(1, 2, wool), FlyingCard(2, 1, ore)))),
            steps(GameEvent.TradeCompleted(1, active = 1, rival = 2, terms)),
        )
        assertEquals(
            listOf(TableStep.Fly(List(4) { FlyingCard(0, null, wool) } + FlyingCard(null, 0, ore))),
            steps(GameEvent.BankTraded(0, ResourceCounts.of(Resource.WOOL, 4), ResourceCounts.of(Resource.ORE))),
        )
    }

    @Test
    fun `primero los dados y despues las cartas desde cada hexagono`() {
        val roll = DiceRoll(1, 3)
        val (a, b) = Hex(1, -1) to Hex(0, 1)
        val produced = GameEvent.ResourcesProduced(
            mapOf(1 to ResourceCounts.of(Resource.WOOL, 2)),
            sources = listOf(HexProduction(a, mapOf(1 to ResourceCounts.of(Resource.WOOL, 2))), HexProduction(b, emptyMap())),
        )
        val all = steps(GameEvent.DiceRolled(1, roll), produced)
        assertEquals(
            listOf(TableStep.Roll(roll), TableStep.Light(listOf(a, b)), TableStep.Fly(List(2) { FlyingCard(null, 1, wool, a) })),
            all,
        )
        assertEquals(ResourceCounts.of(Resource.WOOL, 2), TableMoves(1, all).arrivingCards(1))
        assertEquals(ResourceCounts.NONE, TableMoves(1, all).arrivingCards(0))
    }

    @Test
    fun `cobra un jugador por vez y cada uno suma cuando le llegan`() {
        val (a, b) = Hex(0, 0) to Hex(1, 0)
        val one = ResourceCounts.of(Resource.WOOL)
        val two = ResourceCounts.of(Resource.WOOL, 2)
        val sources = listOf(HexProduction(a, mapOf(0 to two, 1 to one)), HexProduction(b, mapOf(0 to one)))
        val steps = steps(GameEvent.ResourcesProduced(mapOf(0 to one + two, 1 to one), sources = sources))
        val mine = TableStep.Fly(List(2) { FlyingCard(null, 0, wool, a) } + FlyingCard(null, 0, wool, b))
        assertEquals(listOf(TableStep.Light(listOf(a, b)), mine, TableStep.Fly(listOf(FlyingCard(null, 1, wool, a)))), steps)
        val moves = TableMoves(1, steps)
        assertEquals(listOf(3, 0, 0), (1..3).map { moves.after(it).arriving(0) })
        assertEquals(listOf(1, 1, 0), (1..3).map { moves.after(it).arriving(1) })
    }

    @Test
    fun `si nadie cobra solo ruedan los dados`() {
        val roll = DiceRoll(3, 4)
        assertEquals(listOf<TableStep>(TableStep.Roll(roll)), steps(GameEvent.DiceRolled(0, roll), GameEvent.DiscardRequired(emptyMap())))
    }

    @Test
    fun `lo que descarta un rival va boca abajo`() {
        val cards = ResourceCounts.of(Resource.WOOL)
        assertEquals(listOf(TableStep.Fly(listOf(FlyingCard(0, null, wool)))), steps(GameEvent.CardsDiscarded(0, cards)))
        assertEquals(listOf(TableStep.Fly(listOf(FlyingCard(1, null, hidden)))), steps(GameEvent.CardsDiscarded(1, cards)))
    }

    @Test
    fun `nunca se ve que carta de desarrollo se compro`() {
        for (player in 0..1) {
            assertEquals(
                listOf(TableStep.Fly(listOf(FlyingCard(null, player, CardFace.Development)))),
                steps(GameEvent.DevCardBought(player, DevCard.MONOPOLY)),
            )
        }
    }

    @Test
    fun `el monopolio muestra la carta y despues junta`() {
        val played = GameEvent.DevCardPlayed(1, DevCard.MONOPOLY)
        val show = TableStep.Show(1, DevCard.MONOPOLY)
        assertEquals(
            listOf(show, TableStep.Fly(listOf(FlyingCard(0, 1, wool), FlyingCard(2, 1, wool)))),
            steps(played, GameEvent.MonopolyTaken(1, Resource.WOOL, mapOf(0 to 1, 2 to 1))),
        )
        assertEquals(listOf<TableStep>(show), steps(played, GameEvent.MonopolyTaken(1, Resource.WOOL, emptyMap())))
    }

    @Test
    fun `la ficha suma las cartas cuando llegan y nunca baja de cero`() {
        val start = LocalMatch.start(GameConfig(), listOf("Turco", "Yorch"), seed = 1).view
        val view = start.copy(players = start.players.map { it.copy(handSize = 2) })
        val moves = TableMoves(1, listOf(TableStep.Fly(listOf(FlyingCard(1, 2, wool), FlyingCard(null, 0, CardFace.Development)))))
        assertEquals(listOf(0, 0, -1), view.players.indices.map { view.shownCards(it, null, moves) - view.players[it].handSize })
        assertEquals(0, start.shownCards(2, null, moves))
        // Si ya gastó la carta antes de que llegue, la mano mostrada queda en cero y no falla.
        val arriving = TableMoves(2, listOf(TableStep.Fly(listOf(FlyingCard(null, 0, wool)))))
        assertEquals(ResourceCounts.NONE, start.shownHand(arriving))
    }

    @Test
    fun `van en fila y llegan todas`() {
        val cards = List(12) { FlyingCard(0, null, wool) }
        assertTrue(cards.flightTime() < 700)
        assertEquals(1f, cards.progressOf(4, 1f), 0.001f)
        assertEquals(0f, cards.progressOf(4, 0.2f))
        assertTrue(cards.progressOf(0, 0.4f) > cards.progressOf(1, 0.4f))
    }

    @Test
    fun `un numero repetido rueda, se avisa y rueda el siguiente`() {
        val steps = listOf(GameEvent.RollRepeated(0, DiceRoll(2, 2)), GameEvent.DiceRolled(0, DiceRoll(1, 4))).tableSteps(0)
        assertEquals(listOf(TableStep.Roll(DiceRoll(2, 2)), TableStep.Roll(DiceRoll(1, 4))), steps.filterIsInstance<TableStep.Roll>())
        assertEquals(1, steps.indexOfFirst { it is TableStep.Tell })
    }

    @Test
    fun `avisa si el ladron todavia no actua y cuando empieza`() {
        val steps = listOf(GameEvent.SevenIgnored(1), GameEvent.RobberActivated).tableSteps(0)
        assertEquals(2, steps.filterIsInstance<TableStep.Tell>().size)
    }
}
