package ovejasyladrillos.core

import kotlinx.serialization.Serializable

/** Una votación para pausar la partida. Mientras dura no se juega. */
@Serializable
public data class PauseVote(
    val by: Int,
    /** Quien no contestó para entonces cuenta como no. */
    val endsAt: Long,
    /** Quiénes votan: las personas que estaban conectadas al pedirla. */
    val voters: Set<Int>,
    val yes: Set<Int>,
)

/** La partida está en pausa hasta que vuelvan todas las personas que la juegan. */
@Serializable
public data class GameBreak(
    /** Cuándo se cierra sola. */
    val closesAt: Long,
    /** Quiénes entraron a la sala para seguir. Pudieron haberse ido: eso lo dice la presencia. */
    val arrived: Set<Int> = emptySet(),
    /** El último que propuso seguir, y cuándo. */
    val proposer: Int? = null,
    val proposedAt: Long? = null,
    /** Cuándo se le avisó a cada uno, por primera vez desde que cuenta. */
    val warned: Map<Int, Long> = emptyMap(),
    val skip: SkipVote? = null,
) {
    /** Desde cuándo se puede seguir sin [seat]. Null si todavía no se le avisó, o si fue demasiado pronto. */
    public fun skippableAt(seat: Int): Long? = warned[seat]?.let { maxOf(it + NOTICE, closesAt - LIFE + SKIPPABLE_AFTER) }

    /** Si un aviso mandado en [now] cuenta para seguir sin quien no vuelva. */
    public fun isNoticeValid(now: Long): Boolean = now >= closesAt - LIFE + NOTICES_AFTER

    public companion object {
        private const val DAY = 24 * 60 * 60_000L

        /** Lo que dura una pausa antes de cerrarse sola, en milisegundos. */
        public const val LIFE: Long = 30 * DAY

        /** Antes de esto se espera a todos. */
        public const val SKIPPABLE_AFTER: Long = 7 * DAY
        public const val NOTICES_AFTER: Long = 5 * DAY

        /** Lo que se espera a alguien después de avisarle. */
        public const val NOTICE: Long = 2 * DAY
    }
}

/** Los que están quieren seguir sin [missing]. Si cambia quién falta, se vuelve a preguntar. */
@Serializable
public data class SkipVote(val missing: Set<Int>, val yes: Set<Int>)

/** Cómo está la pausa de una partida, para quien la juega o la mira. */
@Serializable
public data class TablePause(
    /** La versión de la mesa a la que corresponde [clock]. */
    val stateVersion: Long,
    val clock: TableClock,
    val vote: PauseVote? = null,
    val rest: GameBreak? = null,
    /** Nadie la siguió a tiempo y se cerró. */
    val hasLapsed: Boolean = false,
)

/** Una partida en pausa, como se ve desde el inicio. */
@Serializable
public data class PausedGame(val closesAt: Long, val proposedBy: String? = null, val proposedAt: Long? = null) {
    /** Si alguien está esperando para seguirla. */
    public fun isProposed(now: Long): Boolean = proposedAt != null && now < proposedAt + PROPOSAL_LIFE

    public companion object {
        /** Cuánto vale una propuesta de seguir, en milisegundos. Hasta entonces, repetirla no avisa de nuevo. */
        public const val PROPOSAL_LIFE: Long = 10 * 60_000
    }
}

@Serializable
public enum class PauseAction {
    /** Pedir la pausa. */
    ASK,
    ACCEPT,
    REFUSE,

    /** Entrar a la sala para seguir la partida, y proponérselo a los demás. */
    RESUME,

    /** Seguir sin los que no volvieron. Los reemplaza la compu cuando aceptan todos los que están. */
    SKIP,
}

@Serializable
public data class PauseRequest(val action: PauseAction)

@Serializable
public enum class PauseResult {
    OK,

    /** En la colocación inicial, con un 7 o una acción a medias, si ya no hay nada para votar o si todavía hay que esperar a los que faltan. */
    NOT_NOW,

    /** No hay otra persona conectada. */
    ALONE,

    /** Ya la pidió desde su último turno. */
    ALREADY_ASKED,

    /** La partida no existe, terminó o quien pide ya no la juega. */
    NOT_PLAYING,

    /** Ya juega otra partida en vivo. */
    BUSY,
}

@Serializable
public data class PauseResponse(val result: PauseResult)
