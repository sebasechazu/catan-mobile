package ovejasyladrillos.core

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class HouseRulesTest {
    private val target = Hex(1, 0)
    private val board = midGame().board

    /** Vértices que no se molestan entre sí, lejos de [target]. */
    private val apart = board.vertices.filter { target !in it.hexes }.fold(emptyList<VertexId>()) { chosen, v ->
        if (board.neighborsOf(v).any { it in chosen || target in it.hexes }) chosen else chosen + v
    }

    private fun friendly(players: Int = 3) =
        midGame(players).copy(config = GameConfig(BoardType.BEGINNER, friendlyRobber = true), phase = Phase.MoveRobber)

    private fun delayed(players: Int = 3, isFriendly: Boolean = false) = midGame(players).copy(
        config = GameConfig(BoardType.BEGINNER, friendlyRobber = isFriendly, delayedRobber = true),
        robberActive = false,
    )

    // M37

    @Test
    fun `M37 no se pone al lado de quien tiene 2 puntos visibles o menos`() {
        val two = friendly().settlement(1, target.vertices[0], apart[0]).give(1, cards(ore = 1))
        assertFalse(target in two.robberSpots())
        two.assertRejected(RejectReason.INVALID_PLACE, GameCommand.MoveRobber(0, target, 1))
        two.giveDev(1, DevCard.VICTORY_POINT)
            .assertRejected(RejectReason.INVALID_PLACE, GameCommand.MoveRobber(0, target, 1))

        val three = two.settlement(1, apart[1])
        val robbed = three.play(GameCommand.MoveRobber(0, target, 1), ScriptedRng(0))
        assertEquals(cards(ore = 1), robbed.hand(0))
        // Al lado de los dos, manda el protegido.
        three.settlement(2, target.vertices[2])
            .assertRejected(RejectReason.INVALID_PLACE, GameCommand.MoveRobber(0, target, 1))
    }

    @Test
    fun `M37 el descarte por el 7 sigue igual`() {
        val seven = friendly().copy(phase = Phase.Turn, hasRolled = false).give(1, cards(ore = 8))
            .play(GameCommand.RollDice(0), dice(3, 4))
        assertEquals(Phase.Discard(mapOf(1 to 4)), seven.phase)
    }

    @Test
    fun `M37 si no hay lugar va al desierto o se queda ahi`() {
        // En la isla entera siempre queda algún lugar, así que se achica.
        val small = Board(board.tiles.filter { it.hex == board.desert || it.hex == target }, emptyList())
        val away = friendly().copy(board = small, robber = target).settlement(1, target.vertices[1])
        assertEquals(listOf(board.desert), away.robberSpots())
        assertEquals(board.desert, away.play(GameCommand.MoveRobber(0, board.desert)).robber)

        val home = away.copy(robber = board.desert)
        assertEquals(listOf(board.desert), home.robberSpots())
        val stayed = home.playFull(GameCommand.MoveRobber(0, board.desert))
        assertEquals(Phase.Turn, stayed.state.phase)
        assertEquals(emptyList(), stayed.events)
        home.assertRejected(RejectReason.INVALID_PLACE, GameCommand.MoveRobber(0, target))
    }

    @Test
    fun `M37 a los neutrales no los cuida`() {
        val state = friendly(2)
        val hex = state.buildings.keys.first().hexes.first { it != board.desert }
        assertTrue(hex in state.robberSpots())
        assertEquals(hex, state.play(GameCommand.MoveRobber(0, hex)).robber)
        assertFalse(hex in state.settlement(1, hex.vertices.first { it in state.settlementSpots(2) }).robberSpots())
    }

    // M38

    private fun GameState.points(vararg count: Int): GameState {
        var used = 0
        return count.foldIndexed(this) { player, state, n ->
            state.settlement(player, *apart.subList(used, used + n).toTypedArray()).also { used += n }
        }
    }

    @Test
    fun `M38 la partida empieza con el ladron sin actuar`() {
        fun active(delayed: Boolean) =
            GameEngine.newGame(GameConfig(delayedRobber = delayed), listOf("a", "b", "c"), SeededRng(1)).robberActive
        assertFalse(active(true))
        assertTrue(active(false))
    }

    @Test
    fun `M38 antes de los 3 puntos un 7 no hace nada y los Caballeros no se juegan`() {
        val state = delayed().points(3, 3, 2).beforeRoll().give(1, cards(ore = 9)).giveDev(0, DevCard.KNIGHT)
        val seven = state.playFull(GameCommand.RollDice(0), dice(3, 4))
        assertEquals(Phase.Turn, seven.state.phase)
        assertEquals(cards(ore = 9), seven.state.hand(1))
        assertTrue(GameEvent.SevenIgnored(0) in seven.events)
        state.assertRejected(RejectReason.ROBBER_NOT_ACTIVE, GameCommand.PlayKnight(0))
        val bought = state.copy(hasRolled = true, devDeck = listOf(DevCard.KNIGHT)).give(0, Rules.DEV_CARD_COST)
            .play(GameCommand.BuyDevCard(0))
        assertEquals(listOf(DevCard.KNIGHT), bought.players[0].newDevCards)
    }

    /** Al jugador 0 le falta un poblado para que todos tengan 3 puntos. */
    private fun GameState.reachThree(): CommandResult.Accepted {
        val free = apart.first { it !in buildings && board.neighborsOf(it).none { v -> v in buildings } }
        return road(0, board.edgesAt(free).first()).give(0, Rules.SETTLEMENT_COST)
            .playFull(GameCommand.BuildSettlement(0, free))
    }

    @Test
    fun `M38 cuando todos llegan a 3 se activa y no se apaga mas`() {
        val reached = delayed().points(2, 3, 3).reachThree()
        assertTrue(reached.state.robberActive)
        assertTrue(GameEvent.RobberActivated in reached.events)

        val fewer = reached.state.copy(buildings = emptyMap()).beforeRoll().giveDev(0, DevCard.KNIGHT)
        assertEquals(Phase.MoveRobber, fewer.play(GameCommand.RollDice(0), dice(3, 4)).phase)
        assertEquals(Phase.MoveRobber, fewer.play(GameCommand.PlayKnight(0)).phase)
        assertTrue(fewer.play(GameCommand.PlayKnight(0)).robberActive)
    }

    @Test
    fun `M38 las cartas de punto ocultas no cuentan`() {
        val state = delayed().points(2, 3, 2).giveDev(2, DevCard.VICTORY_POINT)
        assertFalse(state.reachThree().state.robberActive)
    }

    @Test
    fun `M38 de a dos los neutrales no cuentan`() {
        val base = delayed(2).copy(buildings = emptyMap()).points(2, 3)
        val state = base.settlement(2, apart.first { v -> v !in base.buildings && base.board.neighborsOf(v).none { it in base.buildings } })
        assertTrue(state.reachThree().state.robberActive)
    }

    // M39

    @Test
    fun `M39 las dos juntas`() {
        val almost = delayed(isFriendly = true).points(2, 3, 2).beforeRoll()
        assertEquals(Phase.Turn, almost.play(GameCommand.RollDice(0), dice(3, 4)).phase)

        val active = delayed(isFriendly = true).points(2, 3, 3).reachThree().state.copy(hasRolled = false)
        val moving = active.play(GameCommand.RollDice(0), dice(3, 4))
        val hex = active.buildings.entries.first { it.value.owner == 1 }.key.hexes
            .first { h -> board.tile(h) != null && h != active.robber }
        assertTrue(hex in moving.robberSpots())
        // Si vuelve a tener 2, lo cuida de nuevo.
        val lost = active.buildings.entries.last { it.value.owner == 1 && hex !in it.key.hexes }.key
        val again = moving.copy(buildings = moving.buildings - lost)
        assertEquals(2, again.visiblePoints(1))
        again.assertRejected(RejectReason.INVALID_PLACE, GameCommand.MoveRobber(0, hex))
    }
}
