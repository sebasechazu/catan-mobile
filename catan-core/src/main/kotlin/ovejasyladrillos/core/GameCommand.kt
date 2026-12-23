package ovejasyladrillos.core

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/** Lo que un jugador le pide al motor. [player] es la posición en el orden de juego. */
@Serializable
public sealed interface GameCommand {
    public val player: Int

    @Serializable
    @SerialName("rollDice")
    public data class RollDice(override val player: Int) : GameCommand

    @Serializable
    @SerialName("endTurn")
    public data class EndTurn(override val player: Int) : GameCommand

    /** También pone los poblados de la colocación inicial. */
    @Serializable
    @SerialName("buildSettlement")
    public data class BuildSettlement(override val player: Int, val vertex: VertexId) : GameCommand

    /** También pone los caminos de la colocación inicial y los gratis de Construcción de carreteras. */
    @Serializable
    @SerialName("buildRoad")
    public data class BuildRoad(override val player: Int, val edge: EdgeId) : GameCommand

    @Serializable
    @SerialName("buildCity")
    public data class BuildCity(override val player: Int, val vertex: VertexId) : GameCommand

    @Serializable
    @SerialName("buyDevCard")
    public data class BuyDevCard(override val player: Int) : GameCommand

    @Serializable
    @SerialName("discard")
    public data class Discard(override val player: Int, val cards: ResourceCounts) : GameCommand

    /** [victim] solo puede faltar si ningún rival pegado a [hex] tiene cartas. */
    @Serializable
    @SerialName("moveRobber")
    public data class MoveRobber(override val player: Int, val hex: Hex, val victim: Int? = null) : GameCommand

    @Serializable
    @SerialName("playKnight")
    public data class PlayKnight(override val player: Int) : GameCommand

    @Serializable
    @SerialName("playRoadBuilding")
    public data class PlayRoadBuilding(override val player: Int) : GameCommand

    @Serializable
    @SerialName("playYearOfPlenty")
    public data class PlayYearOfPlenty(override val player: Int, val cards: ResourceCounts) : GameCommand

    @Serializable
    @SerialName("playMonopoly")
    public data class PlayMonopoly(override val player: Int, val resource: Resource) : GameCommand

    /** Entrega [rate] cartas de [give] por una de [get]. */
    @Serializable
    @SerialName("tradeWithBank")
    public data class TradeWithBank(
        override val player: Int,
        val give: Resource,
        val rate: Int,
        val get: Resource,
    ) : GameCommand

    /** Oferta del jugador activo a los rivales de [to]. Reemplaza a la que estuviera abierta. */
    @Serializable
    @SerialName("offerTrade")
    public data class OfferTrade(
        override val player: Int,
        val give: ResourceCounts,
        val get: ResourceCounts,
        val to: Set<Int>,
    ) : GameCommand

    /** Acepta lo último que se propuso en el hilo de [rival]. */
    @Serializable
    @SerialName("acceptTrade")
    public data class AcceptTrade(override val player: Int, val offerId: Int, val rival: Int) : GameCommand

    @Serializable
    @SerialName("rejectTrade")
    public data class RejectTrade(override val player: Int, val offerId: Int, val rival: Int) : GameCommand

    /** Contraoferta en el hilo de [rival]. [give] y [get] son lo que da y recibe [player]. */
    @Serializable
    @SerialName("counterTrade")
    public data class CounterTrade(
        override val player: Int,
        val offerId: Int,
        val rival: Int,
        val give: ResourceCounts,
        val get: ResourceCounts,
    ) : GameCommand

    @Serializable
    @SerialName("withdrawTrade")
    public data class WithdrawTrade(override val player: Int, val offerId: Int) : GameCommand
}
