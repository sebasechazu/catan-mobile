package ovejasyladrillos.core

import kotlinx.serialization.Serializable

/** Las conexiones de alguien a una sala o partida. Con dos celulares hay dos. */
@Serializable
public data class Presence(
    val connections: Map<String, Boolean> = emptyMap(),
    /** Cuándo se cortó la última, en milisegundos. */
    val lastSeenAt: Long? = null,
) {
    /** Un corte corto no cuenta. */
    public fun isAway(now: Long): Boolean = connections.isEmpty() && (lastSeenAt == null || now - lastSeenAt > GRACE)

    public companion object {
        public const val GRACE: Long = 30_000
    }
}
