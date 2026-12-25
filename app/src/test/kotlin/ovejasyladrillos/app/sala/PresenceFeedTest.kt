package ovejasyladrillos.app.sala

import kotlin.test.Test
import kotlin.test.assertEquals
import ovejasyladrillos.core.Presence

class PresenceFeedTest {
    @Test
    fun `falta quien no se conecto nunca o se fue hace rato, y sin datos no falta nadie`() {
        val people = mapOf(
            "ana" to Presence(mapOf("x" to true)),
            "beto" to Presence(lastSeenAt = 50_000),
            "caro" to Presence(lastSeenAt = 90_000),
        )
        assertEquals(setOf("beto", "dani"), people.away(listOf("ana", "beto", "caro", "dani"), now = 100_000))
        assertEquals(emptySet(), null.away(listOf("ana"), now = 100_000))
    }
}
