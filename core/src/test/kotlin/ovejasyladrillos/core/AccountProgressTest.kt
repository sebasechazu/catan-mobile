package ovejasyladrillos.core

import kotlin.test.Test
import kotlin.test.assertEquals

class AccountProgressTest {
    /** Partidas ganadas contra la compu: 100 de experiencia cada una. */
    private fun games(vararg ids: String) = ids.map { FinishedGame(it, playerCount = 3, won = true, points = 10, victoryCards = 0, PlayerStats()) }

    private val AccountProgress.xp get() = PlayerProgress(history, pendingXp).xp

    @Test
    fun `O19 lo jugado se suma una sola vez`() {
        val once = AccountProgress().after(ProgressUpload(games = games("a", "b")), today = 10)
        assertEquals(200, once.xp)
        assertEquals(once, once.after(ProgressUpload(games = games("b", "a")), today = 10))
        assertEquals(once, once.after(ProgressUpload(), today = 11))
        assertEquals(once, once.after(ProgressUpload(games = games("a")), today = 11))
    }

    @Test
    fun `O19 pasados los 200 del dia el resto entra en los dias siguientes`() {
        var progress = AccountProgress().after(ProgressUpload(games = games("a", "b", "c", "d", "e")), today = 10)
        // Las partidas cuentan enseguida para los logros y las estadísticas.
        assertEquals(5, progress.history.wins)
        assertEquals(200 to 300, progress.xp to progress.pendingXp)
        progress = progress.after(ProgressUpload(games = games("f")), today = 10)
        assertEquals(200 to 400, progress.xp to progress.pendingXp)
        // Con el reloj atrasado no empieza otro día.
        assertEquals(progress, progress.after(ProgressUpload(), today = 9))
        progress = progress.after(ProgressUpload(), today = 11)
        assertEquals(400 to 200, progress.xp to progress.pendingXp)
        // Los días que no entra no se juntan.
        progress = progress.after(ProgressUpload(), today = 20)
        assertEquals(600 to 0, progress.xp to progress.pendingXp)
    }

    @Test
    fun `O19 lo online no gasta el tope`() {
        val online = AccountProgress(PlayerHistory(games("x", "y", "z").map { it.copy(online = true) }))
        assertEquals(375 + 200, online.after(ProgressUpload(games = games("a", "b", "c")), today = 10).xp)
    }

    @Test
    fun `A12 el primer invitado entra entero y se suma a lo que habia`() {
        val before = AccountProgress().after(ProgressUpload(games = games("a")), today = 10)
        val upload = ProgressUpload(guest = games("b", "c", "d", "e"), games = games("f"))
        val linked = before.after(upload, today = 10)
        assertEquals(600, linked.xp)
        assertEquals(0, linked.pendingXp)
        assertEquals(linked, linked.after(upload, today = 10))
    }

    @Test
    fun `A12 el segundo invitado entra con el tope`() {
        val first = AccountProgress().after(ProgressUpload(guest = games("a", "b", "c")), today = 10)
        assertEquals(300, first.xp)
        val second = first.after(ProgressUpload(guest = games("d", "e", "f")), today = 10)
        assertEquals(500 to 100, second.xp to second.pendingXp)
    }
}
