package ovejasyladrillos.server

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlinx.coroutines.runBlocking
import ovejasyladrillos.core.Chat
import ovejasyladrillos.core.GameConfig
import ovejasyladrillos.core.PlayResult
import ovejasyladrillos.core.SeededRng

class ChatServiceTest {
    private var now = 1_000_000L
    private val store = MemoryGameStore()
    private val chats = MemoryChatStore()
    private val games = GameService(store, SeededRng(1))
    private val chat = ChatService(chats, store) { now }

    private fun test(block: suspend () -> Unit) = runBlocking {
        games.create("g", GameConfig(), named(listOf("ana", "beto", "caro")), bots("Yorch"))
        block()
    }

    @Test
    fun `A07 un mensaje les llega a todos los que juegan y a nadie mas`() = test {
        assertEquals(ChatResult.SENT, chat.send("g", "ana", "1", "Hola"))
        assertEquals(ChatResult.SENT, chat.send("g", "beto", "1", "¡Qué suerte!"))
        for (uid in listOf("ana", "beto", "caro")) assertEquals(listOf("Hola", "¡Qué suerte!"), chats.seenBy("g", uid))
        assertEquals(ChatResult.NOT_PLAYING, chat.send("g", "intruso", "1", "Hola"))
        assertEquals(ChatResult.NOT_PLAYING, chat.send("g", "Yorch", "1", "Hola"))
        assertEquals(ChatResult.NOT_PLAYING, chat.send("otra", "ana", "1", "Hola"))
        assertEquals(emptyList(), chats.seenBy("g", "intruso"))
        assertEquals(2, chats.seenBy("g", "ana").size)
    }

    @Test
    fun `A07 un mensaje reenviado aparece una sola vez`() = test {
        repeat(Chat.MAX_IN_WINDOW + 2) { assertEquals(ChatResult.SENT, chat.send("g", "ana", "1", "Hola")) }
        assertEquals(listOf("Hola"), chats.seenBy("g", "beto"))
    }

    @Test
    fun `O04 quien quedo mirando sigue en el chat`() = test {
        assertIs<PlayResult.Accepted>(games.abandon("g", "ana"))
        assertEquals(ChatResult.SENT, chat.send("g", "ana", "1", "Los miro"))
        assertEquals(ChatResult.SENT, chat.send("g", "beto", "1", "Dale"))
        assertEquals(listOf("Los miro", "Dale"), chats.seenBy("g", "ana"))
        assertEquals(listOf("Los miro", "Dale"), chats.seenBy("g", "beto"))
    }

    @Test
    fun `nadie puede llenar el chat, y quedan los ultimos mensajes`() = test {
        repeat(Chat.MAX_IN_WINDOW) { assertEquals(ChatResult.SENT, chat.send("g", "ana", "$it", "$it")) }
        assertEquals(ChatResult.TOO_MANY, chat.send("g", "ana", "x", "x"))
        // El límite es de cada uno, y pasa solo.
        assertEquals(ChatResult.SENT, chat.send("g", "beto", "x", "x"))
        now += Chat.WINDOW
        repeat(Chat.MAX_KEPT) {
            assertEquals(ChatResult.SENT, chat.send("g", "ana", "n$it", "n$it"))
            now += Chat.WINDOW
        }
        assertEquals(List(Chat.MAX_KEPT) { "n$it" }, chats.seenBy("g", "caro"))
    }

    @Test
    fun `O31 lo que dijo quien elimina la cuenta se borra, y no recibe nada mas`() = test {
        chat.send("g", "ana", "1", "Hola")
        chat.send("g", "beto", "1", "Chau")
        chat.forget("ana")
        games.forget("ana")
        assertEquals(listOf("Chau"), chats.seenBy("g", "beto"))
        val seen = chats.seenBy("g", "ana")
        assertEquals(ChatResult.SENT, chat.send("g", "beto", "2", "¿Quién queda?"))
        assertEquals(seen, chats.seenBy("g", "ana"))
        assertEquals(ChatResult.NOT_PLAYING, chat.send("g", "ana", "2", "Volví"))
    }
}
