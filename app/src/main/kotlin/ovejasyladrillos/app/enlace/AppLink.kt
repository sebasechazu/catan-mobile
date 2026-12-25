package ovejasyladrillos.app.enlace

import android.content.Context
import android.content.Intent

/** Lo que trae un link del juego. [secret] es lo que hay que saber para usarlo. */
sealed interface AppLink {
    val secret: String

    /** Para entrar a una sala. */
    data class Room(override val secret: String) : AppLink

    /** Para hacerse amigo de quien lo mandó. */
    data class Friend(override val secret: String) : AppLink

    val url: String
        get() = "$SITE/${if (this is Room) ROOM else FRIEND}/$secret"

    companion object {
        private const val SITE = "https://ovejas-y-ladrillos.web.app"
        private const val ROOM = "sala"
        private const val FRIEND = "amigo"
        private val VALID = Regex(Regex.escape(SITE) + "/($ROOM|$FRIEND)/([A-Za-z0-9]{8,64})/?(?:[?#].*)?")

        /** Null si no es un link del juego. */
        fun parse(url: String?): AppLink? {
            val (kind, secret) = VALID.matchEntire(url ?: return null)?.destructured ?: return null
            return if (kind == ROOM) Room(secret) else Friend(secret)
        }
    }
}

/** Abre las apps con las que se puede mandar. */
internal fun Context.share(link: AppLink) {
    val text = when (link) {
        is AppLink.Room -> "Sumate a mi partida de Ovejas y Ladrillos: ${link.url}"
        is AppLink.Friend -> "Seamos amigos en Ovejas y Ladrillos: ${link.url}"
    }
    startActivity(Intent.createChooser(Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, text), null))
}
