package ovejasyladrillos.app.tablero

import io.github.sceneview.math.Position
import io.github.sceneview.math.Rotation
import io.github.sceneview.math.Scale
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.sin
import kotlin.math.sqrt
import kotlin.random.Random
import ovejasyladrillos.app.tablero.MeshBuilder.Companion.hexagon
import ovejasyladrillos.core.Board

/** Dónde está en un momento algo que se mueve todo el tiempo. */
internal class Pose(
    val position: Position = Position(),
    val rotation: Rotation = Rotation(),
    val scale: Scale = Scale(1f),
)

/** Algo del ambiente que se mueve sin parar: se arma una sola vez, y [pose] dice dónde va a cada segundo. */
internal class MovingPart(val meshes: ColoredMeshes, val pose: (Float) -> Pose)

/** Todo lo que le da vida al tablero. Para que gaste menos, se puede sacar cualquiera de los tres. */
internal fun movingParts(board: Board): List<MovingPart> = boatParts(board) + waterParts(board) + cloudParts()

private fun wave(time: Float, period: Float): Float = sin(2 * PI.toFloat() * time / period)

private const val WAVES = 70
private const val WAVE_GROUPS = 3

/** Las olas del mar abierto, en grupos que van a destiempo, y la orilla, que avanza y retrocede. */
private fun waterParts(board: Board): List<MovingPart> {
    val groups = List(WAVE_GROUPS) { ColoredMeshes() }
    val random = Random(7)
    var waves = 0
    while (waves < WAVES) {
        val p = Point(random.nextFloat() * 26 - 13, random.nextFloat() * 14 - 8)
        if (board.tiles.any { it.hex.center.distanceTo(p) < 2.1f }) continue
        // Cada ola son dos crestas en forma de V muy abierta.
        for (side in listOf(-1, 1)) {
            groups[waves % WAVE_GROUPS][Palette.WAVE]
                .softBox(p + Point(side * 0.13f, 0f), 0.28f, 0.05f, -0.12f, -0.06f, side * 0.35f, 0.015f)
        }
        waves++
    }
    val lagoon = ColoredMeshes()
    val foam = ColoredMeshes()
    for (tile in board.tiles) {
        val c = tile.hex.center
        lagoon[Palette.LAGOON].frustum(hexagon(c, 1.4f), -0.2f, hexagon(c, 1.38f), -0.07f)
        foam[Palette.FOAM].frustum(hexagon(c, 1.24f), -0.2f, hexagon(c, 1.22f), -0.055f)
    }
    return groups.mapIndexed { i, group -> MovingPart(group) { time -> wavePose(i, time) } } +
        MovingPart(lagoon) { time -> shorePose(time - 0.7f) } +
        MovingPart(foam) { time -> shorePose(time) }
}

/** Las olas del grupo [group] corren un poco de costado, y se hunden hasta casi taparse antes de volver a salir. */
internal fun wavePose(group: Int, time: Float): Pose {
    val t = time + group * WAVE_PERIOD / WAVE_GROUPS
    return Pose(Position(0.14f * wave(t - WAVE_PERIOD / 4, WAVE_PERIOD), -0.021f + 0.021f * wave(t, WAVE_PERIOD), 0f))
}

private const val WAVE_PERIOD = 5.5f

/** La orilla crece y se achica desde el medio de la isla. Nunca llega a meterse abajo de la arena. */
internal fun shorePose(time: Float): Pose {
    val size = 1f + 0.011f * wave(time, 4.6f)
    return Pose(scale = Scale(size, 1f, size))
}

/** Por encima de todas las piezas, así la sombra de una nube las oscurece a todas por igual. */
private const val CLOUD_HEIGHT = 1.5f
private const val CLOUD_SPEED = 0.32f

/** Cuánto recorre una nube antes de volver a empezar: sale y entra fuera de la pantalla. */
internal const val CLOUD_TRIP = 44f

/** Sombras de nubes que pasan despacio. Cada una son varias capas apenas oscuras: así el borde queda suave. */
private fun cloudParts(): List<MovingPart> = CLOUDS.mapIndexed { i, (z, size) ->
    val meshes = ColoredMeshes()
    repeat(CLOUD_LAYERS) { layer ->
        val outline = cloudOutline(size * (1f - layer * 0.045f), turn = i)
        meshes[Palette.CLOUD_SHADOW].blob(outline, CLOUD_HEIGHT + layer * 0.005f)
    }
    MovingPart(meshes) { time -> Pose(Position(cloudX(i, time), 0f, z)) }
}

/** A qué altura del tablero pasa cada nube, y su tamaño. */
private val CLOUDS = listOf(-1.8f to 1.5f, 2.6f to 1.15f, 0.4f to 1.75f, -4f to 1.2f)

/** Dónde está la nube [index] de costado a costado: van repartidas, y la que sale por un lado vuelve por el otro. */
internal fun cloudX(index: Int, time: Float): Float =
    (time * CLOUD_SPEED + (index + 0.3f) * CLOUD_TRIP / CLOUDS.size).mod(CLOUD_TRIP) - CLOUD_TRIP / 2

/** El contorno de varios globos juntos, visto desde el medio. */
private fun cloudOutline(size: Float, turn: Int): List<Point> {
    val puffs = listOf(Point(0f, 0f) to 1f, Point(0.95f, 0.15f) to 0.7f, Point(-0.9f, 0.1f) to 0.75f, Point(0.3f, -0.5f) to 0.75f)
    val flip = if (turn % 2 == 0) 1f else -1f
    return List(CLOUD_POINTS) { i ->
        val a = 2 * PI.toFloat() * i / CLOUD_POINTS
        val (dx, dz) = cos(a) to sin(a)
        // Hasta dónde llega el globo que más se aleja en esa dirección.
        val reach = puffs.maxOf { (center, radius) ->
            val along = center.x * dx + center.z * dz
            val away = hypot(center.x - along * dx, center.z - along * dz)
            if (away >= radius) 0f else along + sqrt(radius * radius - away * away)
        }
        Point(flip * dx * reach * size, dz * reach * size)
    }
}

private const val CLOUD_POINTS = 48
private const val CLOUD_LAYERS = 9
