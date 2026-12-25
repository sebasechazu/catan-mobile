package ovejasyladrillos.app.partida

import java.io.File
import ovejasyladrillos.app.perfil.SafeFile

/** La partida contra la compu guardada en el celular: una por cada cuenta [uid], y otra de quien juega sin cuenta. */
class SavedMatch(folder: File, uid: String? = null) {
    private val file = SafeFile(folder, if (uid == null) "partida.json" else "partida-$uid.json")

    /** La partida, o nada si no hay o si no se puede leer. */
    @Synchronized
    fun load(): LocalMatch? = file.read(LocalMatch::fromJson)

    @Synchronized
    fun save(json: String) = file.write(json)

    @Synchronized
    fun delete() = file.delete()

    /**
     * Se entró con esta cuenta: la partida que se jugaba sin ella pasa a la cuenta. Si la cuenta ya tenía otra no toca
     * nada y devuelve las dos, para que la persona elija con [keep].
     */
    @Synchronized
    fun takeFrom(guest: SavedMatch): TwoMatches? {
        val theirs = guest.load() ?: return null
        val mine = load()
        val isNewer = guest.file.writtenAt > file.writtenAt
        if (mine != null && mine.id != theirs.id) return TwoMatches(mine, theirs, isNewer)
        if (mine == null || isNewer) file.replaceWith(guest.file) else guest.delete()
        return null
    }

    /** Se queda con una de las dos y borra la otra. */
    @Synchronized
    fun keep(guest: SavedMatch, isGuest: Boolean) = if (isGuest) file.replaceWith(guest.file) else guest.delete()
}

/** La partida que tenía la cuenta y la que se jugaba sin ella. */
class TwoMatches(val account: LocalMatch, val guest: LocalMatch, val isGuestNewer: Boolean)
