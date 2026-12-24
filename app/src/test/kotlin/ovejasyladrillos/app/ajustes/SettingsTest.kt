package ovejasyladrillos.app.ajustes

import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue
import ovejasyladrillos.app.fakePreferences
import ovejasyladrillos.app.tablero.PLAYER_COLORS
import ovejasyladrillos.app.tablero.PlayerPalette
import ovejasyladrillos.app.tablero.playerPalette

class SettingsTest {
    private val saved = mutableMapOf<String, Any?>()
    private val store = fakePreferences(saved)

    @AfterTest
    fun restore() {
        playerPalette = PlayerPalette.STANDARD
    }

    @Test
    fun `arranca con lo de siempre`() {
        val settings = Settings(store)
        assertEquals(PlayerPalette.STANDARD, settings.palette)
        assertFalse(settings.isTextLarge)
        assertTrue(settings.isSoundOn)
        assertEquals(Settings.MAX_VOLUME, settings.volume)
    }

    @Test
    fun `lo elegido sigue la proxima vez`() {
        Settings(store).apply {
            palette = PlayerPalette.COLORBLIND
            isTextLarge = true
            isSoundOn = false
            volume = 4
        }
        playerPalette = PlayerPalette.STANDARD
        val settings = Settings(store)
        assertEquals(PlayerPalette.COLORBLIND, settings.palette)
        assertEquals(PlayerPalette.COLORBLIND.choices.take(4).map { it.color }, PLAYER_COLORS)
        assertTrue(settings.isTextLarge)
        assertFalse(settings.isSoundOn)
        assertEquals(4, settings.volume)
    }

    @Test
    fun `algo guardado que no se entiende no rompe nada`() {
        saved += mapOf("paleta" to "OTRA", "volumen" to 99)
        val settings = Settings(store)
        assertEquals(PlayerPalette.STANDARD, settings.palette)
        assertEquals(Settings.MAX_VOLUME, settings.volume)
    }
}
