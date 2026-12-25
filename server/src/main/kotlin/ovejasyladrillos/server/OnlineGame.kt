package ovejasyladrillos.server

import kotlinx.serialization.Serializable
import ovejasyladrillos.core.FinishedGame
import ovejasyladrillos.core.GameEnd
import ovejasyladrillos.core.GameFacts
import ovejasyladrillos.core.GameState
import ovejasyladrillos.core.LobbySeat
import ovejasyladrillos.core.OnlineChange
import ovejasyladrillos.core.OnlineTable
import ovejasyladrillos.core.PlayerGameView
import ovejasyladrillos.core.PlayerStats
import ovejasyladrillos.core.Username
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
) {
    /** Las personas, por uid. */
    val people: List<String>
        get() = state.players.indices.filter { it !in bots }.map { state.players[it].id }

    /** Sin el nombre de [uid]. */
    fun without(uid: String): OnlineGame =
        copy(seats = seats + (uid to seats.getValue(uid).copy(name = Username.DELETED)), deleted = deleted + uid)

    private fun endFor(seat: Int): GameEnd? =
        if (state.winner == null) null
        else GameEnd(
            state.players.indices.map(state::totalPoints), GameFacts.of(state, rolls, stats),
            FinishedGame.of(id, state, seat, stats[seat], online = true),
        )

    /** Los lugares que juega la compu ahora. */
    val computers: Set<Int>
        get() = bots + state.replaced

    /** No queda ninguna persona jugando, así que no sigue. */
    val isClosed: Boolean
        get() = state.winner == null && computers.size == state.players.size

    fun tableFor(seat: Int) = OnlineTable(state.players.map { seats.getValue(it.id) }, state.namedViewFor(seat, seats), endFor(seat), clock.seenBy(seat, state))

    /** El lugar de [uid], o nada si no juega o si lo reemplazó la compu. */
    fun seatOf(uid: String): Int? =
        state.players.indices.firstOrNull { it !in computers && state.players[it].id == uid }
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

/** Lo que se le manda a un jugador después de un cambio. [change] falta si solo se corrió un plazo. */
data class PlayerUpdate(val table: OnlineTable, val change: OnlineChange?)
