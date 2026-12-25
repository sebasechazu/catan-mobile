package ovejasyladrillos.app.perfil

import java.io.File
import java.io.IOException
import kotlin.io.path.createTempDirectory
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertNull
import kotlinx.coroutines.runBlocking
import ovejasyladrillos.core.AccountProgress
import ovejasyladrillos.core.FinishedGame
import ovejasyladrillos.core.PlayerHistory
import ovejasyladrillos.core.PlayerProgress
import ovejasyladrillos.core.PlayerStats
import ovejasyladrillos.core.ProgressUpload

class AccountHistoryTest {
    private val folder: File = createTempDirectory().toFile()
    private var now = 0L
    private val guest = SavedHistory(folder)
    private fun account(uid: String = "ana") = AccountHistory(folder, uid) { now }.apply { load() }

    /** Un servidor de mentira con las reglas de verdad. */
    private var server = AccountProgress()
    private var requests = 0
    private var day = 1L
    private val send: suspend (ProgressUpload) -> PlayerProgress = {
        requests++
        server = server.after(it, day)
        PlayerProgress(server.history, server.pendingXp)
    }

    private fun game(id: String) = FinishedGame(id, playerCount = 3, won = true, points = 10, victoryCards = 0, PlayerStats())

    @AfterTest
    fun clean() {
        folder.deleteRecursively()
    }

    @Test
    fun `A12 lo del invitado pasa a la cuenta, y si se corta sigue en el celular`() = runBlocking {
        val account = account()
        for (id in listOf("a", "b", "c")) guest.add(game(id))
        assertFailsWith<IOException> { account.sync(guest) { throw IOException() } }
        // Llegó, pero la respuesta no.
        assertFailsWith<IOException> { account.sync(guest) { send(it); throw IOException() } }
        assertEquals(3, guest.history.games.size)
        assertEquals(PlayerProgress(guest.history, pendingXp = 300), account.progress(guest.history))
        account.sync(guest, send)
        assertEquals(PlayerHistory(), guest.history)
        assertEquals(300 to 3, account.progress(guest.history).let { it.xp to it.history.games.size })
        assertEquals(account.progress(PlayerHistory()), account().progress(PlayerHistory()))
    }

    @Test
    fun `O19 lo jugado con la cuenta se manda una vez y lo que sobra queda pendiente`() = runBlocking {
        val account = account()
        for (id in listOf("a", "b", "c")) account.add(game(id))
        assertEquals(0 to 300, account.progress(PlayerHistory()).let { it.xp to it.pendingXp })
        // Se cerró la app sin internet: lo que falta mandar sigue anotado, y es de esa cuenta.
        assertEquals(setOf("a", "b", "c"), account().unsent)
        assertEquals(emptySet(), account("beto").unsent)
        account.sync(guest, send)
        assertEquals(emptySet(), account.unsent)
        assertEquals(200 to 100, account.progress(PlayerHistory()).let { it.xp to it.pendingXp })
        account.sync(guest, send)
        assertEquals(1, requests)
        now += 60_000
        day++
        account.sync(guest, send)
        assertEquals(300 to 0, account.progress(PlayerHistory()).let { it.xp to it.pendingXp })
    }

    @Test
    fun `una partida que termina mientras se manda no se pierde`() = runBlocking {
        val account = account()
        account.add(game("a"))
        account.sync(guest) { send(it).also { account.add(game("b")) } }
        assertEquals(setOf("b"), account.unsent)
        assertEquals(100 to 100, account.progress(PlayerHistory()).let { it.xp to it.pendingXp })
    }

    @Test
    fun `una partida sin acreditar no sube de nivel`() {
        val history = PlayerHistory(listOf(game("a"), game("b"), game("c")))
        assertEquals(3, PlayerProgress(history).newsFrom("c")?.level)
        assertNull(PlayerProgress(history, pendingXp = 100).newsFrom("c"))
    }
}
