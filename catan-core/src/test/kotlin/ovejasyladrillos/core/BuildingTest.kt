package ovejasyladrillos.core

import kotlin.test.Test
import kotlin.test.assertEquals

class BuildingTest {
    private val hex = Hex(0, 0)
    private val v = hex.vertices
    private val e = hex.ring

    @Test
    fun `M20 se cobra el costo exacto y vuelve a la banca`() {
        val base = midGame().settlement(0, v[0]).road(0, e[0], e[1])
        val builds = mapOf(
            GameCommand.BuildRoad(0, e[2]) to cards(wood = 1, brick = 1),
            GameCommand.BuildSettlement(0, v[2]) to cards(wood = 1, brick = 1, wool = 1, grain = 1),
            GameCommand.BuildCity(0, v[0]) to cards(ore = 3, grain = 2),
            GameCommand.BuyDevCard(0) to cards(ore = 1, wool = 1, grain = 1),
        )
        for ((command, cost) in builds) {
            val state = base.give(0, cost).play(command)
            assertEquals(ResourceCounts.NONE, state.hand(0))
            assertEquals(95L, state.bank.total)
            for (missing in Resource.entries.filter { cost[it] > 0 }) {
                base.give(0, cost - ResourceCounts.of(missing)).assertRejected(RejectReason.NOT_ENOUGH_CARDS, command)
            }
        }
    }

    @Test
    fun `M21 un camino toca algo propio y no pasa a traves de un rival`() {
        val rich = midGame().give(0, cards(wood = 5, brick = 5))
        val fromRoad = rich.road(0, e[0])
        assertEquals(0, fromRoad.play(GameCommand.BuildRoad(0, e[1])).roads[e[1]])
        assertEquals(0, rich.settlement(0, v[1]).play(GameCommand.BuildRoad(0, e[1])).roads[e[1]])

        rich.assertRejected(RejectReason.INVALID_PLACE, GameCommand.BuildRoad(0, e[1]))
        fromRoad.assertRejected(RejectReason.INVALID_PLACE, GameCommand.BuildRoad(0, e[3]))
        fromRoad.assertRejected(RejectReason.INVALID_PLACE, GameCommand.BuildRoad(0, e[0]))
        fromRoad.road(1, e[1]).assertRejected(RejectReason.INVALID_PLACE, GameCommand.BuildRoad(0, e[1]))
        fromRoad.assertRejected(RejectReason.INVALID_PLACE, GameCommand.BuildRoad(0, EdgeId(9, 9, EdgeId.Side.E)))
        fromRoad.settlement(1, v[1]).assertRejected(RejectReason.INVALID_PLACE, GameCommand.BuildRoad(0, e[1]))
        // El camino de un rival en el mismo vértice no molesta.
        val outside = rich.board.edgesAt(v[1]).first { it !in e }
        fromRoad.road(1, outside).play(GameCommand.BuildRoad(0, e[1]))
    }

    @Test
    fun `M21 un camino cortado se puede seguir desde el otro lado`() {
        val state = midGame().give(0, cards(wood = 1, brick = 1)).road(0, e[0], e[1]).settlement(1, v[1])
        assertEquals(0, state.play(GameCommand.BuildRoad(0, e[2])).roads[e[2]])
    }

    @Test
    fun `M22 un poblado necesita camino propio y distancia`() {
        val state = midGame().road(0, e[0], e[1]).give(0, Rules.SETTLEMENT_COST)
        assertEquals(Building(0), state.play(GameCommand.BuildSettlement(0, v[2])).buildings[v[2]])

        state.assertRejected(RejectReason.INVALID_PLACE, GameCommand.BuildSettlement(0, v[4]))
        state.road(1, e[3]).assertRejected(RejectReason.INVALID_PLACE, GameCommand.BuildSettlement(0, v[4]))
        for (owner in 0..1) {
            state.settlement(owner, v[3]).assertRejected(RejectReason.INVALID_PLACE, GameCommand.BuildSettlement(0, v[2]))
            state.city(owner, v[3]).assertRejected(RejectReason.INVALID_PLACE, GameCommand.BuildSettlement(0, v[2]))
        }
        state.settlement(1, v[2]).assertRejected(RejectReason.INVALID_PLACE, GameCommand.BuildSettlement(0, v[2]))
    }

    @Test
    fun `M23 las piezas tienen limite y el poblado vuelve a la reserva`() {
        val board = midGame().board
        val far = board.vertices.filter { it !in v && board.neighborsOf(it).none { n -> n in v } }
        val rich = midGame().road(0, e[0], e[1]).give(0, cards(4, 4, 4, 4, 4))

        val five = rich.settlement(0, *far.take(5).toTypedArray())
        five.assertRejected(RejectReason.NO_PIECES_LEFT, GameCommand.BuildSettlement(0, v[2]))
        val upgraded = five.play(GameCommand.BuildCity(0, far[0]))
        assertEquals(1, upgraded.settlementsLeft(0))
        assertEquals(3, upgraded.citiesLeft(0))
        assertEquals(0, upgraded.play(GameCommand.BuildSettlement(0, v[2])).settlementsLeft(0))

        rich.city(0, *far.take(4).toTypedArray()).settlement(0, far[4])
            .assertRejected(RejectReason.NO_PIECES_LEFT, GameCommand.BuildCity(0, far[4]))

        val roads = board.path(v[0], 15)
        val next = rich.copy(roads = emptyMap()).road(0, roads)
        assertEquals(0, next.roadsLeft(0))
        next.assertRejected(RejectReason.NO_PIECES_LEFT, GameCommand.BuildRoad(0, next.roadSpots(0).first()))
    }

    @Test
    fun `M23 la ciudad solo reemplaza un poblado propio`() {
        val rich = midGame().give(0, Rules.CITY_COST)
        val build = GameCommand.BuildCity(0, v[0])
        rich.assertRejected(RejectReason.INVALID_PLACE, build)
        rich.settlement(1, v[0]).assertRejected(RejectReason.INVALID_PLACE, build)
        rich.city(0, v[0]).assertRejected(RejectReason.INVALID_PLACE, build)
        assertEquals(2, rich.settlement(0, v[0]).play(build).visiblePoints(0))
    }
}
