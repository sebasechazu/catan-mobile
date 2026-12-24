package ovejasyladrillos.app.partida

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import java.util.UUID
import kotlin.random.Random
import ovejasyladrillos.core.Bot
import ovejasyladrillos.core.CommandResult
import ovejasyladrillos.core.DevCard
import ovejasyladrillos.core.DiceRoll
import ovejasyladrillos.core.FinishedGame
import ovejasyladrillos.core.GameCommand
import ovejasyladrillos.core.GameConfig
import ovejasyladrillos.core.GameEngine
import ovejasyladrillos.core.GameEvent
import ovejasyladrillos.core.GameFacts
import ovejasyladrillos.core.GameState
import ovejasyladrillos.core.PlayerGameView
import ovejasyladrillos.core.PlayerStats
import ovejasyladrillos.core.RejectReason
import ovejasyladrillos.core.ResourceCounts
import ovejasyladrillos.core.Rng
import ovejasyladrillos.core.SavedGame
import ovejasyladrillos.core.SeededRng
import ovejasyladrillos.core.after
import ovejasyladrillos.core.afterRolls
import ovejasyladrillos.core.viewFor

/** Lo que se puede saber mirando el tablero, para una partida que empezó sin llevar la cuenta: las ciudades no se sacan más. */
private fun GameState.statsSoFar(): List<PlayerStats> =
    players.indices.map { player -> PlayerStats(cities = buildings.values.count { it.owner == player && it.isCity }) }

/** Una partida de una persona contra la compu, en el celular. Con [script], los rivales hacen lo que dice y no piensan. */
class Match(
    start: GameState,
    private val rng: Rng,
    val id: String = UUID.randomUUID().toString(),
    private var stats: List<PlayerStats> = start.statsSoFar(),
    private var rollCounts: Map<Int, Int> = emptyMap(),
    private val script: ((GameState) -> GameCommand?)? = null,
) {
    /** Trae las cartas de todos: la pantalla solo tiene que mirar [view]. */
    private var state by mutableStateOf(start)

    val human: Int = start.players.indexOfFirst { it.id == HUMAN }

    /** La partida como la ve la persona. */
    var view: PlayerGameView by mutableStateOf(start.viewFor(human))
        private set

    /** Lo que salió en este turno. En Duelo en la isla son dos tiradas. */
    var rolls by mutableStateOf(emptyList<DiceRoll>())
        private set

    /** Lo que la persona sacó en el último comercio forzado. Falta si la partida se retomó en ese momento. */
    var forcedCards by mutableStateOf<ResourceCounts?>(null)
        private set

    /** Lo que suena con la última jugada. */
    var lastSounds: List<Sound> = emptyList()
        private set

    private val banter = Banter(start.players.map { it.id }, human)

    /** Lo último que dijo un rival. */
    var said by mutableStateOf<Said?>(null)
        private set

    /** El último robo. */
    var theft by mutableStateOf<Theft?>(null)
        private set

    /** Lo que se movió sobre la mesa en la última jugada que movió algo. */
    var moves by mutableStateOf<TableMoves?>(null)
        private set

    /** El último premio que cambió de manos. */
    var award by mutableStateOf<Award?>(null)
        private set

    /** Lo que fue pasando, de lo más viejo a lo más nuevo. */
    val log = mutableStateListOf<LogLine>()

    /** Los puntos de cada uno con las cartas ocultas. Solo se muestran al terminar. */
    val finalPoints: List<Int>?
        get() = if (state.winner == null) null else state.players.indices.map(state::totalPoints)

    /** Cómo le fue a la persona, cuando la partida ya terminó. */
    val result: FinishedGame?
        get() = finalPoints?.let { points ->
            FinishedGame(
                id = id,
                playerCount = state.playerCount,
                won = state.winner == human,
                points = points[human],
                victoryCards = state.players[human].allDevCards.count { it == DevCard.VICTORY_POINT },
                stats = stats[human],
            )
        }

    /** Los datos curiosos, cuando la partida ya terminó. */
    val facts: GameFacts?
        get() = if (state.winner == null) null else GameFacts.of(state, rollCounts, stats)

    val rivals: List<String>
        get() = state.players.map { it.id }.filter { it != HUMAN }

    val config: GameConfig
        get() = state.config

    /** Aplica la jugada, o devuelve por qué no se puede. */
    fun play(command: GameCommand): RejectReason? {
        val result = GameEngine.apply(state, command, rng)
        if (result is CommandResult.Rejected) return result.reason
        result as CommandResult.Accepted
        val active = state.activePlayer
        state = result.state
        view = state.viewFor(human)
        stats = stats.after(result.events)
        rollCounts = rollCounts.afterRolls(result.events)
        val names = state.players.map { it.id }
        for (event in result.events) {
            if (event is GameEvent.TurnStarted) rolls = emptyList()
            if (event is GameEvent.DiceRolled) rolls += event.roll
            if (event is GameEvent.ForcedTradeTaken) forcedCards = event.cards
            if (event is GameEvent.CardStolen) theft = event.seenBy(human, names, id = (theft?.id ?: 0) + 1)
            event.award(human, names, id = (award?.id ?: 0) + 1)?.let { award = it }
            event.describe(names, human, active)?.let(log::add)
        }
        val steps = result.events.tableSteps(human)
        if (steps.isNotEmpty()) moves = TableMoves((moves?.id ?: 0) + 1, steps)
        banter.after(result.events, active, state.players.indices.map(state::totalPoints))?.let { said = it }
        lastSounds = result.events.flatMap { it.sounds }.distinct()
        if (log.size > MAX_LOG) log.removeRange(0, log.size - MAX_LOG)
        return null
    }

    /**
     * La próxima jugada de la compu, o nada si hay que esperar a la persona. Si la oferta de un rival
     * también es para la persona, contesta ella primero, así la compu no le gana de mano.
     * Si a la persona le piden cartas que no tiene, se rechaza solo: no hay nada que pueda aceptar.
     */
    fun nextCommand(): GameCommand? {
        if (script != null) return script.invoke(state)
        val waiting = state.waitingFor
        askedForMore()?.let { return it }
        if (state.tradeOffer != null && state.activePlayer != human && human in waiting) return null
        return (waiting - human).firstNotNullOfOrNull { Bot.nextCommand(state.viewFor(it)) }
    }

    private fun askedForMore(): GameCommand? {
        val offer = view.tradeOffer?.takeIf { view.activePlayer != human } ?: return null
        val thread = offer.threads[human]?.takeIf { !it.waitingForActive } ?: return null
        return if (view.hand.covers(thread.terms.activeGets)) null else GameCommand.RejectTrade(human, offer.id, human)
    }

    /** Solo para las partidas que se pueden retomar: las del tutorial no se guardan. */
    fun toJson(): String = SavedGame(state, (rng as SeededRng).state, id, stats, rollCounts).toJson()

    companion object {
        const val HUMAN = "Vos"
        private const val MAX_LOG = 60

        fun start(config: GameConfig, rivals: List<String>, seed: Long = Random.nextLong()): Match {
            val rng = SeededRng(seed)
            return Match(GameEngine.newGame(config, listOf(HUMAN) + rivals, rng), rng)
        }

        fun fromJson(text: String): Match = SavedGame.fromJson(text).let { saved ->
            Match(
                saved.state,
                SeededRng(saved.rngState),
                saved.id ?: UUID.randomUUID().toString(),
                saved.stats ?: saved.state.statsSoFar(),
                saved.rolls,
            )
        }
    }
}
