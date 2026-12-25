package ovejasyladrillos.app.version

import com.sun.net.httpserver.HttpServer
import java.net.InetSocketAddress
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull

class UpdateTest {
    // El ejemplo de docs/arquitectura.md, con todos los campos.
    private val latest = """
        {
          "appVersion": "1.2.0",
          "versionCode": 12,
          "protocolVersion": 3,
          "protocoloAnteriorHasta": "2026-12-30T23:59:59Z",
          "apkUrl": "https://example.com/juego-v1.2.0.apk",
          "notas": "Arreglos en el comercio con la banca.",
          "publicadoEl": "2026-12-23"
        }
    """
    private val server = HttpServer.create(InetSocketAddress("127.0.0.1", 0), 0)
    private val url = "http://127.0.0.1:${server.address.port}/latest.json"

    @AfterTest
    fun stop() = server.stop(0)

    private fun serve(status: Int, body: String) {
        server.createContext("/latest.json") { exchange ->
            val bytes = body.toByteArray()
            exchange.sendResponseHeaders(status, bytes.size.toLong())
            exchange.responseBody.use { it.write(bytes) }
        }
        server.start()
    }

    @Test
    fun `avisa solo si la publicada es mas nueva`() {
        val update = Update("1.2.0", "Arreglos en el comercio con la banca.", "https://example.com/juego-v1.2.0.apk", protocol = 3, until = 1798675199000)
        assertEquals(update, Update.from(latest, installed = 11))
        assertEquals(update.copy(until = null), Update.from(latest.replace("2026-12-30", "nada"), installed = 11))
        assertNull(Update.from(latest, installed = 12))
        assertNull(Update.from(latest, installed = 13))
    }

    @Test
    fun `una descarga que no es segura no se ofrece`() {
        assertNull(Update.from(latest.replace("https://example", "http://example"), installed = 1))
    }

    @Test
    fun `la lee de internet`() {
        serve(200, latest)
        assertNotNull(Update.find(url, installed = 1))
    }

    @Test
    fun `si no se puede leer, no hay aviso ni error`() {
        assertNull(Update.find("", installed = 1))
        assertNull(Update.find("esto no es una direccion", installed = 1))
        // Todavía no contesta nadie.
        server.stop(0)
        assertNull(Update.find(url, installed = 1))
    }

    @Test
    fun `una respuesta con error no avisa`() {
        serve(404, latest)
        assertNull(Update.find(url, installed = 1))
    }

    @Test
    fun `algo que no se entiende tampoco`() {
        for (broken in listOf("", "<html></html>", "[]", "{}", """{"versionCode": 99}""", """{"versionCode": "muchas"}""")) {
            assertNull(runCatching { Update.from(broken, installed = 1) }.getOrNull(), broken)
        }
        serve(200, "<html></html>")
        assertNull(Update.find(url, installed = 1))
    }
}
