package ovejasyladrillos.app.tablero

import androidx.compose.ui.graphics.Color
import dev.romainguy.kotlin.math.Float3
import dev.romainguy.kotlin.math.Quaternion
import io.github.sceneview.math.Position
import io.github.sceneview.math.Scale
import io.github.sceneview.node.Node
import ovejasyladrillos.core.DiceRoll
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos

// Los dados ruedan, se quedan quietos para que se lea qué salió, y suben a la barra. En milisegundos.
private const val FALL_TIME = 800
private const val REST_TIME = 1_200
private const val RISE_TIME = 250

/** La tirada entera. */
const val ROLL_TIME = FALL_TIME + REST_TIME + RISE_TIME

// Qué parte de la tirada va hasta que frenan, y desde cuándo suben.
internal const val DICE_STOP = FALL_TIME.toFloat() / ROLL_TIME
internal const val DICE_RISE = 1f - RISE_TIME.toFloat() / ROLL_TIME

/** Los colores de los dos dados, acá y en la barra de arriba. */
val DICE_COLORS = listOf(Color.White, Color(0xFFD9382E))

/** Medio lado de un dado. */
internal const val DIE_HALF = 0.78f

/** Ruedan en el aire, a esta altura: por encima de árboles, montañas y piezas. */
internal const val DICE_FLOOR = 1.55f

/** Dónde está un dado en un momento de la tirada. [height] es desde el piso en el que rueda. */
internal class DiePose(val at: Point, val height: Float, val turn: Quaternion, val size: Float)

/** Cada dado: dónde frena, desde dónde viene, cuántas vueltas da y cuánto queda torcido. */
private class Throw(val end: Point, val start: Point, val turns: Float, val twist: Float)

private val THROWS = listOf(
    Throw(Point(-1.3f, 0.65f), Point(-9f, 4.5f), turns = 1.75f, twist = 14f),
    Throw(Point(0.95f, 0.4f), Point(-6.5f, 6.3f), turns = 2.25f, twist = -11f),
)

/** Los giros que dejan el [value] mirando para arriba. Las caras opuestas suman 7, como en un dado de verdad. */
internal fun faceUp(value: Int): Quaternion = when (value) {
    1 -> Quaternion()
    2 -> turn(X, -90f)
    3 -> turn(Z, 90f)
    4 -> turn(Z, -90f)
    5 -> turn(X, 90f)
    else -> turn(X, 180f)
}

private val X = Float3(1f, 0f, 0f)
private val Y = Float3(0f, 1f, 0f)
private val Z = Float3(0f, 0f, 1f)

private fun turn(axis: Float3, degrees: Float) = Quaternion.fromAxisAngle(axis, degrees)

/** El dado [index] (0 o 1), que va a mostrar [value], cuando pasó [progress] (de 0 a 1) de la tirada. Sube hacia [exit]. */
internal fun diePose(index: Int, value: Int, progress: Float, exit: Point): DiePose {
    val it = THROWS[index]
    val roll = (progress / DICE_STOP).coerceAtMost(1f)
    // Lo que falta: baja rápido al principio y frena de a poco.
    val left = (1 - roll) * (1 - roll) * (1 - roll)
    val away = it.start * left
    val direction = it.start * (-1f / it.start.distanceTo(Point(0f, 0f)))
    // Gira para el lado hacia el que avanza.
    val axis = Float3(direction.z, 0f, -direction.x)
    val tumble = turn(axis, -360f * it.turns * left) * turn(Y, it.twist) * faceUp(value)
    // Tocan la bandeja, rebotan una vez y quedan apoyados.
    val height = DROP * (1 - roll) * (1 - roll) * abs(cos(PI * 1.5 * roll)).toFloat()
    val rise = ((progress - DICE_RISE) / (1 - DICE_RISE)).coerceIn(0f, 1f).let { t -> t * t }
    val rest = it.end + away
    return DiePose(rest + (exit + it.end * RISEN_SIZE - rest) * rise, height, tumble, 1f - (1f - RISEN_SIZE) * rise)
}

/** Desde qué altura caen. */
private const val DROP = 3f

/** El tamaño con el que llegan arriba, parecido al de los de la barra. */
private const val RISEN_SIZE = 0.55f

internal fun dieMeshes(index: Int) = ColoredMeshes().apply {
    this[DICE_COLORS[index]].roundedCube(DIE_HALF, DIE_HALF * 0.24f)
    val pips = this[if (index == 0) Palette.DARK else Palette.WHITE]
    val faces = listOf(
        Triple(1, Y, X), Triple(6, Y * -1f, X), Triple(2, Z, X), Triple(5, Z * -1f, X), Triple(3, X, Y), Triple(4, X * -1f, Y),
    )
    for ((value, out, right) in faces) {
        for (spot in pipSpots(value)) pips.pip(out, right, spot * (DIE_HALF * 0.48f), DIE_HALF, if (value == 1) 0.2f else 0.145f)
    }
}

/** Dónde van los puntos de una cara, de -1 a 1. */
private fun pipSpots(value: Int): List<Point> = buildList {
    fun pair(x: Float, z: Float) { add(Point(x, z)); add(Point(-x, -z)) }
    if (value % 2 == 1) add(Point(0f, 0f))
    if (value >= 2) pair(1f, 1f)
    if (value >= 4) pair(1f, -1f)
    if (value == 6) pair(1f, 0f)
}

private const val TRAY_WIDTH = 9.4f
private const val TRAY_DEPTH = 5.6f
private const val TRAY_EDGE = 0.13f
internal val TRAY_AT = Point(-0.25f, 0.3f)

/** La bandeja translúcida sobre la que ruedan los dados, y su borde. */
internal fun trayMeshes(): Pair<MeshBuilder, MeshBuilder> {
    val outline = MeshBuilder.roundedRectangle(TRAY_WIDTH, TRAY_DEPTH, TRAY_CORNER)
    val inside = MeshBuilder.roundedRectangle(TRAY_WIDTH - 2 * TRAY_EDGE, TRAY_DEPTH - 2 * TRAY_EDGE, TRAY_CORNER - TRAY_EDGE)
    return MeshBuilder().blob(inside, 0f) to MeshBuilder().band(inside, outline, 0f)
}

private const val TRAY_CORNER = 0.7f

/** Qué tan visible está la bandeja: aparece enseguida y se va cuando los dados suben. */
internal fun trayAlpha(progress: Float): Float =
    minOf(progress / DICE_STOP * 6, 1f - (progress - DICE_RISE) / (1 - DICE_RISE)).coerceIn(0f, 1f)

/** Si un punto a [margin] del borde cae en la bandeja. */
internal fun onTray(p: Point, margin: Float): Boolean =
    abs(p.x - TRAY_AT.x) <= TRAY_WIDTH / 2 - margin && abs(p.z - TRAY_AT.z) <= TRAY_DEPTH / 2 - margin

/** La sombra de un dado, en el piso en el que rueda. */
internal fun dieShadow() = ColoredMeshes().apply {
    repeat(SHADOW_LAYERS) { layer ->
        val side = DIE_HALF * (2.5f - layer * 0.13f)
        this[Palette.SOFT_SHADOW].blob(MeshBuilder.roundedRectangle(side, side, side * 0.35f), layer * 0.004f)
    }
}

private const val SHADOW_LAYERS = 6

/** Mueve los dados de una tirada. Vaya donde vaya la cámara, quedan en el medio de la pantalla y del mismo tamaño. */
internal class DiceFigures(private val roll: DiceRoll) {
    val bodies: MutableList<List<Node>> = mutableListOf()
    val shadows: MutableList<List<Node>> = mutableListOf()
    var tray: List<Node> = emptyList()

    fun place(progress: Float, camera: BoardCamera, aspect: Float) {
        val zoom = camera.zoom
        // Hacia donde están los dados de la barra: arriba, a la derecha.
        val exit = camera.groundAt(EXIT_X * aspect * 1000, 0f, (aspect * 1000).toInt(), 1000) ?: camera.target
        for (node in tray) {
            val at = camera.target + TRAY_AT * (1 / zoom)
            node.position = Position(at.x, DICE_FLOOR - 0.01f, at.z + BoardCamera.towardsEye(DICE_FLOOR))
            node.scale = Scale(1 / zoom)
        }
        for ((i, value) in listOf(roll.first, roll.second).withIndex()) {
            val pose = diePose(i, value, progress, (exit - camera.target) * zoom)
            val floor = DICE_FLOOR
            val at = camera.target + pose.at * (1 / zoom)
            val size = pose.size / zoom
            val y = floor + (pose.height + DIE_HALF * pose.size) / zoom
            // Están más cerca de la cámara que el tablero: se corren para que se los vea donde van.
            val z = at.z + BoardCamera.towardsEye(floor)
            bodies.getOrNull(i)?.forEach { node ->
                node.position = Position(at.x, y, z)
                node.quaternion = pose.turn
                node.scale = Scale(size)
            }
            val shade = Float3(at.x, y, z).shadowAt(floor)
            // Al subir se despegan del piso: la sombra se va.
            val shadeSize = if (progress > DICE_RISE) size * (1 - (progress - DICE_RISE) / (1 - DICE_RISE)) else size
            shadows.getOrNull(i)?.forEach { node ->
                node.position = Position(shade.x, floor, shade.z)
                node.scale = Scale(shadeSize.coerceAtLeast(0.01f))
            }
        }
    }

    private companion object {
        /** A qué parte del ancho están los dados de la barra. */
        const val EXIT_X = 0.79f
    }
}
