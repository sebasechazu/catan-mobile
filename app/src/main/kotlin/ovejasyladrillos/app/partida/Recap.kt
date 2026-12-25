package ovejasyladrillos.app.partida

import android.content.SharedPreferences
import ovejasyladrillos.core.GameEvent
import ovejasyladrillos.core.OnlineChange
import ovejasyladrillos.core.OnlineStep
import ovejasyladrillos.core.PlayerGameView

/** Lo que hizo [player] en un turno, contado para quien lee. */
data class RecapRow(val player: Int, val text: String)

/** Las jugadas seguidas de un mismo turno. */
private class Turn(val active: Int, val events: List<GameEvent>)

/**
 * Lo que pasó desde el último turno que jugó la persona de [view], un renglón por turno. Un turno suyo que se venció
 * también se cuenta: no estaba. Null si con [steps] no alcanza y hay más viejas, que es cuando no [isAll].
 */
internal fun recap(steps: List<OnlineStep>, view: PlayerGameView, isAll: Boolean): List<RecapRow>? {
    val me = view.player
    val turns = mutableListOf<Turn>()
    for (step in steps) {
        val events = step.events.map { it.event }
        val last = turns.lastOrNull()
        if (last?.active == step.active) turns[turns.lastIndex] = Turn(step.active, last.events + events) else turns += Turn(step.active, events)
    }
    // El que está jugando ahora no terminó.
    if (view.activePlayer == me && turns.lastOrNull()?.active == me) turns.removeAt(turns.lastIndex)
    val mine = turns.indexOfLast { it.active == me && GameEvent.TurnExpired(me) !in it.events }
    // Del primero puede faltar el principio, donde diría que se venció.
    if (mine <= 0 && !isAll) return null
    val names = view.players.map { it.id }
    return turns.drop(mine + 1).mapNotNull { turn ->
        turn.events.tell(names, me, turn.active).takeIf { it.isNotEmpty() }?.let { RecapRow(turn.active, it.joinToString(". ", postfix = ".")) }
    }
}

/** Un turno de [active] en pocas frases. El nombre va aparte. Lo que no cambia nada para quien lee, como la banca, no está. */
private fun List<GameEvent>.tell(names: List<String>, me: Int, active: Int): List<String> {
    fun did(you: String, other: String) = if (active == me) you else other
    val told = this
    return buildList {
        val rolls = told.filterIsInstance<GameEvent.DiceRolled>().map { it.roll.sum.toString() }
        if (rolls.isNotEmpty()) add("${did("Sacaste", "Sacó")} ${rolls.inWords()}")
        val gains = told.filterIsInstance<GameEvent.ResourcesProduced>().mapNotNull { it.gains[me] }
        if (gains.isNotEmpty()) add("Cobraste ${gains.reduce { a, b -> a + b }.describe()}")
        for (event in told) when (event) {
            is GameEvent.CardsDiscarded -> if (event.player == me) add("Descartaste ${event.cards.describe()}")
            is GameEvent.DevCardPlayed -> add("${did("Jugaste", "Jugó")} ${event.card.label}")
            is GameEvent.MonopolyTaken -> {
                val yours = event.taken[me] ?: 0
                add("${did("Te llevaste", "Se llevó")} ${event.taken.values.sum()} ${event.resource.label}" + if (yours > 0) ", $yours de las tuyas" else "")
            }
            is GameEvent.RobberMoved -> if (told.none { it is GameEvent.CardStolen }) add(did("Moviste al ladrón", "Movió al ladrón"))
            is GameEvent.CardStolen -> add(
                when (me) {
                    event.victim -> "Te robó 1 ${event.resource?.label ?: "carta"}"
                    event.thief -> "Le robaste 1 ${event.resource?.label ?: "carta"} a ${names[event.victim]}"
                    else -> "Le robó una carta a ${names[event.victim]}"
                },
            )
            is GameEvent.TradeCompleted -> {
                val (gives, gets) = event.terms.activeGives.describe() to event.terms.activeGets.describe()
                add(if (event.rival == me) "Te dio $gives por $gets" else "${did("Cambiaste", "Cambió")} con ${names[event.rival]}")
            }
            is GameEvent.ForcedTradeTaken -> if (event.rival == me) event.cards?.let { add("Te sacó ${it.describe().ifEmpty { "0 cartas" }}") }
            is GameEvent.ForcedTradeGiven -> if (event.rival == me) event.cards?.let { add("Te dio ${it.describe()}") }
            else -> Unit
        }
        val built = listOfNotNull(
            count(told.filterIsInstance<GameEvent.RoadBuilt>().size, "un camino", "caminos"),
            count(told.filterIsInstance<GameEvent.SettlementBuilt>().size, "un poblado", "poblados"),
            count(told.filterIsInstance<GameEvent.CityBuilt>().size, "una ciudad", "ciudades"),
        )
        if (built.isNotEmpty()) add("${did("Pusiste", "Puso")} ${built.inWords()}")
        count(told.filterIsInstance<GameEvent.DevCardBought>().size, "una carta de desarrollo", "cartas de desarrollo")?.let { add("${did("Compraste", "Compró")} $it") }
        told.filterIsInstance<GameEvent.LongestRoadChanged>().lastOrNull()?.let { add(prize("la Gran Ruta", it.from, it.to, names, me, active)) }
        told.filterIsInstance<GameEvent.LargestArmyChanged>().lastOrNull()?.let { add(prize("el Gran Ejército", it.from, it.to, names, me, active)) }
        for (event in told) when (event) {
            is GameEvent.RobberActivated, is GameEvent.PlayerReplaced -> event.describe(names, me, active)?.let { add(it.text) }
            is GameEvent.TurnExpired -> add(did("Se te terminó el tiempo", "Se quedó sin tiempo"))
            is GameEvent.CardLost -> add("${did("Perdiste", "Perdió")} 1 ${event.resource.label}")
            else -> Unit
        }
    }
}

private fun count(size: Int, one: String, many: String): String? = when (size) {
    0 -> null
    1 -> one
    else -> "$size $many"
}

private fun prize(name: String, from: Int?, to: Int?, names: List<String>, me: Int, active: Int): String = when {
    to == me -> "Tenés $name"
    from == me && to == active -> "Te sacó $name"
    from == me -> "Perdiste $name"
    to == active -> "Tiene $name"
    // Los neutrales de Duelo en la isla no tienen nombre.
    to != null -> "${names.getOrNull(to) ?: "Un neutral"} tiene $name"
    else -> "Nadie tiene $name"
}

/** Las jugadas anteriores a [view], hasta donde haga falta para contar qué pasó. */
internal class Past(val steps: List<OnlineStep>, val rows: List<RecapRow>)

/** Pide las jugadas de a tandas, de la más nueva a la más vieja: casi siempre alcanza con una. */
internal suspend fun loadPast(view: PlayerGameView, load: suspend (until: Long, count: Int) -> List<OnlineChange>): Past {
    var steps = emptyList<OnlineStep>()
    var until = view.stateVersion
    repeat(MAX_BATCHES) { batch ->
        val older = load(until, BATCH)
        steps = older.flatMap { it.steps } + steps
        val isAll = older.size < BATCH
        recap(steps, view, isAll || batch == MAX_BATCHES - 1)?.let { return Past(steps, it) }
        until = older.first().steps.last().view.stateVersion - 1
    }
    return Past(steps, emptyList())
}

private const val BATCH = 25
private const val MAX_BATCHES = 6

/** Hasta dónde se miró cada partida en este celular, para no contar lo mismo dos veces. */
internal class SeenGames(private val store: SharedPreferences, private val uid: String) {
    fun isNew(game: String, version: Long): Boolean = version > store.getLong("$uid/$game", 0)

    fun save(game: String, version: Long) = store.edit().putLong("$uid/$game", version).apply()

    fun forget(game: String) = store.edit().remove("$uid/$game").apply()
}
