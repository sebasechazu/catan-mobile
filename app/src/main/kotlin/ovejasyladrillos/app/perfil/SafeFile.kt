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

    /** Cuándo se escribió por última vez, o 0 si no está. */
    val writtenAt: Long
        get() = file.lastModified()

    /** Pasa a tener lo de [other], que deja de existir. */
    fun replaceWith(other: SafeFile) = other.file.moveTo(file)

    fun delete() {
        file.delete()
    }

    /** Escribe aparte y después reemplaza. */
    fun write(text: String) {
        val written = File(file.path + ".nueva")
        written.writeText(text)
        written.moveTo(file)
    }

    private fun File.moveTo(target: File) {
        if (renameTo(target)) return
        copyTo(target, overwrite = true)
        delete()
    }
}
