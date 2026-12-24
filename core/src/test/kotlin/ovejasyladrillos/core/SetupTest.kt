package ovejasyladrillos.core

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith

class SetupTest {
    private val ids = listOf("a", "b", "c", "d")

    private fun start(players: Int = 4) =
        GameEngine.newGame(GameConfig(BoardType.BEGINNER), ids.take(players), SeededRng(7))

    private fun GameState.placeAt(vertex: VertexId) =
        play(GameCommand.BuildSettlement(activePlayer, vertex))
            .let { it.play(GameCommand.BuildRoad(it.activePlayer, board.edgesAt(vertex).first())) }

    @Test
    fun `M04 el orden se sortea`() {
        val orders = List(100) { seed ->
            GameEngine.newGame(GameConfig(), ids, SeededRng(seed.toLong())).players.map { it.id }
        }
        assertEquals(ids.toSet(), orders.map { it.first() }.toSet())
        orders.forEach { assertEquals(ids, it.sorted()) }
    }

    @Test
    fun `M04 se coloca en serpiente y empieza el primero`() {
        for ((players, expected) in mapOf(3 to listOf(0, 1, 2, 2, 1, 0), 4 to listOf(0, 1, 2, 3, 3, 2, 1, 0))) {
            var state = start(players)
            val order = mutableListOf<Int>()
            while (state.phase is Phase.SetupSettlement) {
                order += state.activePlayer
                state = state.placeAt(state.settlementSpots(state.activePlayer).first())
            }
            assertEquals(expected, order)
            assertEquals(Phase.Turn, state.phase)
            assertEquals(0, state.activePlayer)
            assertEquals(1, state.turnId)
            state.players.indices.forEach { assertEquals(2, state.visiblePoints(it)) }
        }
    }

    @Test
    fun `M04 no coloca quien no tiene el turno`() {
        val state = start()
        val vertex = Hex(0, 0).vertices[0]
        state.assertRejected(RejectReason.NOT_YOUR_TURN, GameCommand.BuildSettlement(1, vertex))
        state.assertRejected(RejectReason.UNKNOWN_PLAYER, GameCommand.BuildSettlement(4, vertex))
        state.assertRejected(RejectReason.WRONG_PHASE, GameCommand.RollDice(0))
    }

    @Test
    fun `M05 solo el segundo poblado da cartas y el desierto nada`() {
        var state = start(3)
        val first = Hex(0, -1).vertices[0]
        state = state.placeAt(first)
        assertEquals(ResourceCounts.NONE, state.hand(0))
        while ((state.phase as Phase.SetupSettlement).step < 3) {
            state = state.placeAt(state.settlementSpots(state.activePlayer).last())
        }
        // Toca el desierto, el bosque (1,0) y el campo (0,1).
        val events = state.playFull(GameCommand.BuildSettlement(2, Hex(0, 0).vertices[2])).events
        val sources = events.filterIsInstance<GameEvent.ResourcesProduced>().single().sources
        assertEquals(
            setOf(HexProduction(Hex(1, 0), mapOf(2 to cards(wood = 1))), HexProduction(Hex(0, 1), mapOf(2 to cards(grain = 1)))),
            sources.toSet(),
        )
        state = state.placeAt(Hex(0, 0).vertices[2])
        assertEquals(cards(wood = 1, grain = 1), state.hand(2))
        assertEquals(19 * 5 - 2, state.bank.total.toInt())
    }

    @Test
    fun `M06 el poblado respeta la distancia y el camino toca ese poblado`() {
        val hex = Hex(0, 0)
        val afterFirst = start().placeAt(hex.vertices[0])
        for (bad in listOf(hex.vertices[0], hex.vertices[1], hex.vertices[5], VertexId(9, 9, VertexId.Tip.N))) {
            afterFirst.assertRejected(RejectReason.INVALID_PLACE, GameCommand.BuildSettlement(1, bad))
        }
        val placed = afterFirst.play(GameCommand.BuildSettlement(1, hex.vertices[2]))
        placed.assertRejected(RejectReason.INVALID_PLACE, GameCommand.BuildRoad(1, hex.ring[4]))
        placed.assertRejected(RejectReason.WRONG_PHASE, GameCommand.BuildSettlement(1, hex.vertices[4]))
        assertEquals(1, placed.play(GameCommand.BuildRoad(1, hex.ring[2])).roads[hex.ring[2]])
    }

    @Test
    fun `M06 en la segunda vuelta el camino toca el segundo poblado y no el primero`() {
        var state = start(3)
        val spots = listOf(Hex(-1, -1), Hex(1, -1), Hex(0, 1)).map { it.vertices[0] }
        spots.forEach { state = state.placeAt(it) }
        state = state.play(GameCommand.BuildSettlement(2, Hex(2, 0).vertices[2]))
        val besideFirst = state.board.edgesAt(spots[2]).first { it !in state.roads }
        state.assertRejected(RejectReason.INVALID_PLACE, GameCommand.BuildRoad(2, besideFirst))
    }

    @Test
    fun `no se crea una partida con una cantidad invalida de jugadores`() {
        for (count in listOf(0, 1, 5)) {
            assertFailsWith<IllegalArgumentException> {
                GameEngine.newGame(GameConfig(), List(count) { "j$it" }, SeededRng(1))
            }
        }
    }
}
