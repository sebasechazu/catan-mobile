package ovejasyladrillos.core

import kotlinx.serialization.Serializable

/** Lo que se sabe de cualquier jugador: cuántas cartas tiene, pero no cuáles. */
@Serializable
public data class PublicPlayer(
    val id: String,
    val handSize: Int,
    val devCardCount: Int,
    val playedKnights: Int,
    val tokens: Int,
    /** La compu juega en su lugar. */
    val isReplaced: Boolean = false,
)

/**
 * La partida como la ve [player]: sus cartas y lo que está sobre la mesa. No trae las manos ajenas,
 * las cartas de desarrollo ajenas, ni el orden de los mazos. Es lo único que recibe la compu.
 */
@Serializable
public data class PlayerGameView(
    val stateVersion: Long,
    override val config: GameConfig,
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
    val firstRoll: Int?,
    val hasPlayedDevCard: Boolean,
    val hasUsedTokens: Boolean,
    val hasDiscardedKnight: Boolean,
    override val robberActive: Boolean,
    override val longestRoadHolder: Int?,
    override val largestArmyHolder: Int?,
    /** El activo ve todos los hilos; los demás, solo el suyo. */
    val tradeOffer: TradeOffer?,
    /** Solo las propias: lo que se le ofreció a otro no se ve. */
    val offersThisTurn: List<TradeTerms>,
) : PublicState {
    override val playerCount: Int
        get() = players.size

    /** Lo reemplazó la compu: mira la partida sin ver las cartas de nadie. */
    public val isWatching: Boolean
        get() = players[player].isReplaced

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
        players = players.map {
            PublicPlayer(it.id, it.hand.total.toInt(), it.allDevCards.size, it.playedKnights, it.tokens, it.isReplaced)
        },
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
        firstRoll = firstRoll,
        hasPlayedDevCard = hasPlayedDevCard,
        hasUsedTokens = hasUsedTokens,
        hasDiscardedKnight = hasDiscardedKnight,
        robberActive = robberActive,
        longestRoadHolder = longestRoadHolder,
        largestArmyHolder = largestArmyHolder,
        tradeOffer = offer,
        offersThisTurn = if (player == activePlayer) offersThisTurn else emptyList(),
    )
}

/** Lo que ve un espectador: solo lo público. Mira desde el lugar de [player], que ya no es suyo. */
public fun GameState.spectatorViewFrom(player: Int): PlayerGameView = viewFor(player).copy(
    hand = ResourceCounts.NONE,
    devCards = emptyList(),
    newDevCards = emptyList(),
    tradeOffer = null,
    offersThisTurn = emptyList(),
)

/** El rechazo que corresponde si a [PlayerGameView.player] le piden cartas que no tiene: no hay nada que pueda aceptar. */
public fun PlayerGameView.refusal(): GameCommand? {
    val offer = tradeOffer?.takeIf { activePlayer != player } ?: return null
    val thread = offer.threads[player]?.takeIf { !it.waitingForActive } ?: return null
    return if (hand.covers(thread.terms.activeGets)) null else GameCommand.RejectTrade(player, offer.id, player)
}
