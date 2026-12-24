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

/** Lo que se consiguió al terminar la partida [gameId]. [level] está si se subió de nivel. */
data class News(val gameId: String, val level: Int?, val achievements: List<Achievement>) {
    companion object {
        /** Lo que cambió de [before] a [after], o nada. */
        fun of(before: PlayerHistory, after: PlayerHistory): News? {
            val level = after.level.number.takeIf { it > before.level.number }
            val achievements = (after.achievements - before.achievements).toList()
            return if (level == null && achievements.isEmpty()) null else News(after.games.last().id, level, achievements)
        }
    }
}

/** Las partidas terminadas en este celular. De acá salen las estadísticas. */
class SavedHistory(folder: File) {
    private val file = File(folder, "historial.json")
    private var isLoaded = false

    var history by mutableStateOf(PlayerHistory())
        private set

    /** Lo nuevo de la última partida anotada. */
    var news by mutableStateOf<News?>(null)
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

    /** Escribe aparte y después reemplaza: un corte a la mitad no rompe lo anterior. */
    @Synchronized
    fun add(game: FinishedGame) {
        load()
        val current = history
        val next = current + game
        if (next == current) return
        val written = File(file.path + ".nueva")
        written.writeText(next.toJson())
        if (!written.renameTo(file)) {
            written.copyTo(file, overwrite = true)
            written.delete()
        }
        Snapshot.withMutableSnapshot {
            news = News.of(current, next)
            history = next
        }
    }
}
