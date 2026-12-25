package ovejasyladrillos.core

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class ChatTest {
    @Test
    fun `un mensaje queda en un renglon y no puede estar vacio ni ser muy largo`() {
        assertEquals("¿Quién vende arcilla?", Chat.clean("  ¿Quién \n\n vende\tarcilla? "))
        assertEquals("👍", Chat.clean("👍"))
        assertNull(Chat.clean(" \n "))
        assertEquals(Chat.MAX_LENGTH, Chat.clean("a".repeat(Chat.MAX_LENGTH))?.length)
        assertNull(Chat.clean("a".repeat(Chat.MAX_LENGTH + 1)))
    }

    @Test
    fun `las frases se pueden mandar como estan`() {
        assertEquals(8, Chat.PHRASES.toSet().size)
        for (phrase in Chat.PHRASES) assertEquals(phrase, Chat.clean(phrase))
    }
}
