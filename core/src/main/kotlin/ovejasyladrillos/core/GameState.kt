package ovejasyladrillos.core

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
public enum class BoardType { RANDOM, BEGINNER }

@Serializable
public enum class DiceMode {
    /** Dos dados al azar. */
    RANDOM,

    /** Mazo con las 36 combinaciones; se vuelve a mezclar cuando quedan 5. */
    DECK,
}

@Serializable
public data class GameConfig(
    val boardType: BoardType = BoardType.RANDOM,
    val diceMode: DiceMode = DiceMode.RANDOM,
    /** El ladrón no se pone al lado de quien tiene 2 puntos visibles o menos, ni le roba. */
    val friendlyRobber: Boolean = false,
    /** El ladrón no actúa hasta que todos tienen 3 puntos visibles. */
    val delayedRobber: Boolean = false,
)

@Serializable
public enum class DevCard { KNIGHT, ROAD_BUILDING, YEAR_OF_PLENTY, MONOPOLY, VICTORY_POINT }

@Serializable
public data class DiceRoll(val first: Int, val second: Int) {
    public val sum: Int
        get() = first + second
}

/** [owner] es un jugador o, en Duelo en la isla, uno de los [PublicState.neutrals]. */
@Serializable
public data class Building(val owner: Int, val isCity: Boolean = false)

@Serializable
public data class PlayerState(
    /** Identificador de afuera del motor. Adentro, cada jugador es su posición en el orden de juego. */
    val id: String,
    val hand: ResourceCounts = ResourceCounts.NONE,
    /** Cartas de desarrollo que ya se pueden jugar. */
    val devCards: List<DevCard> = emptyList(),
    /** Compradas en este turno: se pueden jugar recién en el próximo. */
    val newDevCards: List<DevCard> = emptyList(),
    val playedKnights: Int = 0,
    /** Fichas de comercio. Solo se usan en Duelo en la isla. */
    val tokens: Int = 0,
    /** Cuántos turnos propios seguidos dejó vencer. */
    val missedTurns: Int = 0,
    /** Abandonó o dejó vencer demasiados turnos: su lugar lo juega la compu hasta el final. */
    val isReplaced: Boolean = false,
) {
    public val allDevCards: List<DevCard>
        get() = devCards + newDevCards
}

@Serializable
public sealed interface Phase {
    /** Colocación inicial: falta el poblado número [step] de la serpiente. */
    @Serializable
    @SerialName("setupSettlement")
    public data class SetupSettlement(val step: Int) : Phase

    /** Colocación inicial: falta el camino pegado a [settlement]. */
    @Serializable
    @SerialName("setupRoad")
    public data class SetupRoad(val step: Int, val settlement: VertexId) : Phase

    /** Turno normal, antes o después de tirar según [GameState.hasRolled]. */
    @Serializable
    @SerialName("turn")
    public data object Turn : Phase

    /** Salió un 7: cuántas cartas le falta descartar a cada uno. */
    @Serializable
    @SerialName("discard")
    public data class Discard(val pending: Map<Int, Int>) : Phase

    @Serializable
    @SerialName("moveRobber")
    public data object MoveRobber : Phase

    /** Quedan [remaining] caminos gratis por poner. */
    @Serializable
    @SerialName("roadBuilding")
    public data class RoadBuilding(val remaining: Int) : Phase

    /**
     * Duelo en la isla: el jugador activo tiene que ubicar una pieza de un neutral. Solo aparece si hay algún lugar.
     * Después le quedan [freeRoads] caminos de Construcción de carreteras.
     */
    @Serializable
    @SerialName("placeNeutral")
    public data class PlaceNeutral(val piece: NeutralPiece, val freeRoads: Int = 0) : Phase

    /** Duelo en la isla: ya sacó las cartas de un comercio forzado y tiene que elegir cuáles da. */
    @Serializable
    @SerialName("forcedTrade")
    public data object ForcedTrade : Phase

    @Serializable
    @SerialName("gameOver")
    public data class GameOver(val winner: Int) : Phase
}

@Serializable
public enum class NeutralPiece { ROAD, SETTLEMENT }

/** Lo que el jugador activo da y recibe en un intercambio. */
@Serializable
public data class TradeTerms(val activeGives: ResourceCounts, val activeGets: ResourceCounts)

/** Negociación entre el jugador activo y un rival. */
@Serializable
public data class TradeThread(
    val terms: TradeTerms,
    val counterOffers: Int = 0,
    val waitingForActive: Boolean = false,
)

/** La oferta abierta, con un hilo por cada rival que todavía no la rechazó. */
@Serializable
public data class TradeOffer(val id: Int, val threads: Map<Int, TradeThread>)

@Serializable
public data class GameState(
    val schemaVersion: Int = SCHEMA_VERSION,
    val rulesVersion: Int = RULES_VERSION,
    val stateVersion: Long = 0,
    override val config: GameConfig,
    override val board: Board,
    /** En orden de juego. */
    val players: List<PlayerState>,
    val bank: ResourceCounts,
    /** La próxima carta es la primera. */
    val devDeck: List<DevCard>,
    /** Cartas de Progreso ya jugadas y Caballeros descartados. Los Caballeros jugados están en cada jugador. */
    val usedProgressCards: List<DevCard> = emptyList(),
    /** Solo se usa con [DiceMode.DECK]. La próxima carta es la primera. */
    val diceDeck: List<DiceRoll> = emptyList(),
    override val robber: Hex,
    override val buildings: Map<VertexId, Building> = emptyMap(),
    override val roads: Map<EdgeId, Int> = emptyMap(),
    override val phase: Phase = Phase.SetupSettlement(0),
    val activePlayer: Int = 0,
    val turnId: Int = 0,
    /** Si ya hizo todas las tiradas del turno: en Duelo en la isla son dos. */
    val hasRolled: Boolean = false,
    /** Duelo en la isla: lo que sumó la primera tirada del turno. */
    val firstRoll: Int? = null,
    val hasPlayedDevCard: Boolean = false,
    /** Duelo en la isla: si en este turno ya pagó una acción con fichas. */
    val hasUsedTokens: Boolean = false,
    /** Duelo en la isla: si en este turno ya cambió un Caballero por fichas. */
    val hasDiscardedKnight: Boolean = false,
    /** Con [GameConfig.delayedRobber] empieza en falso. Una vez que se activa, no se apaga más. */
    override val robberActive: Boolean = true,
    override val longestRoadHolder: Int? = null,
    override val largestArmyHolder: Int? = null,
    val tradeOffer: TradeOffer? = null,
    val nextOfferId: Int = 1,
    /** Lo que ya ofreció el jugador activo en este turno. */
    val offersThisTurn: List<TradeTerms> = emptyList(),
    /** Al activo se le venció el tiempo y falta que los demás descarten: después el turno se cierra solo. */
    val turnExpired: Boolean = false,
) : PublicState {
    override val playerCount: Int
        get() = players.size

    /** Fichas de comercio que no tiene nadie. */
    public val tokensLeft: Int
        get() = Rules.TOKENS - players.sumOf { it.tokens }

    /** A quiénes les toca hacer algo. Con una oferta abierta, a los que tienen que contestarla. */
    public val waitingFor: Set<Int>
        get() = when (val phase = phase) {
            is Phase.GameOver -> emptySet()
            is Phase.Discard -> phase.pending.keys
            Phase.Turn -> tradeOffer?.threads
                ?.mapTo(LinkedHashSet()) { (rival, thread) -> if (thread.waitingForActive) activePlayer else rival }
                ?: setOf(activePlayer)
            else -> setOf(activePlayer)
        }

    public fun totalPoints(player: Int): Int =
        visiblePoints(player) + players[player].allDevCards.count { it == DevCard.VICTORY_POINT }

    public companion object {
        /** Formato del estado guardado. */
        public const val SCHEMA_VERSION: Int = 1

        /** Versión de las reglas con la que se creó la partida. */
        public const val RULES_VERSION: Int = 1

        /** Con qué [RULES_VERSION] habla la app: va en cada pedido al servidor. */
        public const val VERSION_HEADER: String = "X-Protocolo"
    }
}
