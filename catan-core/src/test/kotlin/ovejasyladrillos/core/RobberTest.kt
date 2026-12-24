package ovejasyladrillos.core

import kotlin.test.Test
import kotlin.test.assertEquals

class RobberTest {
    private val target = Hex(1, 0)

    private fun GameState.rollSeven() = play(GameCommand.RollDice(activePlayer), dice(3, 4))

    @Test
    fun `M11 descarta la mitad redondeada para abajo quien tiene mas de 7`() {
        val state = midGame(4).beforeRoll()
            .give(0, cards(wood = 7)).giveDev(0, DevCard.KNIGHT, DevCard.MONOPOLY)
            .give(1, cards(brick = 8))
            .give(2, cards(wool = 9))
            .give(3, cards(ore = 11))
            .rollSeven()
        assertEquals(Phase.Discard(mapOf(1 to 4, 2 to 4, 3 to 5)), state.phase)

        state.assertRejected(RejectReason.NOTHING_TO_DISCARD, GameCommand.Discard(0, cards(wood = 3)))
        state.assertRejected(RejectReason.WRONG_AMOUNT, GameCommand.Discard(1, cards(brick = 5)))
        state.assertRejected(RejectReason.WRONG_AMOUNT, GameCommand.Discard(1, cards(brick = 3)))
        state.assertRejected(RejectReason.NOT_ENOUGH_CARDS, GameCommand.Discard(1, cards(brick = 3, ore = 1)))
        state.assertRejected(RejectReason.WRONG_PHASE, GameCommand.MoveRobber(0, target))

        // En cualquier orden.
        val done = state
            .play(GameCommand.Discard(3, cards(ore = 5)))
            .also { it.assertRejected(RejectReason.NOTHING_TO_DISCARD, GameCommand.Discard(3, cards(ore = 3))) }
            .play(GameCommand.Discard(1, cards(brick = 4)))
            .play(GameCommand.Discard(2, cards(wool = 4)))
        assertEquals(Phase.MoveRobber, done.phase)
        assertEquals(listOf(7L, 4L, 5L, 6L), done.players.map { it.hand.total })
    }

    @Test
    fun `M12 el ladron va a cualquier otro hexagono, tambien al desierto`() {
        val state = midGame().beforeRoll().copy(robber = target).rollSeven()
        state.assertRejected(RejectReason.ROBBER_MUST_MOVE, GameCommand.MoveRobber(0, target))
        state.assertRejected(RejectReason.INVALID_PLACE, GameCommand.MoveRobber(0, Hex(3, 0)))
        assertEquals(18, state.robberSpots().size)
        for (hex in state.robberSpots()) assertEquals(hex, state.play(GameCommand.MoveRobber(0, hex)).robber)
    }

    @Test
    fun `M13 roba una carta al azar a un rival pegado que elige quien movio`() {
        val state = midGame(4).beforeRoll()
            .settlement(0, target.vertices[0])
            .settlement(1, target.vertices[2])
            .settlement(2, target.vertices[4])
            .give(0, cards(wood = 1))
            .give(1, cards(brick = 2, ore = 1))
            .give(2, cards(wool = 1))
            .give(3, cards(grain = 1))
            .rollSeven()
        state.assertRejected(RejectReason.INVALID_VICTIM, GameCommand.MoveRobber(0, target, victim = 0))
        state.assertRejected(RejectReason.INVALID_VICTIM, GameCommand.MoveRobber(0, target, victim = 3))
        state.assertRejected(RejectReason.MUST_CHOOSE_VICTIM, GameCommand.MoveRobber(0, target))

        // Las cartas del rival, en orden: ladrillo, ladrillo, mineral.
        val stolen = List(3) { state.play(GameCommand.MoveRobber(0, target, 1), ScriptedRng(it)).hand(0) }
        assertEquals(listOf(cards(1, 1), cards(1, 1), cards(wood = 1, ore = 1)), stolen)
    }

    @Test
    fun `M13 si el rival no tiene cartas el turno sigue`() {
        val state = midGame().beforeRoll().settlement(1, target.vertices[2]).rollSeven()
        for (victim in listOf(1, null)) {
            val next = state.play(GameCommand.MoveRobber(0, target, victim))
            assertEquals(Phase.Turn, next.phase)
            assertEquals(ResourceCounts.NONE, next.hand(0))
        }
    }

    @Test
    fun `M14 no se comercia hasta resolver el 7 y despues si`() {
        // El puerto de mineral está en el hexágono (2,-1).
        val port = Hex(2, -1)
        val state = midGame().beforeRoll()
            .settlement(0, port.vertices[1])
            .road(0, port.ring[1], port.ring[2])
            .give(0, cards(ore = 2, wood = 1, brick = 1, wool = 1, grain = 1))
            .rollSeven()
        val trade = GameCommand.TradeWithBank(0, Resource.ORE, 2, Resource.WOOD)
        state.assertRejected(RejectReason.WRONG_PHASE, trade)
        state.assertRejected(
            RejectReason.WRONG_PHASE,
            GameCommand.OfferTrade(0, cards(ore = 1), cards(wood = 1), setOf(1)),
        )
        state.assertRejected(RejectReason.WRONG_PHASE, GameCommand.EndTurn(0))

        val resolved = state.play(GameCommand.MoveRobber(0, port))
        assertEquals(cards(wood = 2, brick = 1, wool = 1, grain = 1), resolved.play(trade).hand(0))
        assertEquals(2, resolved.play(GameCommand.BuildSettlement(0, port.vertices[3])).visiblePoints(0))
    }
}
