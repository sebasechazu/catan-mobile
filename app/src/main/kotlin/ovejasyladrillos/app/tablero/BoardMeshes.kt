package ovejasyladrillos.app.tablero

import androidx.compose.ui.graphics.Color
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import ovejasyladrillos.app.tablero.MeshBuilder.Companion.hexagon
import ovejasyladrillos.core.Board
import ovejasyladrillos.core.HexTile
import ovejasyladrillos.core.Port
import kotlin.math.PI
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.sin
import kotlin.random.Random

/** Altura de la cara de arriba de los hexágonos. */
const val GROUND = 0.2f

/** Mallas agrupadas por color. */
class ColoredMeshes {
    val byColor = LinkedHashMap<Color, MeshBuilder>()
    operator fun get(color: Color): MeshBuilder = byColor.getOrPut(color, ::MeshBuilder)

    fun append(other: ColoredMeshes) = other.byColor.forEach { (color, mesh) -> this[color].append(mesh) }

    /** Todo listo para mandar a la placa, con un color por malla. */
    suspend fun ready(): Map<Color, ReadyMesh> = coroutineScope {
        byColor.map { (color, mesh) -> async(Dispatchers.Default) { color to mesh.ready() } }.awaitAll().toMap()
    }

    /** Agrega una pieza con su sombra. */
    fun withShadow(y: Float, fill: ColoredMeshes.() -> Unit) {
        val piece = ColoredMeshes().apply(fill)
        append(piece)
        this[Palette.SHADOW].hullShadow(piece.byColor.values, y)
    }
}

/** El tablero sin piezas. Cada parte se arma por separado, para repartirlas entre los núcleos del celular. */
suspend fun boardMeshes(board: Board): ColoredMeshes = coroutineScope {
    val parts = buildList<ColoredMeshes.() -> Unit> {
        add { addSea(board) }
        board.tiles.mapTo(this) { tile -> { addTile(tile) } }
        add { board.ports.forEach(::addPort) }
    }
    val done = parts.map { part -> async(Dispatchers.Default) { ColoredMeshes().apply(part) } }.awaitAll()
    ColoredMeshes().apply { done.forEach(::append) }
}

private fun ColoredMeshes.addTile(tile: HexTile) {
    val c = tile.hex.center
    this[Palette.SAND].frustum(hexagon(c, 1.16f), -0.2f, hexagon(c, 1.07f), 0.03f)
    this[Palette.SAND].frustum(hexagon(c, 1.07f), 0.03f, hexagon(c, 1f), 0.09f)
    this[tile.terrain.edgeColor].frustum(hexagon(c, 0.95f), 0.05f, hexagon(c, 0.93f), 0.15f)
    this[tile.terrain.color].frustum(hexagon(c, 0.93f), 0.15f, hexagon(c, 0.86f), GROUND)
    addTerrain(tile)
    if (tile.number != null) withShadow(GROUND + 0.004f) {
        addToken(c + TOKEN_OFFSET, TOKEN_RADIUS, GROUND, TOKEN_TOP)
    }
}

/** Fichas de número y de puerto, que comparten la textura de [labelAtlas]. */
fun labelMesh(board: Board): MeshBuilder = MeshBuilder().apply {
    for (tile in board.tiles) {
        val cell = LABELS.indexOf(tile.number?.toString() ?: continue)
        decal(tile.hex.center + TOKEN_OFFSET, TOKEN_RADIUS * 0.9f, TOKEN_TOP + 0.004f, cell, LABEL_GRID)
    }
    for (port in board.ports) {
        val cell = LABELS.indexOf(port.resource?.name ?: "3:1")
        decal(port.sign, PORT_RADIUS * 0.9f, PORT_TOP + 0.004f, cell, LABEL_GRID)
    }
}

private fun ColoredMeshes.addToken(center: Point, radius: Float, y0: Float, y1: Float) {
    this[Palette.TOKEN].lathe(
        center,
        listOf(radius to y0, radius to y1 - 0.025f, radius * 0.96f to y1 - 0.006f, radius * 0.9f to y1, 0.001f to y1),
        sides = 28,
    )
}

private fun ColoredMeshes.addSea(board: Board) {
    val origin = Point(0f, 0f)
    this[Palette.SEA].frustum(hexagon(origin, 30f), -0.4f, hexagon(origin, 30f), -0.1f)
    // El agua se aclara hacia la costa y termina en espuma.
    for (tile in board.tiles) {
        val c = tile.hex.center
        this[Palette.SHALLOW].frustum(hexagon(c, 1.62f), -0.2f, hexagon(c, 1.6f), -0.085f)
        this[Palette.LAGOON].frustum(hexagon(c, 1.4f), -0.2f, hexagon(c, 1.38f), -0.07f)
        this[Palette.FOAM].frustum(hexagon(c, 1.24f), -0.2f, hexagon(c, 1.22f), -0.055f)
    }
    val random = Random(7)
    var waves = 0
    while (waves < 70) {
        val p = Point(random.nextFloat() * 26 - 13, random.nextFloat() * 14 - 8)
        if (board.tiles.any { it.hex.center.distanceTo(p) < 2.1f }) continue
        // Cada ola son dos crestas en forma de V muy abierta.
        for (side in listOf(-1, 1)) {
            this[Palette.WAVE].softBox(p + Point(side * 0.13f, 0f), 0.28f, 0.05f, -0.12f, -0.06f, side * 0.35f, 0.015f)
        }
        waves++
    }
    withShadow(-0.05f) { addBoat(Point(-6.6f, -2.2f), 0.5f) }
    withShadow(-0.05f) { addBoat(Point(6.7f, 2.6f), -0.4f) }
    withShadow(-0.05f) { addBoat(Point(-6.2f, 3.4f), 0.2f) }
}

private fun ColoredMeshes.addBoat(center: Point, angle: Float) {
    fun at(along: Float, across: Float) = center +
        Point(cos(angle) * along - sin(angle) * across, sin(angle) * along + cos(angle) * across)
    val deck = listOf(at(0.52f, 0f), at(0.25f, 0.2f), at(-0.38f, 0.18f), at(-0.38f, -0.18f), at(0.25f, -0.2f))
    val keel = listOf(at(0.36f, 0f), at(0.18f, 0.12f), at(-0.3f, 0.1f), at(-0.3f, -0.1f), at(0.18f, -0.12f))
    this[Palette.WOOD_DARK].frustum(keel, -0.15f, deck, 0.1f)
    this[Palette.WOOD].box(at(-0.05f, 0f), 0.56f, 0.24f, 0.1f, 0.12f, angle)
    this[Palette.WOOD_DARK].cylinder(at(0.02f, 0f), 0.025f, 0.1f, 0.95f, sides = 6)
    // Vela inflada: tres paños, cada uno un poco más afuera.
    for ((i, out) in listOf(0.05f, 0.1f, 0.07f).withIndex()) {
        this[Palette.WHITE].box(at(0.02f + out, 0f), 0.04f, 0.56f - i * 0.09f, 0.28f + i * 0.19f, 0.46f + i * 0.19f, angle)
    }
    this[Palette.FLAG].box(at(-0.07f, 0f), 0.16f, 0.02f, 0.86f, 0.95f, angle)
}

private fun ColoredMeshes.addPort(port: Port) {
    val sign = port.sign
    this[Palette.WOOD_DARK].cylinder(sign, PORT_RADIUS + 0.07f, -0.15f, PORT_TOP - 0.06f, sides = 14)
    withShadow(-0.05f) { addToken(sign, PORT_RADIUS, PORT_TOP - 0.06f, PORT_TOP) }
    // Un muelle de tablas hasta cada vértice que usa el puerto.
    for (vertex in port.vertices) {
        val along = vertex.point - sign
        val length = sign.distanceTo(vertex.point)
        val angle = atan2(along.z, along.x)
        val planks = 6
        for (i in 0 until planks) {
            val t = (PORT_RADIUS + 0.06f + (length - PORT_RADIUS - 0.24f) * (i + 0.5f) / planks) / length
            this[if (i % 2 == 0) Palette.WOOD else Palette.WOOD_LIGHT]
                .softBox(sign + along * t, 0.085f, 0.2f, 0.0f, 0.05f, angle, 0.012f)
        }
        val across = Point(-sin(angle), cos(angle)) * 0.11f
        for (t in listOf(0.45f, 0.78f)) for (side in listOf(-1f, 1f)) {
            this[Palette.WOOD_DARK].cylinder(sign + along * t + across * side, 0.025f, -0.15f, 0.12f, sides = 6)
        }
    }
}

private val Port.sign: Point
    get() = landHex.center + (landHex.neighbor(side).center - landHex.center) * 0.88f

/** Lo que marca un lugar del tablero. Con [size] 1 es apenas más grande que la pieza que va ahí. */
fun MeshBuilder.addHighlight(target: BoardTarget, size: Float, top: Float) {
    when (target) {
        is BoardTarget.OnHex -> {
            val points = hexagon(target.hex.center, 0.86f)
            points.forEachIndexed { i, a ->
                val b = points[(i + 1) % 6]
                softBox((a + b) * 0.5f, 0.9f, 0.16f * size, top - 0.1f, GROUND + top, atan2(b.z - a.z, b.x - a.x))
            }
        }
        is BoardTarget.OnVertex ->
            cylinder(target.vertex.point, 0.37f * size, 0.05f, GROUND + top, sides = 24, topRadius = 0.36f * size)
        is BoardTarget.OnEdge -> {
            val (a, b) = target.edge.endpoints.map { it.point }
            val length = 0.5f + 0.2f * size
            softBox((a + b) * 0.5f, length, 0.33f * size, 0.05f, GROUND + top, atan2(b.z - a.z, b.x - a.x))
        }
    }
}

/** Reparte [count] puntos alrededor del centro del hexágono, algo desparejos. */
internal fun Random.around(count: Int, radius: Float, spread: Float): List<Point> = List(count) {
    val a = 2 * PI * (it + 0.5 + (nextDouble() - 0.5) * 0.5) / count
    val r = radius + (nextFloat() - 0.5f) * spread
    Point((cos(a) * r).toFloat(), (sin(a) * r).toFloat())
}

private const val TOKEN_RADIUS = 0.29f
private const val TOKEN_TOP = GROUND + 0.08f
private const val PORT_RADIUS = 0.32f
private const val PORT_TOP = 0.08f
private val TOKEN_OFFSET = Point(0f, 0.12f)
