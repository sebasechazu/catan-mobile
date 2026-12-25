package ovejasyladrillos.core

import kotlinx.serialization.Serializable

/** Un aviso al celular. No dice nada que no se vea en la mesa: ni cartas ni qué se ofrece. */
@Serializable
public data class Notice(
    val kind: NoticeKind,
    /** La sala o la partida. */
    val id: String,
    /** Quién invita, ofrece un intercambio o quiere seguir la partida. */
    val who: String? = null,
    /** Los demás que la juegan. */
    val others: List<String> = emptyList(),
    val isByTurns: Boolean = false,
    /** Hasta cuándo sirve. */
    val endsAt: Long? = null,
) {
    public companion object {
        /** Con qué nombre viaja, como texto. */
        public const val KEY: String = "aviso"
    }
}

@Serializable
public enum class NoticeKind { TURN, DISCARD, OFFER, INVITE, RESUME }

/** El celular [token] recibe los avisos de quien lo pide, o deja de recibirlos. */
@Serializable
public data class DeviceUpdate(val token: String, val isActive: Boolean)
