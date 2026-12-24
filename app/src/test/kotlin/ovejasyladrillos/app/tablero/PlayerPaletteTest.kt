package ovejasyladrillos.app.tablero

import kotlin.test.Test
import kotlin.test.assertEquals

class PlayerPaletteTest {
    @Test
    fun `cada paleta tiene 6 colores distintos`() {
        for (palette in PlayerPalette.entries) {
            assertEquals(PlayerPalette.COLORS, palette.choices.size)
            assertEquals(PlayerPalette.COLORS, palette.choices.map { it.color }.toSet().size)
            assertEquals(PlayerPalette.COLORS, palette.choices.map { it.label }.toSet().size)
        }
    }

    @Test
    fun `la persona lleva su color en cualquier lugar y nadie lo repite`() {
        for (palette in PlayerPalette.entries) for (preferred in palette.choices.indices) for (seat in 0..3) {
            val colors = palette.bySeat(preferred, seat)
            assertEquals(4, colors.toSet().size)
            assertEquals(palette.choices[preferred].color, colors[seat])
        }
    }
}
