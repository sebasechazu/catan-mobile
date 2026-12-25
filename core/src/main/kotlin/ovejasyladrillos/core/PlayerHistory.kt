package ovejasyladrillos.core

import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

/** Lo que hizo un jugador en una partida, hasta ahora. */
@Serializable
public data class PlayerStats(
    /** Cartas robadas con el ladrón. No cuentan el Monopolio ni el comercio forzado. */
    val stolen: Int = 0,
    /** Intercambios con otros jugadores, propios o aceptados. */
    val trades: Int = 0,
    val bankTrades: Int = 0,
    /** Veces que consiguió la Gran Ruta Comercial. Cuenta de nuevo si la pierde y la recupera. */
    val longestRoads: Int = 0,
    /** Veces que consiguió el Gran Ejército. */
    val largestArmies: Int = 0,
    val cities: Int = 0,
    /** Lo que cobró de los terrenos. */
    val produced: ResourceCounts = ResourceCounts.NONE,
)

/** Suma lo que pasó en una jugada. Hay uno por jugador: los neutrales de Duelo en la isla no llevan cuenta. */
public fun List<PlayerStats>.after(events: List<GameEvent>): List<PlayerStats> {
    val next = toMutableList()
    fun count(player: Int?, change: PlayerStats.() -> PlayerStats) {
        if (player != null && player in next.indices) next[player] = next[player].change()
    }
    for (event in events) when (event) {
        is GameEvent.CardStolen -> count(event.thief) { copy(stolen = stolen + 1) }
        is GameEvent.TradeCompleted -> for (player in listOf(event.active, event.rival)) count(player) { copy(trades = trades + 1) }
        is GameEvent.BankTraded -> count(event.player) { copy(bankTrades = bankTrades + 1) }
        is GameEvent.LongestRoadChanged -> count(event.to) { copy(longestRoads = longestRoads + 1) }
        is GameEvent.LargestArmyChanged -> count(event.to) { copy(largestArmies = largestArmies + 1) }
        is GameEvent.CityBuilt -> count(event.player) { copy(cities = cities + 1) }
        is GameEvent.ResourcesProduced -> for ((player, cards) in event.gains) count(player) { copy(produced = produced + cards) }
        else -> Unit
    }
    return next
}

/** Una partida terminada, como le fue a una persona. */
@Serializable
public data class FinishedGame(
    /** El de la partida guardada: sirve para no contarla dos veces. */
    val id: String,
    val playerCount: Int,
    val won: Boolean,
    /** Con las cartas ocultas. */
    val points: Int,
    /** Cartas de Punto de Victoria que tenía al terminar. */
    val victoryCards: Int,
    val stats: PlayerStats,
    /** Si se jugó en el servidor, con otras personas. */
    val online: Boolean = false,
) {
    public companion object {
        /** Cómo le fue a [player]. Falta si la partida no terminó o si la compu juega en su lugar: ahí no cuenta. */
        public fun of(id: String, state: GameState, player: Int, stats: PlayerStats, online: Boolean): FinishedGame? {
            if (state.winner == null || state.players[player].isReplaced) return null
            return FinishedGame(
                id = id,
                playerCount = state.playerCount,
                won = state.winner == player,
                points = state.totalPoints(player),
                victoryCards = state.players[player].allDevCards.count { it == DevCard.VICTORY_POINT },
                stats = stats,
                online = online,
            )
        }
    }
}

/** Las partidas que terminó una persona, de la más vieja a la más nueva. */
@Serializable
public data class PlayerHistory(val games: List<FinishedGame> = emptyList()) {
    public val wins: Int
        get() = games.count { it.won }

    public val bestPoints: Int
        get() = games.maxOfOrNull { it.points } ?: 0

    /** La suma de todas las partidas. */
    public val totals: PlayerStats
        get() = games.fold(PlayerStats()) { sum, game ->
            PlayerStats(
                stolen = sum.stolen + game.stats.stolen,
                trades = sum.trades + game.stats.trades,
                bankTrades = sum.bankTrades + game.stats.bankTrades,
                longestRoads = sum.longestRoads + game.stats.longestRoads,
                largestArmies = sum.largestArmies + game.stats.largestArmies,
                cities = sum.cities + game.stats.cities,
                produced = sum.produced + game.stats.produced,
            )
        }

    /** Con [game] al final, salvo que ya esté. */
    public operator fun plus(game: FinishedGame): PlayerHistory = this + PlayerHistory(listOf(game))

    /** Con las de [other] al final, sin repetir ninguna. */
    public operator fun plus(other: PlayerHistory): PlayerHistory = PlayerHistory((games + other.games).distinctBy { it.id })

    public fun toJson(): String = json.encodeToString(this)

    public companion object {
        private val json = Json {
            encodeDefaults = true
            ignoreUnknownKeys = true
        }

        public fun fromJson(text: String): PlayerHistory = json.decodeFromString(text)
    }
}
