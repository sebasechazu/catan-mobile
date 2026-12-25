package ovejasyladrillos.app.partida

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import java.util.UUID
import kotlin.random.Random
import ovejasyladrillos.core.Bot
import ovejasyladrillos.core.CommandResult
import ovejasyladrillos.core.DevCard
import ovejasyladrillos.core.FinishedGame
import ovejasyladrillos.core.GameCommand
import ovejasyladrillos.core.GameConfig
import ovejasyladrillos.core.GameEngine
import ovejasyladrillos.core.GameFacts
import ovejasyladrillos.core.GameState
import ovejasyladrillos.core.PlayerStats
import ovejasyladrillos.core.RejectReason
import ovejasyladrillos.core.Rng
import ovejasyladrillos.core.SavedGame
import ovejasyladrillos.core.SeededRng
import ovejasyladrillos.core.after
import ovejasyladrillos.core.afterRolls
import ovejasyladrillos.core.refusal
import ovejasyladrillos.core.viewFor

/** Lo que se puede saber mirando el tablero, para una partida que empezó sin llevar la cuenta: las ciudades no se sacan más. */
private fun GameState.statsSoFar(): List<PlayerStats> =
    players.indices.map { player -> PlayerStats(cities = buildings.values.count { it.owner == player && it.isCity }) }

/** Una partida de una persona contra la compu, en el celular. Con [script], los rivales hacen lo que dice y no piensan. */
class LocalMatch(
    start: GameState,
    private val rng: Rng,
    id: String = UUID.randomUUID().toString(),
    private var stats: List<PlayerStats> = start.statsSoFar(),
    private var rollCounts: Map<Int, Int> = emptyMap(),
    private val script: ((GameState) -> GameCommand?)? = null,
) : Match(start.viewFor(start.players.indexOfFirst { it.id == HUMAN }), id, start.players.map { it.id }) {
    /** Trae las cartas de todos: la pantalla solo tiene que mirar [view]. */
    private var state by mutableStateOf(start)

    override val finalPoints: List<Int>?
        get() = if (state.winner == null) null else state.players.indices.map(state::totalPoints)

    override val result: FinishedGame?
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

    override val facts: GameFacts?
        get() = if (state.winner == null) null else GameFacts.of(state, rollCounts, stats)

    val rivals: List<String>
        get() = state.players.map { it.id }.filter { it != HUMAN }

    val config: GameConfig
        get() = state.config

    override fun play(command: GameCommand): RejectReason? {
        val result = GameEngine.apply(state, command, rng)
        if (result is CommandResult.Rejected) return result.reason
        result as CommandResult.Accepted
        val active = state.activePlayer
        state = result.state
        stats = stats.after(result.events)
        rollCounts = rollCounts.afterRolls(result.events)
        show(result.events, active, state.viewFor(human), state.players.indices.map(state::totalPoints))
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
        view.refusal()?.let { return it }
        if (state.tradeOffer != null && state.activePlayer != human && human in waiting) return null
        return (waiting - human).firstNotNullOfOrNull { Bot.nextCommand(state.viewFor(it)) }
    }

    /** Solo para las partidas que se pueden retomar: las del tutorial no se guardan. */
    fun toJson(): String = SavedGame(state, (rng as SeededRng).state, id, stats, rollCounts).toJson()

    companion object {
        fun start(config: GameConfig, rivals: List<String>, seed: Long = Random.nextLong()): LocalMatch {
            val rng = SeededRng(seed)
            return LocalMatch(GameEngine.newGame(config, listOf(HUMAN) + rivals, rng), rng)
        }

        fun fromJson(text: String): LocalMatch = SavedGame.fromJson(text).let { saved ->
            LocalMatch(
                saved.state,
                SeededRng(saved.rngState),
                saved.id ?: UUID.randomUUID().toString(),
                saved.stats ?: saved.state.statsSoFar(),
                saved.rolls,
            )
        }
    }
}
