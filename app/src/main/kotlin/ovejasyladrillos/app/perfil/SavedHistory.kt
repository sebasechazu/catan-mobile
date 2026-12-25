package ovejasyladrillos.app.perfil

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshots.Snapshot
import java.io.File
import ovejasyladrillos.core.Achievement
import ovejasyladrillos.core.FinishedGame
import ovejasyladrillos.core.PlayerHistory
import ovejasyladrillos.core.achievements
import ovejasyladrillos.core.level

/** Lo que se consiguió con una partida. [level] está si se subió de nivel. */
data class News(val level: Int?, val achievements: List<Achievement>)

/** Lo que cambió con la partida [gameId], o nada. */
fun PlayerHistory.newsFrom(gameId: String): News? {
    val before = PlayerHistory(games.filter { it.id != gameId })
    val level = level.number.takeIf { it > before.level.number }
    val achievements = (achievements - before.achievements).toList()
    return if (level == null && achievements.isEmpty()) null else News(level, achievements)
}

/**
 * Partidas terminadas, guardadas en el celular. De acá salen las estadísticas. Las que se jugaron contra la compu están
 * solo acá; de las online de una cuenta, que van en otro archivo, es una copia de lo que tiene el servidor.
 */
class SavedHistory(folder: File, name: String = "historial.json") {
    private val file = File(folder, name)
    private var isLoaded = false

    var history by mutableStateOf(PlayerHistory())
        private set

    /** Lee lo guardado. Si no se puede leer, lo deja aparte en vez de pisarlo. */
    @Synchronized
    fun load() {
        if (isLoaded) return
        isLoaded = true
        if (!file.exists()) return
        try {
            val loaded = PlayerHistory.fromJson(file.readText())
            Snapshot.withMutableSnapshot { history = loaded }
        } catch (_: Exception) {
            file.renameTo(File(file.path + ".rota"))
        }
    }

    fun add(game: FinishedGame) = add(PlayerHistory(listOf(game)))

    /** Escribe aparte y después reemplaza: un corte a la mitad no rompe lo anterior. */
    @Synchronized
    fun add(games: PlayerHistory) {
        load()
        val next = history + games
        if (next == history) return
        val written = File(file.path + ".nueva")
        written.writeText(next.toJson())
        if (!written.renameTo(file)) {
            written.copyTo(file, overwrite = true)
            written.delete()
        }
        Snapshot.withMutableSnapshot { history = next }
    }
}
