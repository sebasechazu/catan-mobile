package ovejasyladrillos.core

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class VictoryTest {
    private val hex = Hex(0, 0)
    private val v = hex.vertices
    private val e = hex.ring
    private val board = midGame().board

    // Dos zonas que no se tocan, para que cada jugador tenga su camino.
    private val north = board.path(Hex(-1, -1).vertices[5], 7) { edge -> edge.endpoints.all { it.r < 0 } }
    private val south = board.path(Hex(1, 1).vertices[2], 7) { edge -> edge.endpoints.all { it.r > 0 } }

    private fun GameState.buildRoad(edge: EdgeId) = give(0, Rules.ROAD_COST).play(GameCommand.BuildRoad(0, edge))

    @Test
    fun `M29 se gana con 5 tramos y no con 4`() {
        val four = midGame().road(0, north.take(3)).buildRoad(north[3])
        assertEquals(4, four.longestRoad(0))
        assertNull(four.longestRoadHolder)
        val five = four.buildRoad(north[4])
        assertEquals(0, five.longestRoadHolder)
        assertEquals(2, five.visiblePoints(0))
    }

    @Test
    fun `M29 un circuito vale 6, con una rama 7, y una bifurcacion no suma`() {
        val circuit = midGame().road(0, e)
        assertEquals(6, circuit.longestRoad(0))
        val branch = board.edgesAt(v[0]).first { it !in e }
        assertEquals(7, circuit.road(0, branch).longestRoad(0))
        assertEquals(3, midGame().road(0, e[4], e[5], e[0], branch).longestRoad(0))
    }

    @Test
    fun `M29 los edificios propios no cortan y los rivales si`() {
        val roads = midGame().road(0, e.take(5))
        assertEquals(5, roads.settlement(0, v[2]).longestRoad(0))
        assertEquals(3, roads.settlement(1, v[2]).longestRoad(0))
        // En la punta no corta nada.
        assertEquals(5, roads.settlement(1, v[0]).longestRoad(0))
        assertEquals(6, midGame().road(0, e).settlement(1, v[0]).longestRoad(0))
    }

    @Test
    fun `M29 empatar no alcanza para sacarla`() {
        val state = midGame().road(1, south.take(5)).copy(longestRoadHolder = 1).road(0, north.take(4))
        val tied = state.buildRoad(north[4])
        assertEquals(1, tied.longestRoadHolder)
        assertEquals(0, tied.buildRoad(north[5]).longestRoadHolder)
    }

    /** El jugador 0 corta con un poblado la ruta del 1, que era de 6 tramos y tenía la carta. */
    private fun cut(position: Int, others: GameState.() -> GameState): Int? {
        val state = midGame(4).road(1, e).copy(longestRoadHolder = 1)
        // Circuito menos una arista: del vértice 0 al 5 son 5 tramos.
        val open = state.copy(roads = state.roads - e[5]).road(1, board.edgesAt(v[5]).first { it !in e })
        check(open.longestRoad(1) == 6)
        val access = board.edgesAt(v[position]).first { it !in e }
        return open.others().road(0, access).give(0, Rules.SETTLEMENT_COST)
            .play(GameCommand.BuildSettlement(0, v[position])).longestRoadHolder
    }

    @Test
    fun `M30 la ruta cortada cambia de dueño como corresponde`() {
        // Cortada en el vértice 1 le quedan 5 tramos; en el 3, solo 3.
        val far = board.path(Hex(1, 1).vertices[2], 6) { edge -> edge.endpoints.none { it in v } && edge.endpoints.all { it.r > 0 } }
        val far2 = board.path(Hex(-1, -1).vertices[5], 6) { edge ->
            edge.endpoints.all { it.r < 0 && it !in v } && edge.endpoints.none { p -> board.edgesAt(p).any { it in far } }
        }
        assertEquals(1, cut(1) { this }, "sigue primero")
        assertEquals(1, cut(1) { road(2, far.take(5)) }, "sigue empatado")
        assertEquals(2, cut(1) { road(2, far) }, "pasa al único más largo")
        assertEquals(2, cut(3) { road(2, far.take(5)) }, "pasa al único que llega a 5")
        assertNull(cut(3) { road(2, far.take(5)).road(3, far2.take(5)) }, "empatan otros dos")
        assertNull(cut(3) { road(2, far.take(4)) }, "nadie llega a 5")
    }

    private fun GameState.knights(player: Int, count: Int) = changePlayer(player) { it.copy(playedKnights = count) }

    private fun GameState.playKnight() = giveDev(0, DevCard.KNIGHT).play(GameCommand.PlayKnight(0))

    @Test
    fun `M31 el Gran Ejercito se gana con 3 y se saca superando`() {
        assertNull(midGame().knights(0, 1).giveDev(0, DevCard.KNIGHT, DevCard.KNIGHT).playKnight().largestArmyHolder)
        val three = midGame().knights(0, 2).playKnight()
        assertEquals(0, three.largestArmyHolder)
        assertEquals(2, three.visiblePoints(0))

        val rival = midGame().knights(1, 3).copy(largestArmyHolder = 1)
        assertEquals(1, rival.knights(0, 2).playKnight().largestArmyHolder)
        assertEquals(0, rival.knights(0, 3).playKnight().largestArmyHolder)
    }

    /** Cuatro ciudades del jugador: 8 puntos. */
    private fun GameState.eightPoints(player: Int) =
        city(player, *Hex(-1, -1).vertices.filterIndexed { i, _ -> i % 2 == 0 }.toTypedArray(), Hex(1, 1).vertices[2])

    @Test
    fun `M32 empezar el turno con 10 gana sin tirar`() {
        val state = midGame().eightPoints(1).giveDev(1, DevCard.VICTORY_POINT, DevCard.VICTORY_POINT)
        assertNull(state.winner)
        assertEquals(8, state.visiblePoints(1))
        val won = state.play(GameCommand.EndTurn(0))
        assertEquals(1, won.winner)
        won.assertRejected(RejectReason.GAME_OVER, GameCommand.RollDice(1))
        won.assertRejected(RejectReason.GAME_OVER, GameCommand.Discard(0, cards(ore = 1)))
    }

    @Test
    fun `M32 comprar el punto que falta gana en el momento`() {
        val state = midGame().eightPoints(0).giveDev(0, DevCard.VICTORY_POINT).give(0, Rules.DEV_CARD_COST)
            .copy(devDeck = listOf(DevCard.VICTORY_POINT))
        val result = state.playFull(GameCommand.BuyDevCard(0))
        assertEquals(0, result.state.winner)
        assertEquals(GameEvent.GameWon(0), result.events.last())
    }

    @Test
    fun `M32 llegar a 10 en el turno de otro no termina la partida`() {
        // El 0 corta la ruta del 2 y la carta pasa al 1, que llega a 10.
        val state = midGame().eightPoints(1).copy(longestRoadHolder = 2)
            .road(2, e.take(5))
            .road(1, board.path(Hex(1, 1).vertices[2], 5) { edge -> edge.endpoints.none { it in v } })
            .road(0, board.edgesAt(v[2]).first { it !in e })
            .give(0, Rules.SETTLEMENT_COST)
            .play(GameCommand.BuildSettlement(0, v[2]))
        assertEquals(1, state.longestRoadHolder)
        assertEquals(10, state.totalPoints(1))
        assertNull(state.winner)
        assertEquals(1, state.play(GameCommand.EndTurn(0)).winner)
    }
}
