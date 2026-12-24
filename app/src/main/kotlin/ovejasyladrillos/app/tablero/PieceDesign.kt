package ovejasyladrillos.app.tablero

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.Color

/** Los diseños de piezas que se ganan. Cambian el aspecto, pero el color y el símbolo del jugador siguen a la vista. */
enum class PieceDesign(val label: String) {
    WOOD_SETTLEMENTS("Poblados de madera"),
    STONE_ROADS("Caminos de piedra"),
    GOLD("Todo dorado"),
}

/** Los que usa la persona. Los cambia el perfil. */
internal var humanDesigns by mutableStateOf(emptySet<PieceDesign>())

/** De qué están hechas las piezas de un jugador. */
internal class PieceLook(designs: Set<PieceDesign>) {
    private val isGold = PieceDesign.GOLD in designs
    val hasLogs = PieceDesign.WOOD_SETTLEMENTS in designs && !isGold
    val hasStones = PieceDesign.STONE_ROADS in designs && !isGold
    val edge: Color = if (isGold) Palette.GOLD else Palette.OUTLINE
    val base: Color = if (isGold) Palette.GOLD_DARK else Palette.DUNE
    val wall: Color = if (isGold) Palette.GOLD_LIGHT else Palette.WALL
    val detail: Color = if (isGold) Palette.GOLD else Palette.TOKEN

    companion object {
        /** El de quien se sienta en [owner]: los rivales y los neutrales llevan el común. */
        fun of(owner: Int) = PieceLook(if (owner == humanSeat) humanDesigns else emptySet())
    }
}
