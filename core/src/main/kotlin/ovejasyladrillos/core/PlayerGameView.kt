package ovejasyladrillos.core

import kotlinx.serialization.Serializable

/** Lo que se sabe de cualquier jugador: cuántas cartas tiene, pero no cuáles. */
@Serializable
public data class PublicPlayer(
    val id: String,
    val handSize: Int,
    val devCardCount: Int,
    val playedKnights: Int,
)

/**
 * La partida como la ve [player]: sus cartas y lo que está sobre la mesa. No trae las manos ajenas,
 * las cartas de desarrollo ajenas, ni el orden de los mazos. Es lo único que recibe la compu.
 */
@Serializable
public data class PlayerGameView(
    val stateVersion: Long,
    val config: GameConfig,
    val player: Int,
    val hand: ResourceCounts,
    val devCards: List<DevCard>,
    val newDevCards: List<DevCard>,
    val players: List<PublicPlayer>,
    val bank: ResourceCounts,
    val devCardsLeft: Int,
    val usedProgressCards: List<DevCard>,
    override val board: Board,
    override val robber: Hex,
    override val buildings: Map<VertexId, Building>,
    override val roads: Map<EdgeId, Int>,
    override val phase: Phase,
    val activePlayer: Int,
    val turnId: Int,
    val hasRolled: Boolean,
    val hasPlayedDevCard: Boolean,
    override val longestRoadHolder: Int?,
    override val largestArmyHolder: Int?,
    /** El activo ve todos los hilos; los demás, solo el suyo. */
    val tradeOffer: TradeOffer?,
    val offersThisTurn: List<TradeTerms>,
) : PublicState {
    /** Los puntos propios, con las cartas de Punto de victoria. */
    public val totalPoints: Int
        get() = visiblePoints(player) + (devCards + newDevCards).count { it == DevCard.VICTORY_POINT }
}

public fun GameState.viewFor(player: Int): PlayerGameView {
    val own = players[player]
    val offer = tradeOffer?.let { offer ->
        val threads = if (player == activePlayer) offer.threads else offer.threads.filterKeys { it == player }
        if (threads.isEmpty()) null else offer.copy(threads = threads)
    }
    return PlayerGameView(
        stateVersion = stateVersion,
        config = config,
        player = player,
        hand = own.hand,
        devCards = own.devCards,
        newDevCards = own.newDevCards,
        players = players.map { PublicPlayer(it.id, it.hand.total.toInt(), it.allDevCards.size, it.playedKnights) },
        bank = bank,
        devCardsLeft = devDeck.size,
        usedProgressCards = usedProgressCards,
        board = board,
        robber = robber,
        buildings = buildings,
        roads = roads,
        phase = phase,
        activePlayer = activePlayer,
        turnId = turnId,
        hasRolled = hasRolled,
        hasPlayedDevCard = hasPlayedDevCard,
        longestRoadHolder = longestRoadHolder,
        largestArmyHolder = largestArmyHolder,
        tradeOffer = offer,
        offersThisTurn = offersThisTurn,
    )
}
