package ovejasyladrillos.server

import java.net.URI
import java.net.http.HttpClient
import java.net.http.HttpRequest
import java.net.http.HttpResponse
import java.util.Base64
import java.util.UUID
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlinx.coroutines.runBlocking
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable

/** Contra el emulador de Realtime Database, con las reglas de `database.rules.json`. */
@EnabledIfEnvironmentVariable(named = "FIREBASE_DATABASE_EMULATOR_HOST", matches = ".+")
class RealtimePresenceStoreTest {
    private val store = RealtimePresenceStore.fromEnvironment(PROJECT)
    private val room = "sala-" + UUID.randomUUID()
    private val http = HttpClient.newHttpClient()

    /** Lo que contesta la base a una app con la cuenta de [uid]. */
    private fun app(uid: String?, method: String, path: String, body: String? = null): Int {
        val auth = uid?.let { "&auth=" + token(it) }.orEmpty()
        val url = "http://${System.getenv("FIREBASE_DATABASE_EMULATOR_HOST")}/$path.json?ns=$PROJECT-default-rtdb$auth"
        val publisher = body?.let(HttpRequest.BodyPublishers::ofString) ?: HttpRequest.BodyPublishers.noBody()
        return http.send(HttpRequest.newBuilder(URI(url)).method(method, publisher).build(), HttpResponse.BodyHandlers.discarding()).statusCode()
    }

    private fun token(uid: String): String {
        val now = System.currentTimeMillis() / 1_000
        fun part(json: String) = Base64.getUrlEncoder().withoutPadding().encodeToString(json.toByteArray())
        return part("""{"alg":"none","typ":"JWT"}""") + "." + part(
            """{"iss":"https://securetoken.google.com/$PROJECT","aud":"$PROJECT","sub":"$uid","user_id":"$uid","iat":$now,"exp":${now + 3_600},"auth_time":$now,"firebase":{"sign_in_provider":"google.com"}}""",
        ) + "."
    }

    @Test
    fun `cada uno avisa solo lo suyo, y lo ven los de la sala`() = runBlocking {
        store.update(room, mapOf("uid-ana" to "ana", "uid-beto" to "beto"), emptyMap())
        assertEquals(200, app("uid-ana", "PUT", "presence/$room/ana/connections/c1", "true"))
        assertEquals(200, app("uid-ana", "PUT", "presence/$room/ana/lastSeenAt", """{".sv":"timestamp"}"""))
        assertEquals(200, app("uid-beto", "GET", "presence/$room"))
        assertEquals(mapOf("c1" to true), store.read(room)!!.getValue("ana").connections)
        assertEquals(setOf("ana"), store.read(room)!!.keys)

        assertEquals(401, app("uid-beto", "PUT", "presence/$room/ana/connections/c2", "true"))
        assertEquals(401, app("uid-ana", "PUT", "presence/$room/ana/lastSeenAt", "99999999999999"))
        assertEquals(401, app("uid-ana", "PUT", "presence/$room/ana/otro", "1"))
        for (uid in listOf("intruso", null)) {
            assertEquals(401, app(uid, "GET", "presence/$room"))
            assertEquals(401, app(uid, "PUT", "presence/$room/ana/connections/c3", "true"))
        }
        // Los uid no los lee nadie, y nadie se anota solo.
        assertEquals(401, app("uid-ana", "GET", "rooms/$room"))
        assertEquals(401, app("intruso", "PUT", "rooms/$room/intruso", "\"ana\""))
        assertEquals(401, app("uid-ana", "GET", "presence"))
    }

    @Test
    fun `O27 con dos celulares, cerrar uno no lo desconecta`() = runBlocking {
        suspend fun ana() = store.read(room)!!.getValue("ana")
        store.update(room, mapOf("uid-ana" to "ana"), emptyMap())
        app("uid-ana", "PUT", "presence/$room/ana/connections/c1", "true")
        app("uid-ana", "PUT", "presence/$room/ana/connections/c2", "true")
        app("uid-ana", "PUT", "presence/$room/ana/lastSeenAt", """{".sv":"timestamp"}""")
        app("uid-ana", "DELETE", "presence/$room/ana/connections/c1")
        val seen = ana().lastSeenAt!!
        assertEquals(false, ana().isAway(seen + 60_000))

        // Al cerrarse el último hay 30 segundos para volver.
        app("uid-ana", "DELETE", "presence/$room/ana/connections/c2")
        assertEquals(false, ana().isAway(seen + 29_000))
        assertEquals(true, ana().isAway(seen + 31_000))
    }

    @Test
    fun `al salir se borra lo suyo, y al cerrarse la sala no queda nada`() = runBlocking {
        store.update(room, mapOf("uid-ana" to "ana", "uid-beto" to "beto"), emptyMap())
        app("uid-ana", "PUT", "presence/$room/ana/connections/c1", "true")
        app("uid-beto", "PUT", "presence/$room/beto/connections/c1", "true")
        store.update(room, emptyMap(), mapOf("uid-beto" to "beto"))
        assertEquals(setOf("ana"), store.read(room)!!.keys)
        assertEquals(401, app("uid-beto", "GET", "presence/$room"))
        store.close(room)
        assertEquals(emptyMap(), store.read(room))
        assertEquals(401, app("uid-ana", "GET", "presence/$room"))
    }

    private companion object {
        const val PROJECT = "ovejas-y-ladrillos"
    }
}
