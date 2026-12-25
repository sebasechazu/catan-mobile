package ovejasyladrillos.core

import kotlinx.serialization.Serializable

/** Cómo está una partida por turnos para alguien, como se ve desde el inicio. */
@Serializable
public data class HomeTurn(
    val task: HomeTask,
    /** De quién es el turno. */
    val active: String? = null,
    /** Cuándo vence lo que se espera, sea de quien mira o de otro. */
    val endsAt: Long? = null,
)

@Serializable
public enum class HomeTask {
    /** Es su turno. */
    PLAY,

    /** Salió un 7 y tiene que descartar. */
    DISCARD,

    /** Le ofrecen un intercambio. */
    ANSWER,

    /** Se espera a otro. */
    WAIT,

    /** La compu juega en su lugar. */
    WATCH,

    /** Terminó, o se cerró porque no quedaba nadie. */
    OVER,
    ;

    /** Si se lo espera a él. */
    public val isMine: Boolean
        get() = this == PLAY || this == DISCARD || this == ANSWER
}
