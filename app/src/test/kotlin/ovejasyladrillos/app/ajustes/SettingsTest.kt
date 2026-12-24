package ovejasyladrillos.app.ajustes

import android.content.SharedPreferences
import java.lang.reflect.Proxy
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue
import ovejasyladrillos.app.tablero.PLAYER_COLORS
import ovejasyladrillos.app.tablero.PlayerPalette
import ovejasyladrillos.app.tablero.playerPalette

class SettingsTest {
    private val saved = mutableMapOf<String, Any?>()

    /** Las preferencias del celular, en memoria. */
    private val store = fake<SharedPreferences> { name, args ->
        if (name == "edit") editor else saved.getOrDefault(args[0] as String, args[1])
    }
    private val editor: SharedPreferences.Editor by lazy {
        fake { name, args ->
            if (name.startsWith("put")) saved[args[0] as String] = args[1]
            if (name == "apply") null else editor
        }
    }

    private inline fun <reified T> fake(crossinline answer: (String, Array<Any?>) -> Any?): T =
        Proxy.newProxyInstance(T::class.java.classLoader, arrayOf(T::class.java)) { _, method, args ->
            answer(method.name, args ?: emptyArray())
        } as T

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
        assertEquals(PlayerPalette.COLORBLIND.colors, PLAYER_COLORS)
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

    @Test
    fun `cada paleta tiene un color distinto por jugador`() {
        for (palette in PlayerPalette.entries) assertEquals(4, palette.colors.toSet().size)
    }
}
