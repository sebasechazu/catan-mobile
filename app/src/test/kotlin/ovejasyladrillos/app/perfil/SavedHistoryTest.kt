package ovejasyladrillos.app.perfil

import java.io.File
import kotlin.io.path.createTempDirectory
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import ovejasyladrillos.core.Achievement
import ovejasyladrillos.core.FinishedGame
import ovejasyladrillos.core.PlayerHistory
import ovejasyladrillos.core.PlayerStats

class SavedHistoryTest {
    private val folder: File = createTempDirectory().toFile()
    private val game = FinishedGame("a", playerCount = 4, won = true, points = 10, victoryCards = 1, PlayerStats(stolen = 3))

    @AfterTest
    fun clean() {
        folder.deleteRecursively()
    }

    private fun load() = SavedHistory(folder).apply { load() }.history

    @Test
    fun `lo que se anota sigue la proxima vez, una sola vez`() {
        assertEquals(PlayerHistory(), load())
        SavedHistory(folder).add(game)
        SavedHistory(folder).add(game)
        SavedHistory(folder).add(game.copy(id = "b"))
        assertEquals(listOf("a", "b"), load().games.map { it.id })
    }

    @Test
    fun `un archivo roto no se pisa`() {
        File(folder, "historial.json").writeText("{roto")
        SavedHistory(folder).add(game)
        assertEquals(listOf(game), load().games)
        assertEquals("{roto", File(folder, "historial.json.rota").readText())
    }

    @Test
    fun `avisa lo nuevo una sola vez`() {
        val first = PlayerHistory(listOf(game))
        assertEquals(News(level = 2, listOf(Achievement.FIRST_COLONY, Achievement.MINIMALIST)), first.newsFrom("a"))
        assertNull((first + game.copy(id = "b", won = false)).newsFrom("b"))
        assertNull(first.newsFrom("otra"))
    }

    @Test
    fun `lo online se junta con lo que manda el servidor y va aparte`() {
        val online = SavedHistory(folder, "historial-ana.json")
        online.add(game.copy(id = "x", online = true))
        online.add(PlayerHistory(listOf("w", "x").map { game.copy(id = it, online = true) }))
        assertEquals(setOf("w", "x"), online.history.games.map { it.id }.toSet())
        assertEquals(2, online.history.games.size)
        assertEquals(PlayerHistory(), load())
    }
}
