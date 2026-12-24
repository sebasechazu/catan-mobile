package ovejasyladrillos.app.tablero

import androidx.compose.ui.graphics.luminance
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class PieceSymbolsTest {
    @Test
    fun `cada jugador tiene un simbolo distinto y de tamano parecido`() {
        val symbols = PLAYER_COLORS.indices.map(::playerSymbol)
        assertEquals(symbols.size, symbols.toSet().size)
        for (symbol in symbols) {
            val width = symbol.maxOf { it.x } - symbol.minOf { it.x }
            assertTrue(width in 1.6f..2.3f, "ancho $width")
        }
    }

    @Test
    fun `el simbolo contrasta con el color de la pieza`() {
        for (color in PlayerPalette.entries.flatMap { it.choices }.map { it.color }) {
            val (dark, light) = listOf(color, symbolColor(color)).map { it.luminance() }.sorted()
            assertTrue((light + 0.05f) / (dark + 0.05f) >= 3f, "poco contraste en $color")
        }
    }
}
