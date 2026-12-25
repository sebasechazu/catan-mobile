package ovejasyladrillos.app.avisos

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlinx.serialization.json.Json
import ovejasyladrillos.core.Notice
import ovejasyladrillos.core.NoticeKind

class NoticeTextTest {
    private val turn = Notice(NoticeKind.TURN, "g", others = listOf("Beto", "Caro", "Turco"), isByTurns = true, endsAt = 24 * 3_600_000L)

    @Test
    fun `dice que pasa, con quien y cuanto queda`() {
        assertEquals("Es tu turno", turn.title)
        assertEquals("En la partida con Beto, Caro y Turco. Quedan 24 h.", turn.body(0))
        val discard = turn.copy(kind = NoticeKind.DISCARD, others = listOf("Beto"))
        assertEquals("Salió un 7 en la partida con Beto. Quedan 23 h 30 min.", discard.body(1_800_000))
        assertEquals("Beto te ofrece un cambio", turn.copy(kind = NoticeKind.OFFER, who = "Beto").title)
        val invite = Notice(NoticeKind.INVITE, "g", "Beto")
        assertEquals("Beto te invita a jugar", invite.title)
        assertEquals("En vivo, con 5 minutos por turno.", invite.body(0))
        assertEquals("Por turnos, con 24 horas cada uno.", invite.copy(isByTurns = true).body(0))
        assertEquals("Beto quiere seguir la partida", invite.copy(kind = NoticeKind.RESUME).title)
    }

    @Test
    fun `uno de una version mas nueva no la rompe`() {
        assertEquals(turn, parseNotice(Json.encodeToString(turn)))
        assertEquals(Notice(NoticeKind.TURN, "g"), parseNotice("""{"kind":"TURN","id":"g","nuevo":1}"""))
        assertNull(parseNotice("""{"kind":"OTRO","id":"g"}"""))
        assertNull(parseNotice("cualquier cosa"))
        assertNull(parseNotice(null))
    }

    @Test
    fun `O16 con la app a la vista solo avisa de otra partida por turnos`() {
        val live = turn.copy(isByTurns = false)
        val invite = turn.copy(kind = NoticeKind.INVITE)
        for (notice in listOf(turn, live, invite)) assertTrue(Watching(isVisible = false, game = "g").needs(notice))
        assertFalse(Watching(true, "g").needs(turn))
        assertFalse(Watching(true, null).needs(turn))
        assertTrue(Watching(true, "otra").needs(turn))
        assertTrue(Watching(true, Watching.ALONE).needs(turn))
        assertFalse(Watching(true, "otra").needs(live))
        assertFalse(Watching(true, "otra").needs(invite))
    }
}
