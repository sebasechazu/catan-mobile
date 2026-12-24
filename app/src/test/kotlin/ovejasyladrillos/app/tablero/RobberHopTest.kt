package ovejasyladrillos.app.tablero

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class RobberHopTest {
    private val from = Point(0f, 0f)

    private fun landings(to: Point): Int =
        (0..600).map { robberHop(from, to, it / 600f).second }.zipWithNext().zipWithNext()
            .count { (a, b) -> a.second < a.first && b.second > b.first } + 1

    @Test
    fun `sale y llega apoyado en el piso`() {
        val to = Point(3f, 1.5f)
        for ((progress, place) in listOf(0f to from, 1f to to)) {
            val (point, height) = robberHop(from, to, progress)
            assertEquals(place, point)
            assertTrue(height < 0.001f)
        }
    }

    @Test
    fun `da dos saltitos si va cerca y tres si va lejos`() {
        assertEquals(2, landings(Point(1.7f, 0f)))
        assertEquals(3, landings(Point(6f, 3f)))
    }
}
