package ovejasyladrillos.server

import java.io.IOException
import java.time.Instant
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue
import kotlinx.coroutines.runBlocking

class VersionLimitTest {
    private val until = Instant.parse("2027-01-08T00:00:00Z").toEpochMilli()
    private var now = until
    private var protocol = 3
    private var isDown = false
    private var reads = 0
    private val limit = VersionLimit(3, { now }) {
        reads++
        if (isDown) throw IOException("No contesta")
        """{"appVersion":"1.0.0","protocolVersion":$protocol,"protocoloAnteriorHasta":"2027-01-08T00:00:00Z"}"""
    }

    @Test
    fun `O15 el plazo se cumple en la hora publicada, sin leerlo cada vez`() = runBlocking {
        now = until - 60_000
        assertFalse(limit.isOver())
        now = until - 1
        assertFalse(limit.isOver())
        now = until
        assertTrue(limit.isOver())
        assertEquals(1, reads)
    }

    @Test
    fun `O15 hasta que se publica la version nueva no hay plazo`() = runBlocking {
        protocol = 2
        assertFalse(limit.isOver())
        protocol = 3
        now += 10 * 60_000
        assertTrue(limit.isOver())
    }

    @Test
    fun `O15 si no se puede leer vale lo ultimo que se supo`() = runBlocking {
        isDown = true
        assertFalse(limit.isOver())
        isDown = false
        now += 10 * 60_000
        assertTrue(limit.isOver())
        isDown = true
        now += 10 * 60_000
        assertTrue(limit.isOver())
        assertEquals(3, reads)
    }
}
