package ovejasyladrillos.app.tablero

import kotlin.math.abs
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class AmbienceTest {
    private val times = List(400) { it * 0.5f }

    @Test
    fun `la orilla se mueve poco y no deja la arena sin espuma`() {
        // El hexágono más lejano llega a unas 5 unidades del medio, y la espuma sobresale 0,06 de la arena.
        assertTrue(times.all { abs(shorePose(it).scale.x - 1f) * 5f < 0.06f })
        assertTrue(times.all { shorePose(it).scale.y == 1f })
    }

    @Test
    fun `las olas van a destiempo y nunca saltan del agua`() {
        assertTrue(times.all { time -> (0..2).all { wavePose(it, time).position.y <= 0f } })
        assertTrue(abs(wavePose(0, 1f).position.y - wavePose(1, 1f).position.y) > 0.01f)
    }

    @Test
    fun `las nubes avanzan parejo y vuelven a empezar`() {
        for (cloud in 0..3) {
            assertTrue(times.all { abs(cloudX(cloud, it)) <= CLOUD_TRIP / 2 })
            assertTrue(times.zipWithNext().count { (a, b) -> cloudX(cloud, b) < cloudX(cloud, a) } <= 2)
        }
        assertEquals(CLOUD_TRIP / 4, cloudX(1, 0f) - cloudX(0, 0f), 0.01f)
    }
}
