package ovejasyladrillos.app.perfil

import java.io.File

/** Un archivo que no se rompe con un corte a la mitad, y que si no se entiende queda aparte en vez de pisarse. */
internal class SafeFile(folder: File, name: String) {
    private val file = File(folder, name)

    fun <T> read(parse: (String) -> T): T? {
        if (!file.exists()) return null
        return try {
            parse(file.readText())
        } catch (_: Exception) {
            file.renameTo(File(file.path + ".rota"))
            null
        }
    }

    fun delete() {
        file.delete()
    }

    /** Escribe aparte y después reemplaza. */
    fun write(text: String) {
        val written = File(file.path + ".nueva")
        written.writeText(text)
        if (!written.renameTo(file)) {
            written.copyTo(file, overwrite = true)
            written.delete()
        }
    }
}
