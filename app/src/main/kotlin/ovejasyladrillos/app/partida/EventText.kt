package ovejasyladrillos.app.partida

import ovejasyladrillos.core.DevCard
import ovejasyladrillos.core.GameEvent
import ovejasyladrillos.core.Resource
import ovejasyladrillos.core.ResourceCounts
import ovejasyladrillos.core.TradeCloseReason

/** Un renglón de lo que fue pasando. [player] da el color. */
data class LogLine(val player: Int?, val text: String)

val Resource.label: String
    get() = when (this) {
        Resource.WOOD -> "madera"
        Resource.BRICK -> "arcilla"
        Resource.WOOL -> "lana"
        Resource.GRAIN -> "cereal"
        Resource.ORE -> "mineral"
    }

val DevCard.label: String
    get() = when (this) {
        DevCard.KNIGHT -> "Caballero"
        DevCard.ROAD_BUILDING -> "Construcción de carreteras"
        DevCard.YEAR_OF_PLENTY -> "Abundancia"
        DevCard.MONOPOLY -> "Monopolio"
        DevCard.VICTORY_POINT -> "Punto de victoria"
    }

fun ResourceCounts.describe(): String =
    Resource.entries.filter { this[it] > 0 }.joinToString(", ") { "${this[it]} ${it.label}" }

private val Int.tokens: String
    get() = if (this == 1) "1 ficha" else "$this fichas"

private val Resource?.oneCard: String
    get() = if (this == null) "una carta" else "1 $label"

/** El evento contado para [human], sin nada que no pueda saber. [active] es el dueño del turno en que pasó. */
fun GameEvent.describe(names: List<String>, human: Int, active: Int): LogLine? {
    fun line(player: Int, you: String, other: String) =
        LogLine(player, if (player == human) you else "${names[player]} $other")

    // Los neutrales de Duelo en la isla van después de los jugadores y no tienen nombre.
    fun holder(owner: Int, prize: String) =
        if (owner in names.indices) line(owner, "Tenés $prize", "tiene $prize") else LogLine(owner, "Un neutral tiene $prize")

    return when (this) {
        is GameEvent.TurnStarted -> line(player, "Es tu turno", "empieza su turno")
        is GameEvent.DiceRolled -> line(player, "Sacaste ${roll.sum}", "sacó ${roll.sum}")
        is GameEvent.ResourcesProduced -> when {
            gains.isNotEmpty() -> LogLine(
                null,
                gains.entries.joinToString(". ") { (player, cards) ->
                    if (player == human) "Cobraste ${cards.describe()}" else "${names[player]} cobró ${cards.describe()}"
                },
            )
            unpaid.isNotEmpty() -> LogLine(null, "La banca no tiene ${unpaid.joinToString(" ni ") { it.label }} para todos")
            else -> LogLine(null, "Nadie cobró")
        }
        is GameEvent.DiscardRequired -> LogLine(null, "Tienen que descartar: ${pending.keys.joinToString(", ") { names[it] }}")
        is GameEvent.CardsDiscarded -> line(player, "Descartaste ${cards.describe()}", "descartó ${cards.total} cartas")
        is GameEvent.RobberMoved -> line(player, "Moviste al ladrón", "movió al ladrón")
        is GameEvent.CardStolen -> when (human) {
            thief -> LogLine(thief, "Le robaste ${resource.oneCard} a ${names[victim]}")
            victim -> LogLine(thief, "${names[thief]} te robó ${resource.oneCard}")
            else -> LogLine(thief, "${names[thief]} le robó una carta a ${names[victim]}")
        }
        is GameEvent.SettlementBuilt -> line(player, "Pusiste un poblado", "puso un poblado")
        is GameEvent.CityBuilt -> line(player, "Hiciste una ciudad", "hizo una ciudad")
        is GameEvent.RoadBuilt -> line(player, "Pusiste un camino", "puso un camino")
        is GameEvent.DevCardBought ->
            line(player, "Compraste una carta: ${card?.label}", "compró una carta de desarrollo")
        is GameEvent.DevCardPlayed -> line(player, "Jugaste ${card.label}", "jugó ${card.label}")
        is GameEvent.YearOfPlentyTaken -> line(player, "Tomaste ${cards.describe()}", "tomó ${cards.describe()}")
        is GameEvent.MonopolyTaken -> {
            val total = taken.values.sum()
            line(player, "Te llevaste $total ${resource.label}", "se llevó $total ${resource.label}")
        }
        is GameEvent.BankTraded -> line(
            player,
            "Cambiaste ${gave.describe()} por ${got.describe()} con la banca",
            "cambió ${gave.describe()} por ${got.describe()} con la banca",
        )
        is GameEvent.TradeCompleted -> {
            val gives = terms.activeGives.describe()
            val gets = terms.activeGets.describe()
            line(
                this.active,
                "Le diste $gives a ${names[rival]} por $gets",
                if (rival == human) "te dio $gives por $gets" else "le dio $gives a ${names[rival]} por $gets",
            )
        }
        is GameEvent.TradeOffered -> line(
            active,
            "Ofreciste ${terms.activeGives.describe()} por ${terms.activeGets.describe()}",
            "ofrece ${terms.activeGives.describe()} por ${terms.activeGets.describe()}",
        )
        is GameEvent.TradeClosed -> when (reason) {
            TradeCloseReason.ALL_REJECTED -> LogLine(null, "Nadie aceptó el cambio")
            TradeCloseReason.NOT_ENOUGH_CARDS -> LogLine(null, "El cambio se canceló: ya no alcanzan las cartas")
            TradeCloseReason.WITHDRAWN, TradeCloseReason.REPLACED, TradeCloseReason.TURN_ENDED -> null
        }
        is GameEvent.TradeCountered -> line(by, "Hiciste una contraoferta", "hizo una contraoferta")
        is GameEvent.TradeRejected ->
            if (by != human && (human == active || human == rival)) line(by, "", "no quiso el cambio") else null
        is GameEvent.LongestRoadChanged ->
            to?.let { holder(it, "la Gran Ruta") } ?: LogLine(null, "Nadie tiene la Gran Ruta")
        is GameEvent.LargestArmyChanged ->
            to?.let { holder(it, "el Gran Ejército") } ?: LogLine(null, "Nadie tiene el Gran Ejército")
        is GameEvent.SevenIgnored -> LogLine(null, "El ladrón todavía no actúa")
        is GameEvent.RobberActivated -> LogLine(null, "Todos tienen 3 puntos: el ladrón ya actúa")
        is GameEvent.RollRepeated -> line(player, "Repetiste el ${roll.sum}: se tira de nuevo", "repitió el ${roll.sum}: tira de nuevo")
        is GameEvent.NeutralSettlementPlaced -> line(player, "Le pusiste un poblado a un neutral", "le puso un poblado a un neutral")
        is GameEvent.NeutralRoadPlaced -> line(player, "Le pusiste un camino a un neutral", "le puso un camino a un neutral")
        is GameEvent.TokensGained -> line(player, "Ganaste ${count.tokens}", "ganó ${count.tokens}")
        is GameEvent.TokensPaid -> line(player, "Pagaste ${count.tokens}", "pagó ${count.tokens}")
        // De a dos, los dos participan y saben qué cartas son. Sin cartas, es lo que ve un espectador.
        is GameEvent.ForcedTradeTaken -> cards?.describe()?.ifEmpty { "0 cartas" }.let { what ->
            if (what == null) line(player, "", "le sacó cartas a ${names[rival]}")
            else line(player, "Le sacaste $what a ${names[rival]}", "te sacó $what")
        }
        is GameEvent.ForcedTradeGiven -> cards?.describe().let { what ->
            if (what == null) line(player, "", "le dio cartas a ${names[rival]}")
            else line(player, "Le diste $what a ${names[rival]}", "te dio $what")
        }
        is GameEvent.KnightDiscarded -> line(player, "Descartaste un Caballero", "descartó un Caballero")
        is GameEvent.TurnExpired -> line(player, "Se te terminó el tiempo", "se quedó sin tiempo")
        is GameEvent.PlayerReplaced ->
            LogLine(player, if (abandoned) "${names[player]} abandonó: sigue la compu" else "${names[player]} no volvió: sigue la compu")
        is GameEvent.CardLost -> line(player, "Perdiste 1 ${resource.label}", "perdió 1 ${resource.label}")
        is GameEvent.GameWon -> line(winner, "¡Ganaste la partida!", "ganó la partida")
    }
}
