package ovejasyladrillos.app.tablero

import dev.romainguy.kotlin.math.Float3
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class ShadowsTest {
    @Test
    fun `la sombra se aleja del sol segun la altura`() {
        assertEquals(Point(1f, 2f), Float3(1f, 0.2f, 2f).shadowAt(0.2f))
        val shadow = Float3(1f, 1.2f, 2f).shadowAt(0.2f)
        assertEquals(1f + SUN.x, shadow.x, 1e-5f)
        assertEquals(2f + SUN.z, shadow.z, 1e-5f)
    }

    @Test
    fun `la sombra de un terreno no se sale de su hexagono`() {
        assertEquals(Point(0.3f, 0.2f), Point(0.3f, 0.2f).insideHexagon(0.74f))
        assertEquals(0.74f, Point(3f, 0f).insideHexagon(0.74f).x, 1e-5f)
    }

    @Test
    fun `el contorno deja afuera los puntos de adentro`() {
        val corners = listOf(Point(0f, 0f), Point(1f, 0f), Point(1f, 1f), Point(0f, 1f))
        val hull = convexHull(corners + Point(0.5f, 0.5f) + Point(0.5f, 0f))
        assertEquals(corners.toSet(), hull.toSet())
        assertTrue(hull.size == 4)
    }
}
