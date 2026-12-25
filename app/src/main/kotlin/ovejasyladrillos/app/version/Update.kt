package ovejasyladrillos.app.version

import java.net.HttpURLConnection
import java.net.URL
import java.time.Instant
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.int
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive

/** Una versión más nueva que la instalada, para bajar desde el navegador. */
data class Update(
    val name: String,
    val notes: String,
    val apkUrl: String,
    val protocol: Int,
    /** Hasta cuándo sirve la versión anterior de las reglas. */
    val until: Long? = null,
) {
    companion object {
        /** Lo que dice latest.json, si es más nuevo que [installed]. */
        fun from(latest: String, installed: Int): Update? {
            val fields = Json.parseToJsonElement(latest).jsonObject
            fun text(name: String) = fields.getValue(name).jsonPrimitive.content
            if (fields.getValue("versionCode").jsonPrimitive.int <= installed) return null
            val until = runCatching { Instant.parse(text("protocoloAnteriorHasta")).toEpochMilli() }.getOrNull()
            return Update(text("appVersion"), text("notas"), text("apkUrl"), fields.getValue("protocolVersion").jsonPrimitive.int, until).takeIf { it.apkUrl.startsWith("https://") }
        }

        /** Consulta [url]. Si no se puede leer, es como si no hubiera nada nuevo: la app abre igual. */
        fun find(url: String, installed: Int): Update? {
            if (url.isEmpty()) return null
            return runCatching { from(read(url), installed) }.getOrNull()
        }

        private fun read(url: String): String {
            val connection = URL(url).openConnection() as HttpURLConnection
            connection.connectTimeout = TIMEOUT
            connection.readTimeout = TIMEOUT
            connection.useCaches = false
            try {
                return connection.inputStream.bufferedReader().use { it.readText() }
            } finally {
                connection.disconnect()
            }
        }

        /** Para cuando hace falta actualizar y no se pudo leer cuál es la nueva. */
        const val DOWNLOADS = "https://github.com/sebasechazu/ovejas-y-ladrillos/releases/latest"

        private const val TIMEOUT = 5_000
    }
}
