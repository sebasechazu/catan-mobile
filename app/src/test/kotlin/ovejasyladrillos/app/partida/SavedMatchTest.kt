package ovejasyladrillos.app.partida

import java.io.File
import kotlin.io.path.createTempDirectory
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue
import ovejasyladrillos.core.GameConfig

class SavedMatchTest {
    private val folder: File = createTempDirectory().toFile()
    private val guest = SavedMatch(folder)
    private val ana = SavedMatch(folder, "ana")
    private val beto = SavedMatch(folder, "beto")

    private fun SavedMatch.start(vararg rivals: String) = LocalMatch.start(GameConfig(), rivals.toList()).also { save(it.toJson()) }.id
    private fun age(name: String) = assertTrue(File(folder, name).setLastModified(1_000_000))

    @AfterTest
    fun clean() {
        folder.deleteRecursively()
    }

    @Test
    fun `cada cuenta y quien juega sin cuenta tienen su partida`() {
        val ids = listOf(guest.start("Yorch"), ana.start("Turco"), beto.start("Yorch", "Turco"))
        assertEquals(ids, listOf(SavedMatch(folder), SavedMatch(folder, "ana"), SavedMatch(folder, "beto")).map { it.load()?.id })
        ana.delete()
        assertNull(ana.load())
        assertEquals(ids[0], guest.load()?.id)
        assertEquals(ids[2], beto.load()?.id)
    }

    @Test
    fun `al entrar con una cuenta la partida pasa a ella, y a la siguiente cuenta no le llega nada`() {
        val id = guest.start("Yorch")
        assertNull(ana.takeFrom(guest))
        assertEquals(id, ana.load()?.id)
        assertNull(guest.load())
        assertNull(beto.takeFrom(guest))
        assertNull(beto.load())
        // Volver a entrar no cambia nada.
        assertNull(ana.takeFrom(guest))
        assertEquals(id, ana.load()?.id)
    }

    @Test
    fun `si la cuenta ya tenia otra se elige, y hasta entonces siguen las dos`() {
        for (isGuest in listOf(true, false)) {
            val mine = ana.start("Turco")
            age("partida-ana.json")
            val theirs = guest.start("Yorch")
            repeat(2) {
                val two = assertNotNull(ana.takeFrom(guest))
                assertEquals(listOf(mine, theirs), listOf(two.account.id, two.guest.id))
                assertTrue(two.isGuestNewer)
            }
            ana.keep(guest, isGuest)
            assertEquals(if (isGuest) theirs else mine, ana.load()?.id)
            assertNull(guest.load())
        }
    }

    @Test
    fun `si es la misma partida queda la mas avanzada sin preguntar`() {
        val match = LocalMatch.start(GameConfig(), listOf("Yorch"), 1)
        ana.save(match.toJson())
        age("partida-ana.json")
        val command = match.nextCommand() ?: assertNotNull(ovejasyladrillos.core.Bot.nextCommand(match.view))
        assertNull(match.play(command))
        guest.save(match.toJson())
        assertNull(ana.takeFrom(guest))
        assertEquals(match.toJson(), ana.load()?.toJson())
        assertNull(guest.load())
    }

    @Test
    fun `una que no se entiende no tapa a la otra`() {
        File(folder, "partida-ana.json").writeText("{rota")
        val id = guest.start("Yorch")
        assertNull(ana.takeFrom(guest))
        assertEquals(id, ana.load()?.id)
        assertTrue(File(folder, "partida-ana.json.rota").exists())
    }
}
