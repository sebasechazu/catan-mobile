package ovejasyladrillos.app.perfil

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import java.io.File
import ovejasyladrillos.core.FinishedGame
import ovejasyladrillos.core.PlayerHistory

/** Las partidas terminadas en este celular. De acá salen las estadísticas. */
class SavedHistory(folder: File) {
    private val file = File(folder, "historial.json")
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
            history = PlayerHistory.fromJson(file.readText())
        } catch (_: Exception) {
            file.renameTo(File(file.path + ".rota"))
        }
    }

    /** Escribe aparte y después reemplaza: un corte a la mitad no rompe lo anterior. */
    @Synchronized
    fun add(game: FinishedGame) {
        load()
        val next = history + game
        if (next == history) return
        history = next
        val written = File(file.path + ".nueva")
        written.writeText(next.toJson())
        written.renameTo(file)
    }
}
