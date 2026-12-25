package ovejasyladrillos.app.sala

import java.io.IOException
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.json.Json
import ovejasyladrillos.core.GameConfig
import ovejasyladrillos.core.LobbyAction
import ovejasyladrillos.core.LobbyResponse
import ovejasyladrillos.core.LobbyResult
import ovejasyladrillos.core.LobbySeat
import ovejasyladrillos.core.LobbyView
import ovejasyladrillos.core.NewLobby
import ovejasyladrillos.core.PausedGame
import ovejasyladrillos.core.PlayerLook

class LobbiesTest {
    private fun lobby(id: String, you: Int?, expiresAt: Long = 100, hasStarted: Boolean = false) =
        LobbyView(id, GameConfig(), 3, emptyList(), emptyList(), you, expiresAt, hasStarted)

    private var answer: () -> LobbyResponse = { LobbyResponse(LobbyResult.OK, "a") }
    private val api = object : LobbyApi {
        override fun createLobby(token: String, lobby: NewLobby) = answer()
        override fun act(token: String, lobby: String, action: LobbyAction) = answer()
        override fun rematch(token: String, game: String) = answer()
        override fun findLobby(token: String, id: String): LobbyView? = null
    }

    private fun lobbies(vararg saved: LobbyView) = Lobbies(api, { flowOf(saved.toList()) }, now = { 50 }) { "token" }

    @Test
    fun `separa la sala propia de las invitaciones, y no muestra las vencidas ni las que empezaron`() = runBlocking {
        val lobbies = lobbies(
            lobby("vencida", you = 0, expiresAt = 50), lobby("empezada", you = 0, expiresAt = 200, hasStarted = true),
            lobby("mia", you = 1), lobby("vieja", you = null, expiresAt = 60), lobby("nueva", you = null, expiresAt = 70),
        )
        assertNull(lobbies.current)
        lobbies.listen("ana")
        assertEquals("mia", lobbies.current?.id)
        assertEquals("nueva", lobbies.invitation?.id)
    }

    @Test
    fun `avisa cuando empieza la sala donde esta, y no las viejas`() = runBlocking {
        val old = lobby("vieja", you = 0, hasStarted = true)
        val lobbies = Lobbies(api, { flowOf(listOf(old, lobby("a", 1)), listOf(old, lobby("a", 1, hasStarted = true))) }, { 50 }) { "token" }
        lobbies.listen("ana")
        assertEquals("a", lobbies.started?.id)
        assertNull(lobbies.current)
        // La que ya había empezado antes de mirar no avisa.
        assertNull(lobbies(old).apply { listen("ana") }.started)
    }

    @Test
    fun `O15 con la app vieja no se empieza nada, pero se puede salir`() = runBlocking {
        val lobbies = Lobbies(api, { flowOf(emptyList()) }, { 50 }, canStart = { false }) { "token" }
        assertFalse(lobbies.create(NewLobby(2, GameConfig(), PlayerLook(0, "SHEEP"))))
        assertFalse(lobbies.rematch("a"))
        assertFalse(lobbies.act(lobby("a", 1), LobbyAction.Start))
        assertTrue(lobbies.act(lobby("a", 1), LobbyAction.Leave))
    }

    @Test
    fun `O14 una partida en pausa no ocupa lugar, y avisa si otro quiere seguirla`() = runBlocking {
        val seats = listOf(LobbySeat("ana", 0), LobbySeat("beto", 1))
        fun paused(id: String, paused: PausedGame) = lobby(id, you = 0, hasStarted = true).copy(seats = seats, paused = paused)
        val proposed = PausedGame(closesAt = 900, "beto", proposedAt = 40)
        val lobbies = lobbies(paused("a", PausedGame(1_000)), paused("b", proposed), paused("c", PausedGame(800, "ana", 45)))
        lobbies.listen("ana")
        assertNull(lobbies.playing)
        assertEquals(listOf("c", "b", "a"), lobbies.paused.map { it.id })
        assertEquals("b", lobbies.proposal?.id)
        lobbies.dismiss(lobbies.proposal!!)
        assertNull(lobbies.proposal)

        val old = lobbies(paused("b", proposed.copy(proposedAt = 50 - PausedGame.PROPOSAL_LIFE)), lobby("d", you = 0, hasStarted = true))
        old.listen("ana")
        assertNull(old.proposal)
        assertEquals("d", old.playing?.id)
    }

    @Test
    fun `junta cada sala con su pausa`() {
        val game = lobby("a", 0, hasStarted = true)
        val paused = PausedGame(500, "beto", 3)
        val saved = listOf(Json.encodeToString(LobbyView.serializer(), game))
        assertEquals(listOf(game.copy(paused = paused)), FirestoreFeed.parse(saved, mapOf("a" to Json.encodeToString(PausedGame.serializer(), paused), "b" to "{}")))
        assertEquals(listOf(game), FirestoreFeed.parse(saved, emptyMap<String, String>()))
    }

    @Test
    fun `dice quien propone la revancha de esa partida`() = runBlocking {
        val open = lobby("b", you = null).copy(rematchOf = "a", seats = listOf(LobbySeat("beto", 0)))
        val lobbies = lobbies(open)
        lobbies.listen("ana")
        assertEquals("beto", lobbies.rematchHost("a"))
        assertNull(lobbies.rematchHost("c"))
    }

    @Test
    fun `dice cuanto falta para que se cierre`() {
        val minute = 60_000L
        assertEquals("Se cierra en 24 h", closingText(24 * 60 * minute))
        assertEquals("Se cierra en 24 h", closingText(24 * 60 * minute + 1))
        assertEquals("Se cierra en 2 h", closingText(61 * minute))
        assertEquals("Se cierra en 60 min", closingText(60 * minute))
        assertEquals("Se cierra en 1 min", closingText(1))
        assertEquals("Se cierra en 1 min", closingText(-5))
    }

    @Test
    fun `lo que no sale se explica`() = runBlocking {
        val lobbies = lobbies()
        assertTrue(lobbies.act(lobby("a", 0), LobbyAction.Start))
        assertNull(lobbies.problem)
        for (result in LobbyResult.entries - LobbyResult.OK) {
            answer = { LobbyResponse(result) }
            assertFalse(lobbies.act(lobby("a", 0), LobbyAction.Start))
            assertNotNull(lobbies.problem, "$result")
        }
        answer = { throw IOException() }
        assertFalse(lobbies.act(lobby("a", 0), LobbyAction.Start))
        assertEquals("No se pudo conectar. Fijate si tenés internet.", lobbies.problem)
        assertFalse(lobbies.isBusy)
    }

    @Test
    fun `una sala que no se entiende no rompe las demas`() {
        val good = lobby("a", 0)
        assertEquals(listOf(good), FirestoreFeed.parse(listOf("{}", null, 3, Json.encodeToString(LobbyView.serializer(), good))))
    }
}
