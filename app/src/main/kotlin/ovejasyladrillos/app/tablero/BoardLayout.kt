package ovejasyladrillos.app.tablero

import ovejasyladrillos.core.Board
import ovejasyladrillos.core.EdgeId
import ovejasyladrillos.core.Hex
import ovejasyladrillos.core.VertexId
import kotlin.math.hypot
import kotlin.math.sqrt

/** Punto del plano del tablero: x hacia la derecha, z hacia quien mira. El lado del hexágono mide 1. */
data class Point(val x: Float, val z: Float) {
    operator fun plus(o: Point) = Point(x + o.x, z + o.z)
    operator fun minus(o: Point) = Point(x - o.x, z - o.z)
    operator fun times(k: Float) = Point(x * k, z * k)
    fun distanceTo(o: Point) = hypot(x - o.x, z - o.z)
}

private val SQRT3 = sqrt(3f)

val Hex.center: Point
    get() = Point(SQRT3 * (q + r / 2f), 1.5f * r)

val VertexId.point: Point
    get() = Hex(q, r).center + Point(0f, if (tip == VertexId.Tip.N) -1f else 1f)

/** Lo que se tocó en el tablero. */
sealed interface BoardTarget {
    data class OnHex(val hex: Hex) : BoardTarget
    data class OnVertex(val vertex: VertexId) : BoardTarget
    data class OnEdge(val edge: EdgeId) : BoardTarget
}

/** El medio del lugar. */
internal val BoardTarget.center: Point
    get() = when (this) {
        is BoardTarget.OnHex -> hex.center
        is BoardTarget.OnVertex -> vertex.point
        is BoardTarget.OnEdge -> edge.endpoints.map { it.point }.let { (a, b) -> (a + b) * 0.5f }
    }

/** El vértice o la arista si el toque cayó cerca; si no, el hexágono; en el mar, nada. */
fun Board.targetAt(p: Point): BoardTarget? {
    val vertex = vertices.minBy { it.point.distanceTo(p) }
    if (vertex.point.distanceTo(p) <= VERTEX_RADIUS) return BoardTarget.OnVertex(vertex)

    val edge = edges.minBy { it.distanceTo(p) }
    if (edge.distanceTo(p) <= EDGE_RADIUS) return BoardTarget.OnEdge(edge)

    // Entre hexágonos regulares, el que contiene al punto es el del centro más cercano.
    val hex = tiles.map { it.hex }.minBy { it.center.distanceTo(p) }
    val around = hex.neighbors.all { it.center.distanceTo(p) >= hex.center.distanceTo(p) }
    return if (around) BoardTarget.OnHex(hex) else null
}

/**
 * De [spots], el que se quiso tocar en [p]: el más cercano, si no quedó lejos. Las aristas terminan justo en
 * los vértices y empatarían con ellos, así que en la esquina gana el vértice.
 */
fun nearestSpot(p: Point, spots: List<BoardTarget>): BoardTarget? =
    spots.filterIsInstance<BoardTarget.OnVertex>().minByOrNull { it.distanceTo(p) }?.takeIf { it.distanceTo(p) <= VERTEX_RADIUS }
        ?: spots.minByOrNull { it.distanceTo(p) }?.takeIf { it.distanceTo(p) <= SPOT_RADIUS }

/** Al borde de la pieza que va ahí, para poder comparar los tres tipos de lugar. */
private fun BoardTarget.distanceTo(p: Point): Float = when (this) {
    is BoardTarget.OnHex -> (hex.center.distanceTo(p) - HEX_INNER_RADIUS).coerceAtLeast(0f)
    is BoardTarget.OnVertex -> vertex.point.distanceTo(p)
    is BoardTarget.OnEdge -> edge.distanceTo(p)
}

private fun EdgeId.distanceTo(p: Point): Float {
    val (a, b) = endpoints.map { it.point }
    val ab = b - a
    val t = ((p.x - a.x) * ab.x + (p.z - a.z) * ab.z) / (ab.x * ab.x + ab.z * ab.z)
    return p.distanceTo(a + ab * t.coerceIn(0f, 1f))
}

private const val VERTEX_RADIUS = 0.27f
private const val EDGE_RADIUS = 0.2f
private const val SPOT_RADIUS = 0.6f
private const val HEX_INNER_RADIUS = 0.8f
