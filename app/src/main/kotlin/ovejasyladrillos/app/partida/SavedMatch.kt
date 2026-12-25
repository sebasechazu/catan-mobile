package ovejasyladrillos.app.partida

import android.util.Log
import java.io.File

/** La única partida contra la compu guardada en el celular. */
class SavedMatch(folder: File) {
    private val file = File(folder, "partida.json")

    /** La partida, o nada si no hay o si no se puede leer. */
    fun load(): LocalMatch? = try {
        if (file.exists()) LocalMatch.fromJson(file.readText()) else null
    } catch (e: Exception) {
        Log.w("Partida", "No se pudo leer la partida guardada", e)
        null
    }

    /** Escribe aparte y después reemplaza: un corte a la mitad no rompe la anterior. */
    @Synchronized
    fun save(json: String) {
        val next = File(file.path + ".nueva")
        next.writeText(json)
        next.renameTo(file)
    }

    @Synchronized
    fun delete() {
        file.delete()
    }
}
