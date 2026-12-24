package ovejasyladrillos.app.tablero

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import dev.romainguy.kotlin.math.Float3
import dev.romainguy.kotlin.math.cross
import dev.romainguy.kotlin.math.normalize
import ovejasyladrillos.core.Building
import ovejasyladrillos.core.EdgeId
import ovejasyladrillos.core.Hex
import ovejasyladrillos.core.VertexId
import kotlin.math.PI
import kotlin.math.atan2

// Las piezas se despegan del terreno con un borde crema alrededor. El color del jugador va en el techo y en
// todo el camino, y su símbolo encima, para que también se distingan sin mirar el color.

/** Altura del borde crema: apenas por encima de los hexágonos, que quedan un poco tapados. */
private const val FLOOR = GROUND + 0.04f

/** Las sombras de las piezas van apenas por encima del piso y por debajo de los caminos. */
private const val SHADE = GROUND + 0.006f

/**
 * Lo que ya está puesto y estaba en [settled]: lo nuevo todavía está cayendo. Va sin el ladrón, que se mueve aparte, y
 * sin el poblado que [preview] muestra como ciudad: se verían los dos encimados.
 */
fun BoardPieces.standingMeshes(preview: BoardPieces?, settled: BoardPieces = this) = pieceMeshes(
    this,
    buildings.filter { (vertex, it) -> settled.buildings[vertex] == it && (preview == null || preview.buildings[vertex] == it) },
    roads.filterKeys { it in settled.roads },
    robber = null,
)

/** Lo que cae sobre [settled]. */
internal fun BoardPieces.fallingMeshes(settled: BoardPieces): ColoredMeshes? =
    if (hasNewPieces(settled)) copy(robber = settled.robber).previewMeshes(settled) else null

/** Solo lo que esta vista previa cambia de [placed]. */
fun BoardPieces.previewMeshes(placed: BoardPieces) = pieceMeshes(
    this,
    buildings.filter { (vertex, it) -> placed.buildings[vertex] != it },
    roads - placed.roads.keys,
    robber.takeIf { it != placed.robber },
)

/** Dibuja [buildings], [roads] y [robber]. [all] es todo el tablero, para saber cómo termina cada camino. */
private fun pieceMeshes(
    all: BoardPieces,
    buildings: Map<VertexId, Building>,
    roads: Map<EdgeId, Int>,
    robber: Hex?,
) = ColoredMeshes().apply {
    for ((edge, owner) in roads) {
        val ends = edge.endpoints.map { roadEnd(edge, it, all.buildings, all.roads) }
        withShadow(SHADE) { addRoad(edge, owner, ends) }
    }
    for ((vertex, building) in buildings) {
        withShadow(SHADE) {
            if (building.isCity) addCity(vertex.point, building.owner) else addHouse(vertex.point, building.owner)
        }
    }
    if (robber != null) withShadow(SHADE) { addRobber(robber.center + ROBBER_OFFSET) }
}

private fun ColoredMeshes.addHouse(p: Point, owner: Int) {
    val look = PieceLook.of(owner)
    val hall = p - Point(0f, 0.02f)
    addPlinth(p, 0.27f, look)
    addHall(hall, 0.42f, 0.34f, 0.24f, 0.25f, owner, if (look.hasLogs) Palette.WOOD_LIGHT else look.wall)
    if (look.hasLogs) addLogs(hall, 0.36f, 0.31f, 0.24f)
    this[if (look.hasLogs) Palette.WOOD_DARK else look.detail].box(p + Point(0.14f, -0.09f), 0.07f, 0.07f, FLOOR + 0.25f, FLOOR + 0.5f)
}

/** Troncos apilados alrededor de una casa, con las puntas salidas en las esquinas. */
private fun ColoredMeshes.addLogs(p: Point, width: Float, depth: Float, walls: Float) {
    val rows = 4
    val thick = walls / rows
    for (row in 0 until rows) {
        val y = FLOOR + row * thick
        val wood = this[if (row % 2 == 0) Palette.WOOD else Palette.WOOD_LIGHT]
        for (side in listOf(-1f, 1f)) {
            // La puerta queda libre.
            if (side < 0 || row == rows - 1) {
                wood.box(p + Point(0f, side * depth / 2), width + 0.05f, 0.035f, y, y + thick * 0.85f)
            } else {
                for (half in listOf(-1f, 1f)) {
                    wood.box(p + Point(half * (width / 4 + 0.04f), depth / 2), width / 2 - 0.03f, 0.035f, y, y + thick * 0.85f)
                }
            }
            wood.box(p + Point(side * width / 2, 0f), 0.035f, depth + 0.05f, y, y + thick * 0.85f)
        }
    }
}

private fun ColoredMeshes.addCity(p: Point, owner: Int) {
    val color = PLAYER_COLORS[owner]
    val look = PieceLook.of(owner)
    addPlinth(p, 0.34f, look)
    addHall(p + Point(0.1f, 0f), 0.44f, 0.36f, 0.3f, 0.26f, owner, look.wall)
    val tower = p + Point(-0.18f, -0.02f)
    this[look.wall].cylinder(tower, 0.125f, FLOOR, FLOOR + 0.5f, sides = 12, topRadius = 0.12f)
    this[color.darker()].cylinder(tower, 0.15f, FLOOR + 0.48f, FLOOR + 0.51f, sides = 12)
    this[color].cone(tower, 0.15f, FLOOR + 0.51f, FLOOR + 0.78f, sides = 12)
    this[look.detail].ball(tower, FLOOR + 0.78f, 0.03f, sides = 8)
    for (y in listOf(0.12f, 0.31f)) {
        this[Palette.GLASS].box(tower + Point(0f, 0.12f), 0.055f, 0.02f, FLOOR + y, FLOOR + y + 0.09f)
    }
}

private fun ColoredMeshes.addPlinth(p: Point, radius: Float, look: PieceLook) {
    this[look.base].cylinder(p, radius - 0.02f, 0.03f, GROUND - 0.03f, sides = 24)
    this[look.edge].lathe(
        p,
        listOf(radius to GROUND - 0.03f, radius to FLOOR - 0.02f, radius - 0.02f to FLOOR, 0.001f to FLOOR),
        sides = 24,
    )
}

/** Casa con el techo a cuatro aguas y el símbolo del jugador en el faldón que mira a la cámara. */
private fun ColoredMeshes.addHall(p: Point, width: Float, depth: Float, walls: Float, rise: Float, owner: Int, wall: Color) {
    val color = PLAYER_COLORS[owner]
    val eave = FLOOR + walls
    val front = p + Point(0f, depth / 2 - 0.02f)
    this[wall].box(p, width - 0.07f, depth - 0.04f, FLOOR, eave)
    this[Palette.WOOD_DARK].box(front, 0.09f, 0.02f, FLOOR, eave - 0.05f)
    for (x in listOf(-1f, 1f)) {
        this[Palette.GLASS].box(front + Point(x * width * 0.28f, 0f), 0.065f, 0.02f, eave - 0.14f, eave - 0.06f)
    }
    // El alero oscuro marca el borde del techo contra la pared.
    this[color.darker()].box(p, width, depth, eave - 0.01f, eave + 0.02f)
    val ridge = 0.05f
    this[color].frustum(
        MeshBuilder.rectangle(p, width, depth, 0f), eave + 0.02f,
        MeshBuilder.rectangle(p, width * 0.5f, ridge, 0f), eave + rise,
    )
    this[color.darker()].box(p, width * 0.52f, ridge * 1.2f, eave + rise - 0.01f, eave + rise + 0.015f)
    val slope = Float3(0f, rise - 0.02f, -(depth - ridge) / 2)
    val middle = Float3(p.x, eave + 0.02f, p.z + depth / 2) + slope * 0.44f
    addSymbol(owner, middle, normalize(slope), 0.078f)
}

/** Cómo termina un camino en una de sus puntas. [gap] es cuánto le falta para llegar al vértice. */
internal enum class RoadEnd(val gap: Float) {
    /** Sigue en otro camino o en una construcción del mismo jugador. */
    JOINED(0f),

    /** No sigue: deja lugar para que se vea separado de los caminos de otros. */
    OPEN(0.2f),

    /** Hay una construcción de otro jugador, que le corta el paso. Frena bastante antes, porque la casa tapa lo que tiene atrás. */
    BLOCKED(0.52f),
}

internal fun roadEnd(edge: EdgeId, vertex: VertexId, buildings: Map<VertexId, Building>, roads: Map<EdgeId, Int>): RoadEnd {
    val owner = roads.getValue(edge)
    val building = buildings[vertex]
    return when {
        building != null -> if (building.owner == owner) RoadEnd.JOINED else RoadEnd.BLOCKED
        roads.any { (other, who) -> who == owner && other != edge && vertex in other.endpoints } -> RoadEnd.JOINED
        else -> RoadEnd.OPEN
    }
}

/** Barra lisa del color del jugador sobre un borde crema, con las puntas redondeadas para que las esquinas empalmen. */
private fun ColoredMeshes.addRoad(edge: EdgeId, owner: Int, ends: List<RoadEnd>) {
    val (a, b) = edge.endpoints.map { it.point }
    val from = a + (b - a) * ends[0].gap
    val to = b + (a - b) * ends[1].gap
    val look = PieceLook.of(owner)
    if (look.hasStones) {
        addStones(from, to)
        addBar(PLAYER_COLORS[owner], from, to, 0.14f, FLOOR - 0.02f, FLOOR + 0.08f, 0.03f)
    } else {
        addBar(look.edge, from, to, 0.25f, 0.05f, FLOOR - 0.01f, 0.015f)
        addBar(PLAYER_COLORS[owner], from, to, 0.18f, FLOOR - 0.02f, FLOOR + 0.08f, 0.03f)
    }
    val middle = (from + to) * 0.5f
    addSymbol(owner, Float3(middle.x, FLOOR + 0.08f, middle.z), Float3(0f, 0f, -1f), 0.05f)
}

/** Un camino de piedras grises, con una hilera de adoquines a cada lado de donde va el color. */
private fun ColoredMeshes.addStones(from: Point, to: Point) {
    addBar(Palette.ROCKS[2], from, to, 0.27f, 0.05f, FLOOR - 0.01f, 0.015f)
    val angle = atan2(to.z - from.z, to.x - from.x)
    val length = from.distanceTo(to)
    val along = (to - from) * (1 / length)
    val across = Point(-along.z, along.x)
    val count = (length / 0.1f).toInt().coerceAtLeast(1)
    for (i in 0 until count) for (side in listOf(-1f, 1f)) {
        val center = from + along * ((i + 0.5f) * length / count) + across * (side * 0.105f)
        this[Palette.ROCKS[(i + if (side > 0) 1 else 0) % 2]]
            .softBox(center, length / count - 0.018f, 0.06f, FLOOR - 0.02f, FLOOR + 0.045f, angle, 0.015f)
    }
}

private fun ColoredMeshes.addBar(color: Color, from: Point, to: Point, width: Float, y0: Float, y1: Float, bevel: Float) {
    val angle = atan2(to.z - from.z, to.x - from.x)
    this[color].softBox((from + to) * 0.5f, from.distanceTo(to), width, y0, y1, angle, bevel)
    val r = width / 2
    for (end in listOf(from, to)) {
        this[color].lathe(end, listOf(r to y0, r to y1 - bevel, r - bevel to y1, 0.001f to y1), sides = 18)
    }
}

private fun ColoredMeshes.addSymbol(owner: Int, at: Float3, up: Float3, size: Float) {
    val right = Float3(1f, 0f, 0f)
    val lifted = at + cross(right, up) * 0.006f
    this[symbolColor(PLAYER_COLORS[owner])].badge(playerSymbol(owner).map { it * size }, lifted, right, up)
}

/** Blanco sobre los colores oscuros y casi negro sobre los claros. */
internal fun symbolColor(color: Color): Color = if (color.luminance() > 0.3f) Palette.DARK else Palette.WHITE

/** Círculo, triángulo, cuadrado y rombo, con el eje z hacia arriba. */
internal fun playerSymbol(owner: Int): List<Point> = when (owner) {
    0 -> MeshBuilder.circle(CENTER, 0.95f, 20)
    1 -> MeshBuilder.circle(Point(0f, -0.2f), 1.25f, 3, (PI / 2).toFloat())
    2 -> MeshBuilder.circle(CENTER, 1.2f, 4, (PI / 4).toFloat())
    else -> MeshBuilder.circle(CENTER, 1.25f, 4).map { Point(it.x * 0.8f, it.z * 1.1f) }
}

private val CENTER = Point(0f, 0f)

/** El ladrón y su sombra, como si estuviera en el hexágono del centro. */
internal fun robberMeshes(): Pair<ColoredMeshes, ColoredMeshes> {
    val body = ColoredMeshes().apply { addRobber(ROBBER_OFFSET) }
    return body to ColoredMeshes().apply { this[Palette.SHADOW].hullShadow(body.byColor.values, SHADE) }
}

/** A un costado del hexágono, para no tapar el número. */
internal val ROBBER_OFFSET = Point(0.5f, -0.02f)

/** Un poco más arriba del sombrero. */
internal const val ROBBER_HEIGHT = 1.1f

/** Bandido con capa, antifaz y sombrero. */
private fun ColoredMeshes.addRobber(p: Point) {
    val y = GROUND
    this[Palette.OUTLINE].lathe(p, listOf(0.23f to y, 0.23f to y + 0.015f, 0.21f to y + 0.025f, 0.001f to y + 0.025f), 20)
    this[Palette.DARK].lathe(p, listOf(0.19f to y, 0.19f to y + 0.03f, 0.17f to y + 0.045f, 0.001f to y + 0.045f), 16)
    this[Palette.CLOAK].lathe(
        p,
        listOf(0.165f to y + 0.04f, 0.15f to y + 0.14f, 0.115f to y + 0.3f, 0.085f to y + 0.4f, 0.03f to y + 0.44f),
        16,
    )
    this[Palette.FLAG].lathe(p, listOf(0.075f to y + 0.38f, 0.1f to y + 0.405f, 0.07f to y + 0.44f), 14)
    this[Palette.SKIN].ball(p + Point(0f, 0.02f), y + 0.52f, 0.125f, sides = 14)
    this[Palette.SKIN].ball(p + Point(0f, 0.15f), y + 0.505f, 0.025f, sides = 8)
    this[Palette.DARK].lathe(
        p + Point(0f, 0.02f),
        listOf(0.122f to y + 0.52f, 0.131f to y + 0.53f, 0.129f to y + 0.565f, 0.115f to y + 0.58f),
        14,
    )
    for (x in listOf(-0.035f, 0.035f)) this[Palette.WHITE].ball(p + Point(x * 1.3f, 0.142f), y + 0.55f, 0.026f, sides = 8)
    this[Palette.CLOAK].lathe(
        p - Point(0f, 0.05f),
        listOf(0.09f to y + 0.6f, 0.15f to y + 0.605f, 0.145f to y + 0.625f, 0.09f to y + 0.635f, 0.075f to y + 0.73f, 0.04f to y + 0.75f, 0.001f to y + 0.74f),
        16,
    )
}
