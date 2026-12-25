package ovejasyladrillos.core

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/**
 * Lo que pasó al aplicar un comando, en orden. Alimenta animaciones, sonidos y estadísticas.
 *
 * Tiene información oculta ([CardStolen.resource], [DevCardBought.card] y las cartas de un comercio forzado). El motor
 * la da siempre; en lo que devuelve [visibleTo] falta para quien no la puede saber.
 */
@Serializable
public sealed interface GameEvent {
    @Serializable
    @SerialName("turnStarted")
    public data class TurnStarted(val player: Int, val turnId: Int) : GameEvent

    @Serializable
    @SerialName("diceRolled")
    public data class DiceRolled(val player: Int, val roll: DiceRoll) : GameEvent

    /**
     * [sources] dice de dónde salió cada carta: suman lo mismo que [gains]. Están todos los hexágonos que
     * producían, también los que no le dieron nada a nadie. [unpaid] son los recursos que nadie cobró porque la
     * banca no alcanzaba.
     */
    @Serializable
    @SerialName("resourcesProduced")
    public data class ResourcesProduced(
        val gains: Map<Int, ResourceCounts>,
        val unpaid: Set<Resource> = emptySet(),
        val sources: List<HexProduction> = emptyList(),
    ) : GameEvent

    @Serializable
    @SerialName("discardRequired")
    public data class DiscardRequired(val pending: Map<Int, Int>) : GameEvent

    @Serializable
    @SerialName("cardsDiscarded")
    public data class CardsDiscarded(val player: Int, val cards: ResourceCounts) : GameEvent

    @Serializable
    @SerialName("robberMoved")
    public data class RobberMoved(val player: Int, val from: Hex, val to: Hex) : GameEvent

    @Serializable
    @SerialName("cardStolen")
    public data class CardStolen(val thief: Int, val victim: Int, val resource: Resource?) : GameEvent

    @Serializable
    @SerialName("settlementBuilt")
    public data class SettlementBuilt(val player: Int, val vertex: VertexId) : GameEvent

    @Serializable
    @SerialName("cityBuilt")
    public data class CityBuilt(val player: Int, val vertex: VertexId) : GameEvent

    @Serializable
    @SerialName("roadBuilt")
    public data class RoadBuilt(val player: Int, val edge: EdgeId) : GameEvent

    @Serializable
    @SerialName("devCardBought")
    public data class DevCardBought(val player: Int, val card: DevCard?) : GameEvent

    @Serializable
    @SerialName("devCardPlayed")
    public data class DevCardPlayed(val player: Int, val card: DevCard) : GameEvent

    @Serializable
    @SerialName("yearOfPlentyTaken")
    public data class YearOfPlentyTaken(val player: Int, val cards: ResourceCounts) : GameEvent

    @Serializable
    @SerialName("monopolyTaken")
    public data class MonopolyTaken(val player: Int, val resource: Resource, val taken: Map<Int, Int>) : GameEvent

    @Serializable
    @SerialName("bankTraded")
    public data class BankTraded(val player: Int, val gave: ResourceCounts, val got: ResourceCounts) : GameEvent

    @Serializable
    @SerialName("tradeOffered")
    public data class TradeOffered(val offerId: Int, val terms: TradeTerms, val to: Set<Int>) : GameEvent

    @Serializable
    @SerialName("tradeCountered")
    public data class TradeCountered(
        val offerId: Int,
        val by: Int,
        val rival: Int,
        val terms: TradeTerms,
    ) : GameEvent

    @Serializable
    @SerialName("tradeRejected")
    public data class TradeRejected(val offerId: Int, val by: Int, val rival: Int) : GameEvent

    @Serializable
    @SerialName("tradeCompleted")
    public data class TradeCompleted(
        val offerId: Int,
        val active: Int,
        val rival: Int,
        val terms: TradeTerms,
    ) : GameEvent

    @Serializable
    @SerialName("tradeClosed")
    public data class TradeClosed(val offerId: Int, val reason: TradeCloseReason) : GameEvent

    @Serializable
    @SerialName("longestRoadChanged")
    public data class LongestRoadChanged(val from: Int?, val to: Int?) : GameEvent

    @Serializable
    @SerialName("largestArmyChanged")
    public data class LargestArmyChanged(val from: Int?, val to: Int?) : GameEvent

    /** Salió un 7, pero con "sin ladrón al principio" todavía no pasa nada. */
    @Serializable
    @SerialName("sevenIgnored")
    public data class SevenIgnored(val player: Int) : GameEvent

    /** Todos llegaron a 3 puntos visibles: el ladrón actúa desde ahora. */
    @Serializable
    @SerialName("robberActivated")
    public data object RobberActivated : GameEvent

    /** Duelo en la isla: la segunda tirada repitió a la primera, así que no produce y se tira de nuevo. */
    @Serializable
    @SerialName("rollRepeated")
    public data class RollRepeated(val player: Int, val roll: DiceRoll) : GameEvent

    @Serializable
    @SerialName("neutralSettlementPlaced")
    public data class NeutralSettlementPlaced(val player: Int, val neutral: Int, val vertex: VertexId) : GameEvent

    @Serializable
    @SerialName("neutralRoadPlaced")
    public data class NeutralRoadPlaced(val player: Int, val neutral: Int, val edge: EdgeId) : GameEvent

    @Serializable
    @SerialName("tokensGained")
    public data class TokensGained(val player: Int, val count: Int) : GameEvent

    @Serializable
    @SerialName("tokensPaid")
    public data class TokensPaid(val player: Int, val count: Int) : GameEvent

    /** Lo que [player] le sacó a [rival] en un comercio forzado. */
    @Serializable
    @SerialName("forcedTradeTaken")
    public data class ForcedTradeTaken(val player: Int, val rival: Int, val cards: ResourceCounts?) : GameEvent

    /** Lo que [player] le dio a cambio. */
    @Serializable
    @SerialName("forcedTradeGiven")
    public data class ForcedTradeGiven(val player: Int, val rival: Int, val cards: ResourceCounts?) : GameEvent

    @Serializable
    @SerialName("knightDiscarded")
    public data class KnightDiscarded(val player: Int) : GameEvent

    /** Se le venció el tiempo: lo que sigue lo hace la compu en su lugar. */
    @Serializable
    @SerialName("turnExpired")
    public data class TurnExpired(val player: Int) : GameEvent

    /** La compu juega en su lugar hasta el final. [abandoned] dice si se fue a propósito o si dejó vencer sus turnos. */
    @Serializable
    @SerialName("playerReplaced")
    public data class PlayerReplaced(val player: Int, val abandoned: Boolean) : GameEvent

    /** La carta que vuelve a la banca por dejar vencer el turno. */
    @Serializable
    @SerialName("cardLost")
    public data class CardLost(val player: Int, val resource: Resource) : GameEvent

    @Serializable
    @SerialName("gameWon")
    public data class GameWon(val winner: Int) : GameEvent
}

@Serializable
public enum class TradeCloseReason { WITHDRAWN, REPLACED, ALL_REJECTED, TURN_ENDED, NOT_ENOUGH_CARDS }

/** Lo que le dio el hexágono [hex] a cada jugador en un cobro. */
@Serializable
public data class HexProduction(val hex: Hex, val gains: Map<Int, ResourceCounts>)
