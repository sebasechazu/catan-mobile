package ovejasyladrillos.core

/**
 * Lo que [viewer] puede saber de lo que pasó en una jugada, o lo que ve un espectador si es nulo.
 * [active] es el dueño del turno en que se hizo.
 */
public fun List<GameEvent>.visibleTo(viewer: Int?, active: Int): List<GameEvent> =
    mapNotNull { it.visibleTo(viewer, active) }

// Sin `else`: un evento nuevo no compila hasta decidir quién lo ve.
private fun GameEvent.visibleTo(viewer: Int?, active: Int): GameEvent? = when (this) {
    is GameEvent.CardStolen -> if (viewer == thief || viewer == victim) this else copy(resource = null)
    is GameEvent.DevCardBought -> if (viewer == player) this else copy(card = null)
    is GameEvent.ForcedTradeTaken -> if (viewer == player || viewer == rival) this else copy(cards = null)
    is GameEvent.ForcedTradeGiven -> if (viewer == player || viewer == rival) this else copy(cards = null)

    // Una negociación la ven los dos que participan, igual que en PlayerGameView.
    is GameEvent.TradeOffered -> when (viewer) {
        active -> this
        in to -> copy(to = setOf(viewer!!))
        else -> null
    }
    is GameEvent.TradeCountered -> takeIf { viewer == active || viewer == rival }
    is GameEvent.TradeRejected -> takeIf { viewer == active || viewer == rival }

    is GameEvent.TurnStarted,
    is GameEvent.DiceRolled,
    is GameEvent.ResourcesProduced,
    is GameEvent.DiscardRequired,
    is GameEvent.CardsDiscarded,
    is GameEvent.RobberMoved,
    is GameEvent.SettlementBuilt,
    is GameEvent.CityBuilt,
    is GameEvent.RoadBuilt,
    is GameEvent.DevCardPlayed,
    is GameEvent.YearOfPlentyTaken,
    is GameEvent.MonopolyTaken,
    is GameEvent.BankTraded,
    is GameEvent.TradeCompleted,
    is GameEvent.TradeClosed,
    is GameEvent.LongestRoadChanged,
    is GameEvent.LargestArmyChanged,
    is GameEvent.SevenIgnored,
    GameEvent.RobberActivated,
    is GameEvent.RollRepeated,
    is GameEvent.NeutralSettlementPlaced,
    is GameEvent.NeutralRoadPlaced,
    is GameEvent.TokensGained,
    is GameEvent.TokensPaid,
    is GameEvent.KnightDiscarded,
    is GameEvent.TurnExpired,
    is GameEvent.PlayerReplaced,
    is GameEvent.CardLost,
    is GameEvent.GameWon,
    -> this
}
