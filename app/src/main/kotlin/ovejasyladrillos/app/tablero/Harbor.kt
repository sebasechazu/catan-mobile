package ovejasyladrillos.app.tablero

import dev.romainguy.kotlin.math.Float3
import io.github.sceneview.math.Position
import io.github.sceneview.math.Rotation
import io.github.sceneview.node.Node
import ovejasyladrillos.app.tablero.MeshBuilder.Companion.roundedRectangle
import ovejasyladrillos.core.Board
import ovejasyladrillos.core.Port
import kotlin.math.PI
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.sin

// Cada puerto tiene, desde la costa hacia el mar, un botecito entre los dos muelles que salen de sus vértices y un
// cartel de madera inclinado hacia la cámara.

/** El agua está a esta altura. */
private const val WATER = -0.05f

// El cartel, con sus medidas en el medio del tablero.
private const val SIGN_HEIGHT = 0.62f
private const val SIGN_PIXEL = SIGN_HEIGHT / PORT_CELL_HEIGHT
private const val SIGN_CORNER = 0.14f
private const val FRAME = 0.05f
private const val SIGN_CENTER = 0.32f

/** Los ejes del cartel: de costado queda derecho y hacia arriba se inclina para mirar de frente a la cámara. */
private val SIGN_RIGHT = Float3(1f, 0f, 0f)
private val SIGN_UP = Math.toRadians(32.0).let { Float3(0f, sin(it).toFloat(), -cos(it).toFloat()) }
private val SIGN_FRONT = Float3(0f, -SIGN_UP.z, SIGN_UP.y)

/** Del centro del hexágono del puerto al barco, que queda pegado a la costa. */
private const val BOAT_DISTANCE = 1.38f

/** Del barco al borde del cartel: siempre lo mismo hacia el costado, y en los puertos de arriba y de abajo también hacia afuera. */
private const val SIGN_ASIDE = 0.62f
private const val SIGN_BEYOND = 0.65f

private const val PIER_LENGTH = 0.75f

private const val SEA_BOAT = 1.2f
private const val PORT_BOAT = 0.78f

/** Hacia dónde está el mar, con largo 1. */
private val Port.outward: Point
    get() = (landHex.neighbor(side).center - landHex.center).let { it * (1 / hypot(it.x, it.z)) }

private val Port.mooring: Point
    get() = landHex.center + outward * BOAT_DISTANCE

private val Port.signWidth: Float
    get() = portLabelWidth(resource) * SIGN_PIXEL

/** Donde va el cartel de un puerto: del lado del mar y al costado del barco, para que el mástil no lo tape. */
internal val Port.sign: Point
    get() {
        val z = outward.z * SIGN_BEYOND
        val aside = SIGN_ASIDE + signWidth / 2 * BoardCamera.sizeAt(mooring + Point(0f, z))
        return mooring + Point(if (outward.x < 0) -aside else aside, z)
    }

internal fun ColoredMeshes.addPort(port: Port) {
    // Un muelle corto de tablas desde cada vértice que usa el puerto, con el barco en el medio.
    val middle = port.vertices.map { it.point }.reduce(Point::plus) * (1f / port.vertices.size)
    for (vertex in port.vertices) {
        addPier(vertex.point, vertex.point + port.outward * PIER_LENGTH + (middle - vertex.point) * 0.15f)
    }
    val scale = BoardCamera.sizeAt(port.sign)
    val at = port.sign.let { Float3(it.x, SIGN_CENTER, it.z) }
    withShadow(WATER) {
        for (x in listOf(-0.3f, 0.3f).map { it * port.signWidth }) {
            this[Palette.WOOD_DARK].cylinder(port.sign + Point(x * scale, 0f), 0.035f, -0.15f, SIGN_CENTER - 0.12f, sides = 6)
        }
        val frame = roundedRectangle(port.signWidth + 2 * FRAME, SIGN_HEIGHT + 2 * FRAME, SIGN_CORNER + FRAME).map { it * scale }
        this[Palette.WOOD_DARK].slab(frame, at - SIGN_FRONT * 0.03f, SIGN_RIGHT, SIGN_UP, 0.05f)
    }
}

private fun ColoredMeshes.addPier(shore: Point, end: Point) {
    val along = end - shore
    val length = shore.distanceTo(end)
    val angle = atan2(along.z, along.x)
    // Deja libre el vértice, donde va el poblado.
    val start = 0.2f
    val planks = 5
    for (i in 0 until planks) {
        val t = (start + (length - start) * (i + 0.5f) / planks) / length
        this[if (i % 2 == 0) Palette.WOOD else Palette.WOOD_LIGHT]
            .softBox(shore + along * t, 0.095f, 0.2f, 0.0f, 0.05f, angle, 0.012f)
    }
    val across = Point(-sin(angle), cos(angle)) * 0.11f
    for (t in listOf(0.5f, 0.92f)) for (side in listOf(-1f, 1f)) {
        this[Palette.WOOD_DARK].cylinder(shore + along * t + across * side, 0.025f, -0.15f, 0.12f, sides = 6)
    }
}

/** Lo que dicen los carteles, con la textura de [portAtlas]. */
fun portSignMesh(board: Board): MeshBuilder = MeshBuilder().apply {
    for (port in board.ports) {
        val scale = BoardCamera.sizeAt(port.sign)
        picture(
            roundedRectangle(port.signWidth, SIGN_HEIGHT, SIGN_CORNER).map { it * scale },
            port.sign.let { Float3(it.x, SIGN_CENTER, it.z) }, SIGN_RIGHT, SIGN_UP,
            PORT_CELL_WIDTH * SIGN_PIXEL * scale, SIGN_HEIGHT * scale,
            cell = PORT_LABELS.indexOf(port.resource), columns = PORT_COLUMNS, rows = PORT_ROWS,
        )
    }
}

/** Un barquito en el agua. Los de los puertos son más chicos que los de mar abierto. */
internal data class Boat(val at: Point, val angle: Float, val size: Float)

internal fun boats(board: Board): List<Boat> = listOf(
    Boat(Point(-6.6f, -2.2f), 0.5f, SEA_BOAT),
    Boat(Point(6.7f, 2.6f), -0.4f, SEA_BOAT),
    Boat(Point(-6.2f, 3.4f), 0.2f, SEA_BOAT),
) + board.ports.map { port ->
    // Amarrado contra la costa, entre los dos muelles y con la proa hacia el mar.
    val out = port.outward
    Boat(port.mooring, atan2(out.z, out.x), PORT_BOAT)
}

/** El barco en el origen, para poder moverlo. */
internal fun Boat.meshes() = ColoredMeshes().also { it.addBoat(Point(0f, 0f), angle, size) }

/** Las sombras de los barcos, quietas en el agua. */
internal fun ColoredMeshes.addBoatShadows(boats: List<Boat>) {
    for (boat in boats) {
        val meshes = ColoredMeshes().apply { addBoat(boat.at, boat.angle, boat.size) }
        this[Palette.SHADOW].hullShadow(meshes.byColor.values, WATER)
    }
}

private fun ColoredMeshes.addBoat(center: Point, angle: Float, size: Float) {
    fun at(along: Float, across: Float) = center +
        Point(cos(angle) * along - sin(angle) * across, sin(angle) * along + cos(angle) * across) * size
    fun up(y: Float) = -0.1f + (y + 0.1f) * size
    val deck = listOf(at(0.52f, 0f), at(0.25f, 0.2f), at(-0.38f, 0.18f), at(-0.38f, -0.18f), at(0.25f, -0.2f))
    val keel = listOf(at(0.36f, 0f), at(0.18f, 0.12f), at(-0.3f, 0.1f), at(-0.3f, -0.1f), at(0.18f, -0.12f))
    this[Palette.WOOD_DARK].frustum(keel, up(-0.2f), deck, up(0.1f))
    this[Palette.WOOD].box(at(-0.05f, 0f), 0.56f * size, 0.24f * size, up(0.1f), up(0.12f), angle)
    this[Palette.WOOD_DARK].cylinder(at(0.02f, 0f), 0.025f * size, up(0.1f), up(0.95f), sides = 6)
    // Vela inflada: tres paños, cada uno un poco más afuera.
    for ((i, out) in listOf(0.05f, 0.1f, 0.07f).withIndex()) {
        this[Palette.WHITE].box(
            at(0.02f + out, 0f), 0.04f * size, (0.56f - i * 0.09f) * size, up(0.28f + i * 0.19f), up(0.46f + i * 0.19f), angle,
        )
    }
    this[Palette.FLAG].box(at(-0.07f, 0f), 0.16f * size, 0.02f * size, up(0.86f), up(0.95f), angle)
}

/** Cómo se mece un barco: cuánto sube, en unidades del tablero, y cuánto se inclina, en grados. */
internal data class Sway(val height: Float, val pitch: Float, val roll: Float)

/** El vaivén del barco número [index] a los [time] segundos. Cada uno va a destiempo de los otros. */
internal fun sway(index: Int, time: Float): Sway {
    val t = time + index * 1.37f
    fun wave(period: Float) = sin(2 * PI.toFloat() * t / period)
    return Sway(height = 0.025f * wave(2.9f), pitch = 4f * wave(3.7f), roll = 6f * wave(3.1f))
}

/** Mece los [boats] a los [time] segundos. En [meshes] van las mallas de todos, un barco después del otro. */
internal fun rock(boats: List<Boat>, meshes: Collection<Node>, time: Float) {
    meshes.chunked(meshes.size / boats.size).forEachIndexed { i, parts ->
        val (at, sway) = boats[i].at to sway(i, time)
        for (mesh in parts) {
            mesh.position = Position(at.x, sway.height, at.z)
            mesh.rotation = Rotation(x = sway.roll, z = sway.pitch)
        }
    }
}
