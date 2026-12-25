package ovejasyladrillos.app.avisos

import kotlinx.serialization.json.Json
import ovejasyladrillos.app.partida.inWords
import ovejasyladrillos.app.sala.leftText
import ovejasyladrillos.core.Notice
import ovejasyladrillos.core.NoticeKind

private val json = Json { ignoreUnknownKeys = true }

/** Null si no se entiende, por ser de una versión más nueva. */
internal fun parseNotice(text: String?): Notice? = text?.let { runCatching { json.decodeFromString(Notice.serializer(), it) }.getOrNull() }

internal val Notice.title: String
    get() = when (kind) {
        NoticeKind.TURN -> "Es tu turno"
        NoticeKind.DISCARD -> "Tenés que descartar"
        NoticeKind.OFFER -> "$who te ofrece un cambio"
        NoticeKind.INVITE -> "$who te invita a jugar"
        NoticeKind.RESUME -> "$who quiere seguir la partida"
    }

internal fun Notice.body(now: Long): String {
    val table = "la partida con ${others.inWords()}"
    val left = endsAt?.let { " Quedan ${leftText(it - now)}." }.orEmpty()
    return when (kind) {
        NoticeKind.TURN -> "En $table.$left"
        NoticeKind.DISCARD -> "Salió un 7 en $table.$left"
        NoticeKind.OFFER -> "En $table.$left"
        NoticeKind.INVITE -> if (isByTurns) "Por turnos, con 24 horas cada uno." else "En vivo, con 5 minutos por turno."
        NoticeKind.RESUME -> "La dejaron en pausa. Sigue cuando estén todos."
    }
}

/** Qué está mirando la persona. Mientras ve la app, casi todo ya se lo muestra la pantalla. */
internal data class Watching(
    val isVisible: Boolean = false,
    /** La partida abierta, o [ALONE]. Null en los menús, donde está la lista. */
    val game: String? = null,
) {
    fun needs(notice: Notice): Boolean = when {
        !isVisible -> true
        // Las invitaciones y las propuestas de seguir esperan en el inicio, y en vivo se juega una sola.
        !notice.isByTurns || notice.kind == NoticeKind.INVITE || notice.kind == NoticeKind.RESUME -> false
        else -> game != null && game != notice.id
    }

    companion object {
        /** Contra la compu o en el tutorial. */
        const val ALONE = "sin conexión"

        /** Lo que se ve ahora. */
        @Volatile
        var now = Watching()
    }
}
