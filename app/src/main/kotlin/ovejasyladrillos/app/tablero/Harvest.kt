package ovejasyladrillos.app.tablero

import dev.romainguy.kotlin.math.Float3
import ovejasyladrillos.core.Board
import ovejasyladrillos.core.Hex
import kotlin.math.PI
import kotlin.math.sin

/** Lo que se iluminan los hexágonos antes de que salgan las cartas, en milisegundos. */
const val LIGHT_TIME = 400

/** Cuánto se agranda la ficha del número cuando pasó [progress] (de 0 a 1) del destaque: late una vez. */
internal fun tokenBeat(progress: Float): Float = 1f + 0.38f * sin(PI * progress.coerceIn(0f, 1f)).toFloat()

/** El borde dorado de los hexágonos que producen. */
internal fun harvestRings(hexes: List<Hex>) = MeshBuilder().apply {
    for (hex in hexes) addHighlight(BoardTarget.OnHex(hex), size = 1.7f, top = 0.09f)
}

/** El piso de los hexágonos que producen, bañado de luz. */
internal fun harvestLight(hexes: List<Hex>) = MeshBuilder().apply {
    for (hex in hexes) frustum(MeshBuilder.hexagon(hex.center, 0.84f), GROUND, MeshBuilder.hexagon(hex.center, 0.84f), GROUND + 0.06f)
}

/** Lo más alto de un hexágono sobre lo que sale una carta. */
internal const val CARD_HEIGHT = 0.4f

/** Las fichas de número de [hexes], sueltas, para que se puedan agrandar. La malla de cada una está centrada en ella. */
internal fun looseTokens(board: Board, hexes: List<Hex>): List<LooseToken> = board.tiles
    .filter { it.hex in hexes && it.number != null }
    .map { tile ->
        val at = tile.hex.center + TOKEN_OFFSET
        LooseToken(
            Float3(at.x, GROUND + 0.02f, at.z),
            ColoredMeshes().apply { addToken(Point(0f, 0f), TOKEN_RADIUS, 0f, TOKEN_TOP - GROUND) },
            MeshBuilder().apply {
                decal(Point(0f, 0f), TOKEN_RADIUS * 0.9f, TOKEN_TOP - GROUND + 0.004f, LABELS.indexOf("${tile.number}"), LABEL_GRID)
            },
        )
    }

internal class LooseToken(val at: Float3, val body: ColoredMeshes, val label: MeshBuilder)
