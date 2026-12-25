package ovejasyladrillos.core

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/** Cómo quiere verse alguien. [color] es el lugar en la paleta y [avatar], el nombre de la cara: `core` no los conoce. */
@Serializable
public data class PlayerLook(val color: Int, val avatar: String)

/** Un lugar ocupado de la sala. */
@Serializable
public data class LobbySeat(
    val name: String,
    val color: Int,
    val isBot: Boolean = false,
    val avatar: String? = null,
)

/** La sala donde se arma una partida online, como la ve una persona. */
@Serializable
public data class LobbyView(
    val id: String,
    val config: GameConfig,
    val playerCount: Int,
    /** Primero las personas, en el orden en que entraron: la primera es la que manda. Después, la compu. */
    val seats: List<LobbySeat>,
    /** A quiénes se espera. */
    val invited: List<String>,
    /** El lugar de quien mira, o nada si la invitaron y todavía no entró. */
    val you: Int?,
    /** Cuándo se cierra sola, en milisegundos. */
    val expiresAt: Long,
    /** Ya empezó: la partida tiene el mismo [id]. */
    val hasStarted: Boolean = false,
    /** La partida terminada de la que es la revancha. */
    val rematchOf: String? = null,
    /** Si la partida está en pausa. Se guarda aparte de la sala, y la app lo junta. */
    val paused: PausedGame? = null,
    /** Con 24 horas por turno, en lugar de en vivo. */
    val isByTurns: Boolean = false,
    /** Cómo está la partida por turnos, si empezó. También va aparte de la sala. */
    val turn: HomeTurn? = null,
) {
    public val isHost: Boolean
        get() = you == 0

    public val isFull: Boolean
        get() = seats.size >= playerCount

    /** Están todos los lugares ocupados, y al menos dos por personas. */
    public val canStart: Boolean
        get() = isFull && seats.count { !it.isBot } >= 2
}

@Serializable
public data class NewLobby(val playerCount: Int, val config: GameConfig, val look: PlayerLook, val isByTurns: Boolean = false)

/** Lo que se puede hacer en una sala. */
@Serializable
public sealed interface LobbyAction {
    /** Entrar, con la invitación o con el link. */
    @Serializable
    @SerialName("join")
    public data class Join(val look: PlayerLook) : LobbyAction

    /** Salir, o rechazar la invitación. */
    @Serializable
    @SerialName("leave")
    public data object Leave : LobbyAction

    @Serializable
    @SerialName("invite")
    public data class Invite(val friend: String) : LobbyAction

    @Serializable
    @SerialName("setColor")
    public data class SetColor(val color: Int) : LobbyAction

    @Serializable
    @SerialName("addBot")
    public data class AddBot(val name: String) : LobbyAction

    /** Sacar a una persona, a la compu o una invitación. Una persona puede llamarse igual que uno de la compu. */
    @Serializable
    @SerialName("remove")
    public data class Remove(val name: String, val isBot: Boolean) : LobbyAction

    @Serializable
    @SerialName("start")
    public data object Start : LobbyAction
}

@Serializable
public enum class LobbyResult {
    OK,

    /** No existe, se cerró, ya empezó o quien pide no está. */
    CLOSED,
    FULL,
    NOT_HOST,

    /** Solo se invita a amigos. */
    NOT_FRIENDS,

    /** El color o ese rival de la compu ya están. */
    TAKEN,

    /** Faltan lugares por ocupar, o hay una sola persona. */
    NOT_READY,

    /** Alguno no tiene la sala abierta. */
    AWAY,

    /** Quien entra, o alguno de los que van a empezar, ya juega otra partida en vivo. */
    BUSY,
}

/** [id] es la sala, si salió bien. */
@Serializable
public data class LobbyResponse(val result: LobbyResult, val id: String? = null)

/** Cuántos colores hay para elegir. */
public const val PLAYER_COLORS: Int = 6
