package ovejasyladrillos.core

import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class PresenceTest {
    @Test
    fun `O27 alcanza con una conexion, y sin ninguna se espera 30 segundos`() {
        assertFalse(Presence(mapOf("a" to true), lastSeenAt = 0).isAway(now = 1_000_000))
        assertFalse(Presence(lastSeenAt = 1_000).isAway(now = 31_000))
        assertTrue(Presence(lastSeenAt = 1_000).isAway(now = 31_001))
        assertTrue(Presence().isAway(now = 0))
    }
}
