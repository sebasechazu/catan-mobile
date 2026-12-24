package ovejasyladrillos.core

/** Lo que está a la vista de todos sobre la mesa. */
public interface PublicState {
    public val board: Board
    public val robber: Hex
    public val buildings: Map<VertexId, Building>
    public val roads: Map<EdgeId, Int>
    public val phase: Phase
    public val longestRoadHolder: Int?
    public val largestArmyHolder: Int?

    public val winner: Int?
        get() = (phase as? Phase.GameOver)?.winner

    public fun settlementsLeft(player: Int): Int =
        Rules.SETTLEMENTS - buildings.values.count { it.owner == player && !it.isCity }

    public fun citiesLeft(player: Int): Int =
        Rules.CITIES - buildings.values.count { it.owner == player && it.isCity }

    public fun roadsLeft(player: Int): Int = Rules.ROADS - roads.values.count { it == player }

    /** Puntos que ven todos: no cuenta las cartas de Punto de victoria. */
    public fun visiblePoints(player: Int): Int {
        val fromBuildings = buildings.values.sumOf { if (it.owner != player) 0 else if (it.isCity) 2 else 1 }
        val fromRoad = if (longestRoadHolder == player) 2 else 0
        val fromArmy = if (largestArmyHolder == player) 2 else 0
        return fromBuildings + fromRoad + fromArmy
    }
}
