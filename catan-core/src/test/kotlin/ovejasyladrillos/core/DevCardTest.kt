package ovejasyladrillos.core

import kotlin.test.Test
import kotlin.test.assertEquals

class DevCardTest {
    private val hex = Hex(0, 0)

    @Test
    fun `M24 se juega una por turno, tambien antes de tirar`() {
        val state = midGame().beforeRoll().giveDev(0, DevCard.MONOPOLY, DevCard.YEAR_OF_PLENTY)
            .play(GameCommand.PlayMonopoly(0, Resource.ORE))
        assertEquals(false, state.hasRolled)
        val second = GameCommand.PlayYearOfPlenty(0, cards(ore = 2))
        state.assertRejected(RejectReason.DEV_CARD_ALREADY_PLAYED, second)

        val rolled = state.play(GameCommand.RollDice(0), dice(1, 1))
        rolled.assertRejected(RejectReason.DEV_CARD_ALREADY_PLAYED, second)

        // En su próximo turno ya puede.
        var later = rolled.play(GameCommand.EndTurn(0))
        for (player in 1..2) {
            later = later.play(GameCommand.RollDice(player), dice(1, 1)).play(GameCommand.EndTurn(player))
        }
        assertEquals(cards(ore = 2), later.play(second).hand(0))
    }

    @Test
    fun `M24 la recien comprada espera al proximo turno`() {
        val state = midGame().copy(devDeck = listOf(DevCard.MONOPOLY)).give(0, Rules.DEV_CARD_COST)
            .play(GameCommand.BuyDevCard(0))
        val play = GameCommand.PlayMonopoly(0, Resource.ORE)
        state.assertRejected(RejectReason.DEV_CARD_NOT_PLAYABLE, play)
        assertEquals(listOf(DevCard.MONOPOLY), state.play(GameCommand.EndTurn(0)).players[0].devCards)
        midGame().assertRejected(RejectReason.DEV_CARD_NOT_PLAYABLE, play)
        midGame().giveDev(1, DevCard.MONOPOLY)
            .assertRejected(RejectReason.NOT_YOUR_TURN, GameCommand.PlayMonopoly(1, Resource.ORE))
    }

    @Test
    fun `M25 el Caballero mueve y roba sin descarte, tambien despues de un 7`() {
        val target = Hex(1, 0)
        val afterSeven = midGame().beforeRoll().giveDev(0, DevCard.KNIGHT)
            .settlement(1, target.vertices[2])
            .play(GameCommand.RollDice(0), dice(3, 4))
            .play(GameCommand.MoveRobber(0, Hex(0, 1)))
            .give(1, cards(ore = 9))
            .play(GameCommand.PlayKnight(0))
        assertEquals(Phase.MoveRobber, afterSeven.phase)
        afterSeven.assertRejected(RejectReason.ROBBER_MUST_MOVE, GameCommand.MoveRobber(0, Hex(0, 1)))

        val done = afterSeven.play(GameCommand.MoveRobber(0, target, 1), ScriptedRng(0))
        assertEquals(cards(ore = 1), done.hand(0))
        assertEquals(cards(ore = 8), done.hand(1))
        assertEquals(1, done.players[0].playedKnights)
    }

    @Test
    fun `M25 con el Caballero antes de tirar todavia falta tirar`() {
        val state = midGame().beforeRoll().giveDev(0, DevCard.KNIGHT)
            .play(GameCommand.PlayKnight(0))
            .also { it.assertRejected(RejectReason.WRONG_PHASE, GameCommand.RollDice(0)) }
            .play(GameCommand.MoveRobber(0, Hex(1, 0)))
        assertEquals(true, state.play(GameCommand.RollDice(0), dice(1, 1)).hasRolled)
    }

    @Test
    fun `M26 pone dos caminos gratis en lugares validos`() {
        val state = midGame().giveDev(0, DevCard.ROAD_BUILDING).road(0, hex.ring[0])
            .play(GameCommand.PlayRoadBuilding(0))
        state.assertRejected(RejectReason.INVALID_PLACE, GameCommand.BuildRoad(0, hex.ring[3]))
        state.assertRejected(RejectReason.WRONG_PHASE, GameCommand.EndTurn(0))
        val done = state.play(GameCommand.BuildRoad(0, hex.ring[1])).play(GameCommand.BuildRoad(0, hex.ring[2]))
        assertEquals(Phase.Turn, done.phase)
        assertEquals(12, done.roadsLeft(0))
        assertEquals(listOf(DevCard.ROAD_BUILDING), done.usedProgressCards)
    }

    @Test
    fun `M26 con pocos caminos pone los que quedan y la carta se gasta igual`() {
        val board = midGame().board
        fun withRoads(count: Int) = midGame().giveDev(0, DevCard.ROAD_BUILDING)
            .road(0, board.path(hex.vertices[0], count))
            .play(GameCommand.PlayRoadBuilding(0))

        val one = withRoads(14)
        assertEquals(Phase.RoadBuilding(1), one.phase)
        assertEquals(Phase.Turn, one.play(GameCommand.BuildRoad(0, one.roadSpots(0).first())).phase)

        val none = withRoads(15)
        assertEquals(Phase.Turn, none.phase)
        assertEquals(emptyList(), none.players[0].devCards)
    }

    @Test
    fun `M27 Monopolio junta todo lo de los demas, y si nadie tiene se gasta igual`() {
        val state = midGame().giveDev(0, DevCard.MONOPOLY)
            .give(0, cards(ore = 1)).give(1, cards(ore = 3, wood = 2)).give(2, cards(ore = 2))
        val done = state.play(GameCommand.PlayMonopoly(0, Resource.ORE))
        assertEquals(listOf(cards(ore = 6), cards(wood = 2), ResourceCounts.NONE), done.players.map { it.hand })

        val nothing = state.play(GameCommand.PlayMonopoly(0, Resource.WOOL))
        assertEquals(state.players.map { it.hand }, nothing.players.map { it.hand })
        assertEquals(emptyList(), nothing.players[0].devCards)
    }

    @Test
    fun `M28 el mazo tiene 25 cartas y vacio no se compra`() {
        val deck = midGame().devDeck
        assertEquals(
            mapOf(
                DevCard.KNIGHT to 14, DevCard.ROAD_BUILDING to 2, DevCard.YEAR_OF_PLENTY to 2,
                DevCard.MONOPOLY to 2, DevCard.VICTORY_POINT to 5,
            ),
            deck.groupingBy { it }.eachCount(),
        )
        val state = midGame().give(0, Rules.DEV_CARD_COST)
        val bought = state.play(GameCommand.BuyDevCard(0))
        assertEquals(deck.drop(1), bought.devDeck)
        assertEquals(listOf(deck.first()), bought.players[0].newDevCards)
        state.copy(devDeck = emptyList()).assertRejected(RejectReason.DECK_EMPTY, GameCommand.BuyDevCard(0))
    }
}
