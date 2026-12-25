package ovejasyladrillos.app.partida

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import ovejasyladrillos.app.version.OutdatedException
import ovejasyladrillos.core.ChatLog
import ovejasyladrillos.core.ChatMessage
import ovejasyladrillos.core.ChatRequest

class GameChatTest {
    private val sent = mutableListOf<ChatRequest>()
    private var answer: () -> Boolean = { true }
    private val chat = GameChat(me = 1, CoroutineScope(Dispatchers.Unconfined)) {
        sent += it
        answer()
    }

    private fun from(seat: Int, id: String) = ChatMessage(id, seat, "mensaje $id", at = 0)

    @Test
    fun `un mensaje figura como enviado recien cuando vuelve`() {
        assertTrue(chat.say("  Hola "))
        assertEquals("Hola", sent.single().text)
        assertEquals(listOf(Unsent(sent.single())), chat.unsent.toList())
        chat.receive(ChatLog(listOf(ChatMessage(sent.single().id, 1, "Hola", 0))))
        assertEquals(emptyList(), chat.unsent.toList())
        assertEquals(1, chat.messages.size)
        assertFalse(chat.say("   "))
        assertEquals(1, sent.size)
    }

    @Test
    fun `lo que no salio lo dice, y al reintentar no se duplica`() {
        answer = { false }
        chat.say("Hola")
        val failed = chat.unsent.single()
        assertTrue(failed.failed)
        assertNotNull(chat.problem)
        answer = { true }
        chat.retry(failed)
        assertEquals(listOf(failed.copy(failed = false)), chat.unsent.toList())
        assertNull(chat.problem)
        assertEquals(1, sent.map { it.id }.toSet().size)
    }

    @Test
    fun `con una app vieja no insiste`() {
        answer = { throw OutdatedException() }
        chat.say("Hola")
        assertEquals(1, sent.size)
        assertTrue(chat.unsent.single().failed)
    }

    @Test
    fun `avisa solo lo que dicen los demas con la partida abierta`() {
        chat.receive(ChatLog(listOf(from(0, "a"))))
        assertNull(chat.heard)
        assertEquals(0, chat.unread)
        val now = listOf(from(0, "a"), from(1, "b"), from(2, "a"), from(0, "c"))
        chat.receive(ChatLog(now))
        assertEquals(now.last(), chat.heard)
        assertEquals(2, chat.unread)
        chat.receive(ChatLog(now))
        assertEquals(2, chat.unread)
        chat.markRead()
        assertEquals(0, chat.unread)
    }
}
