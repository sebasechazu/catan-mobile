package ovejasyladrillos.core

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/** Una partida online como la ve una persona. Los jugadores de [view] llevan su nombre de usuario. */
@Serializable
public data class OnlineTable(
    /** Quién es cada uno, en el orden de juego. */
    val seats: List<LobbySeat>,
    val view: PlayerGameView,
    val end: GameEnd? = null,
    val clock: TableClock = TableClock(),
    val isByTurns: Boolean = false,
)

/** Los plazos que corren, con la hora del servidor en milisegundos. */
@Serializable
public data class TableClock(
    /** Cuándo vence el turno. Falta si está frenado o si juega la compu. */
    val turnEndsAt: Long? = null,
    /** Lo que le queda al turno mientras está frenado. */
    val turnLeft: Long? = null,
    /** Cuándo vence lo que tiene que contestar esta persona: un descarte o una oferta de la compu. */
    val answerBy: Long? = null,
)

/** Lo que recibe una persona cuando la partida avanza: su jugada, la de otro, y las que hizo la compu a continuación. */
@Serializable
public data class OnlineChange(val steps: List<OnlineStep>, val end: GameEnd? = null, val clock: TableClock = TableClock())

/** Una jugada: lo que pasó y cómo quedó todo. [active] es el dueño del turno en que se hizo. */
@Serializable
public data class OnlineStep(val active: Int, val events: List<NumberedEvent>, val view: PlayerGameView)

/** [seq] cuenta los eventos que recibió esta persona. */
@Serializable
public data class NumberedEvent(val seq: Long, val event: GameEvent)

/**
 * Lo que se muestra al terminar: los puntos ya cuentan las cartas ocultas. [result] es cómo le fue a quien lo recibe, y
 * falta si lo reemplazó la compu. [ranking] son los puntos que suma cada lugar, y falta si la partida no cuenta.
 */
@Serializable
public data class GameEnd(val points: List<Int>, val facts: GameFacts, val result: FinishedGame? = null, val ranking: List<Int>? = null)

/** Una jugada que manda la app. [commandId] lo inventa ella y lo repite si la reenvía. */
@Serializable
public data class PlayRequest(val commandId: String, val command: GameCommand)

@Serializable
public sealed interface PlayResult {
    /** [stateVersion] es la que quedó después de la jugada, sin contar lo que haya jugado la compu a continuación. */
    @Serializable
    @SerialName("accepted")
    public data class Accepted(val stateVersion: Long) : PlayResult

    @Serializable
    @SerialName("rejected")
    public data class Rejected(val reason: RejectReason) : PlayResult

    /** La partida no existe o quien pide no la juega. No se aclara cuál de las dos. */
    @Serializable
    @SerialName("notPlaying")
    public data object NotPlaying : PlayResult
}
