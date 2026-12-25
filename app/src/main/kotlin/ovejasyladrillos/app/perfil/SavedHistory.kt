package ovejasyladrillos.app.perfil

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshots.Snapshot
import java.io.File
import ovejasyladrillos.core.Achievement
import ovejasyladrillos.core.FinishedGame
import ovejasyladrillos.core.Level
import ovejasyladrillos.core.PlayerHistory
import ovejasyladrillos.core.PlayerProgress
import ovejasyladrillos.core.achievements
import ovejasyladrillos.core.xp

/** Lo que se consiguió con una partida. [level] está si se subió de nivel. */
data class News(val level: Int?, val achievements: List<Achievement>)

/** Lo que cambió con la partida [gameId], o nada. */
fun PlayerProgress.newsFrom(gameId: String): News? {
    val game = history.games.find { it.id == gameId } ?: return null
    // De la última contra la compu es lo que falta acreditar; lo online entra siempre.
    val credited = if (game.online) game.xp else (game.xp - pendingXp).coerceAtLeast(0)
    val level = level.number.takeIf { it > Level.of(xp - credited).number }
    val achievements = (history.achievements - PlayerHistory(history.games - game).achievements).toList()
    return if (level == null && achievements.isEmpty()) null else News(level, achievements)
}

/** Las partidas que se terminaron en este celular sin cuenta. Al entrar con una pasan a ella, con [AccountHistory]. */
class SavedHistory(folder: File) {
    private val file = SafeFile(folder, "historial.json")
    private var isLoaded = false

    var history by mutableStateOf(PlayerHistory())
        private set

    @Synchronized
    fun load() {
        if (isLoaded) return
        isLoaded = true
        file.read(PlayerHistory::fromJson)?.let { Snapshot.withMutableSnapshot { history = it } }
    }

    @Synchronized
    fun add(game: FinishedGame) {
        load()
        save(history + game)
    }

    /** Las que ya están en una cuenta. */
    @Synchronized
    fun remove(games: List<FinishedGame>) = save(PlayerHistory(history.games - games.toSet()))

    private fun save(next: PlayerHistory) {
        if (next == history) return
        file.write(next.toJson())
        Snapshot.withMutableSnapshot { history = next }
    }
}
