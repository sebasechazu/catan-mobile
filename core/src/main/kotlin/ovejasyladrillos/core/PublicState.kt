package ovejasyladrillos.core

/** Lo que está a la vista de todos sobre la mesa. */
public interface PublicState {
    public val config: GameConfig
    public val playerCount: Int
    public val board: Board
    public val robber: Hex
    public val buildings: Map<VertexId, Building>
    public val roads: Map<EdgeId, Int>
    public val phase: Phase
    public val longestRoadHolder: Int?
    public val largestArmyHolder: Int?

    /** Si el ladrón ya actúa, según [GameConfig.delayedRobber]. */
    public val robberActive: Boolean

    /** De a dos se juega a Duelo en la isla. */
    public val isDuel: Boolean
        get() = playerCount == 2

    /** Los dueños de piezas que no juega nadie. Vienen después de los jugadores y solo existen en Duelo en la isla. */
    public val neutrals: IntRange
        get() = if (isDuel) playerCount until playerCount + Rules.NEUTRAL_STARTS.size else IntRange.EMPTY

    /** Quien tiene piezas en el tablero: los jugadores y los [neutrals]. */
    public val owners: IntRange
        get() = 0 until playerCount + neutrals.count()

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

    /** Si el ladrón amigable cuida a [owner]. A los neutrales no los cuida. */
    public fun isProtectedFromRobber(owner: Int): Boolean =
        config.friendlyRobber && owner < playerCount && visiblePoints(owner) <= Rules.FRIENDLY_ROBBER_POINTS

    /** Duelo en la isla: las fichas que paga [player] por una acción. Quien va ganando paga más. */
    public fun tokenActionCost(player: Int): Int =
        if (visiblePoints(player) > visiblePoints(1 - player)) 2 else 1
}
