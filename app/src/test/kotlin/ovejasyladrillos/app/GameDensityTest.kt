package ovejasyladrillos.app

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class GameDensityTest {
    @Test
    fun `en cualquier pantalla entra lo que el juego necesita y la letra no se agranda`() {
        // Celulares comunes, uno chico, uno muy largo y una tablet.
        for ((width, height) in listOf(2400 to 1080, 1920 to 1080, 1280 to 720, 2520 to 1080, 2560 to 1600)) {
            val density = gameDensity(width, height)
            assertEquals(1f, density.fontScale)
            assertTrue(width / density.density >= 799.9f, "$width x $height queda angosta")
            assertTrue(height / density.density >= 410.9f, "$width x $height queda baja")
        }
    }
}
