package ovejasyladrillos.server

import kotlinx.serialization.Serializable
import ovejasyladrillos.core.FinishedGame
import ovejasyladrillos.core.GameBreak
import ovejasyladrillos.core.GameEnd
import ovejasyladrillos.core.GameFacts
import ovejasyladrillos.core.GameState
import ovejasyladrillos.core.HomeTask
import ovejasyladrillos.core.HomeTurn
import ovejasyladrillos.core.LobbySeat
import ovejasyladrillos.core.OnlineChange
import ovejasyladrillos.core.OnlineTable
import ovejasyladrillos.core.PauseVote
import ovejasyladrillos.core.PausedGame
import ovejasyladrillos.core.Phase
import ovejasyladrillos.core.PlayerGameView
import ovejasyladrillos.core.PlayerStats
import ovejasyladrillos.core.TablePause
import ovejasyladrillos.core.Score
import ovejasyladrillos.core.Username
import ovejasyladrillos.core.rankingPoints
import ovejasyladrillos.core.spectatorViewFrom
import ovejasyladrillos.core.viewFor

/**
 * Una partida online completa. Trae las cartas de todos: no sale nunca del servidor.
 * En [state], el identificador de cada persona es su uid de Firebase.
 */
@Serializable
data class OnlineGame(
    val id: String,
    val state: GameState,
    /** Quién es cada jugador, por su identificador en [state]. Es lo que ven los demás. */
    val seats: Map<String, LobbySeat>,
    /** Los lugares que fueron de la compu desde el principio. */
    val bots: Set<Int> = emptySet(),
    /** Cuántos eventos recibió cada jugador. La cuenta es de cada uno: un salto delataría que hubo algo que no puede ver. */
    val eventCounts: List<Long> = state.players.map { 0 },
    /** Lo que hizo cada uno y las veces que salió cada número, para los datos curiosos del final. */
    val stats: List<PlayerStats> = state.players.map { PlayerStats() },
    val rolls: Map<Int, Int> = emptyMap(),
    /** Las últimas jugadas aceptadas, de la más vieja a la más nueva. */
    val processed: List<ProcessedCommand> = emptyList(),
    val clock: GameClock = GameClock(),
    /** Los que eliminaron la cuenta: no reciben nada más. */
    val deleted: Set<String> = emptySet(),
    val pause: GamePause = GamePause(),
    /** Con 24 horas por turno, en lugar de en vivo. No se pausa. */
    val isByTurns: Boolean = false,
) {
    /** Las personas, por uid. */
    val people: List<String>
        get() = state.players.indices.filter { it !in bots }.map { state.players[it].id }

    /** Sin el nombre de [uid]. */
    fun without(uid: String): OnlineGame =
        copy(seats = seats + (uid to seats.getValue(uid).copy(name = Username.DELETED)), deleted = deleted + uid)

    /** Lo que suma cada persona al ranking, por uid. Vacío si la partida no terminó o si no cuenta. */
    val scores: Map<String, Score>
        get() {
            val points = state.rankingPoints(bots) ?: return emptyMap()
            return state.players.withIndex().filter { it.value.id !in deleted }.associate { (seat, player) ->
                player.id to Score(points[seat], if (state.winner == seat && !player.isReplaced) 1 else 0, games = 1, seats.getValue(player.id).avatar)
            }
        }

    private fun endFor(seat: Int): GameEnd? =
        if (state.winner == null) null
        else GameEnd(
            state.players.indices.map(state::totalPoints), GameFacts.of(state, rolls, stats),
            FinishedGame.of(id, state, seat, stats[seat], online = true), state.rankingPoints(bots),
        )

    /** Los lugares que juega la compu ahora. */
    val computers: Set<Int>
        get() = bots + state.replaced

    /** No queda ninguna persona jugando, así que no sigue. */
    val isClosed: Boolean
        get() = state.winner == null && (pause.hasLapsed || computers.size == state.players.size)

    fun tableFor(seat: Int) = OnlineTable(state.players.map { seats.getValue(it.id) }, state.namedViewFor(seat, seats), endFor(seat), clock.seenBy(seat, state), isByTurns)

    fun pauseFor(seat: Int) = TablePause(state.stateVersion, clock.seenBy(seat, state), pause.vote, pause.rest, pause.hasLapsed)

    /** Lo que muestra el inicio de quien está en [seat], si la partida está en pausa y todavía la juega. */
    fun pausedFor(seat: Int): PausedGame? = pause.rest?.takeIf { seat !in computers }?.let { rest ->
        PausedGame(rest.closesAt, rest.proposer?.let { seats.getValue(state.players[it].id).name }, rest.proposedAt)
    }

    /** Lo que muestra el inicio de quien está en [seat], si es una partida por turnos. */
    fun turnFor(seat: Int): HomeTurn? {
        if (!isByTurns) return null
        // No cambia más: puede haber dejado de verla.
        if (state.players[seat].isReplaced) return HomeTurn(HomeTask.WATCH)
        if (state.winner != null || isClosed) return HomeTurn(HomeTask.OVER)
        val isDiscarding = state.phase is Phase.Discard
        val task = when {
            isDiscarding -> if (seat in state.waitingFor) HomeTask.DISCARD else HomeTask.WAIT
            seat == state.activePlayer -> HomeTask.PLAY
            seat in state.waitingFor -> HomeTask.ANSWER
            else -> HomeTask.WAIT
        }
        return HomeTurn(task, seats.getValue(state.players[state.activePlayer].id).name, if (isDiscarding) clock.wait?.endsAt else clock.turnEndsAt)
    }

    /** Si [uid] la está jugando en vivo. Una en pausa no cuenta. */
    fun isLiveFor(uid: String): Boolean = !isByTurns && state.winner == null && !isClosed && pause.rest == null && seatOf(uid) != null

    /** El lugar de [uid], o nada si no juega, si lo reemplazó la compu o si nadie siguió la partida después de una pausa. */
    fun seatOf(uid: String): Int? = if (pause.hasLapsed) null else
        state.players.indices.firstOrNull { it !in computers && state.players[it].id == uid }
}

@Serializable
data class GamePause(
    val vote: PauseVote? = null,
    val rest: GameBreak? = null,
    /** Quiénes la pidieron desde su último turno. */
    val asked: Set<Int> = emptySet(),
    /** Pasó demasiado tiempo en pausa y se cerró. */
    val hasLapsed: Boolean = false,
) {
    /** No se puede jugar. */
    val isStopped: Boolean
        get() = vote != null || rest != null || hasLapsed
}

/** [stateVersion] es la que quedó después de la jugada. */
@Serializable
data class ProcessedCommand(val uid: String, val commandId: String, val stateVersion: Long)

val GameState.replaced: Set<Int>
    get() = players.indices.filterTo(mutableSetOf()) { players[it].isReplaced }

/** Lo que ve quien está en [seat], o estaba, con los nombres en lugar de los uid, que no salen del servidor. */
fun GameState.namedViewFor(seat: Int, seats: Map<String, LobbySeat>): PlayerGameView = (if (players[seat].isReplaced) spectatorViewFrom(seat) else viewFor(seat)).let { view ->
    view.copy(players = view.players.map { it.copy(id = seats.getValue(it.id).name) })
}

/** Lo que se le manda a un jugador después de un cambio. [change] falta si no se jugó nada, y [pause], si no cambió. */
data class PlayerUpdate(val table: OnlineTable, val change: OnlineChange?, val pause: TablePause? = null)
