package ovejasyladrillos.app.cuenta

import kotlin.test.Test
import kotlin.test.assertEquals
import ovejasyladrillos.app.partida.clockText

class ServerClockTest {
    private var now = 10_000L
    private val clock = ServerClock { now }

    private fun ask(serverTime: Long, trip: Long) {
        val sentAt = now
        now += trip
        clock.heard(serverTime, sentAt)
    }

    @Test
    fun `corrige un celular atrasado`() {
        assertEquals(now, clock.time())
        ask(serverTime = 70_100, trip = 200)
        assertEquals(70_200, clock.time())
        now += 5_000
        assertEquals(75_200, clock.time())
    }

    @Test
    fun `un pedido lento no arruina una buena medida`() {
        ask(serverTime = 70_100, trip = 200)
        ask(serverTime = 74_000, trip = 4_000)
        assertEquals(74_200, clock.time())
        // Si es lo único que hay, sirve.
        val other = ServerClock { now }
        other.heard(now + 60_000, now - 4_000)
        assertEquals(now + 62_000, other.time())
    }

    @Test
    fun `el reloj se escribe en minutos y segundos`() {
        assertEquals(listOf("5:00", "1:05", "0:01", "0:00", "0:00"), listOf(300_000L, 64_001L, 1L, 0L, -5_000L).map(::clockText))
        assertEquals(listOf("24 h", "17 h 20 min", "1 h", "59:59"), listOf(86_400_000L, 62_340_001L, 3_600_000L, 3_599_000L).map(::clockText))
    }
}
