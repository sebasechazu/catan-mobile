package ovejasyladrillos.app.tablero

import dev.romainguy.kotlin.math.Float3
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

// Las sombras se calculan una sola vez, al armar las mallas: ni el sol ni el tablero se mueven. Las del
// motor bajaban los cuadros a la mitad.

/** Hacia dónde va la luz: de izquierda a derecha y un poco hacia la cámara, para que las sombras se vean. */
val SUN = Float3(0.75f, -1f, 0.2f)

/** Dónde cae en el plano a la altura [y] la sombra de este punto. */
internal fun Float3.shadowAt(y: Float): Point {
    val drop = maxOf(this.y - y, 0f) / -SUN.y
    return Point(x + SUN.x * drop, z + SUN.z * drop)
}

/** Lleva al borde los puntos que quedan fuera de un hexágono centrado en el origen. */
internal fun Point.insideHexagon(apothem: Float): Point {
    val reach = (0..5).maxOf { x * cos(it * PI / 3).toFloat() + z * sin(it * PI / 3).toFloat() }
    return if (reach <= apothem) this else this * (apothem / reach)
}

/** Contorno convexo, en el orden que deja la cara mirando hacia arriba. */
internal fun convexHull(points: List<Point>): List<Point> {
    val sorted = points.distinct().sortedWith(compareBy({ it.x }, { it.z }))
    fun half(points: List<Point>) = points.fold(mutableListOf<Point>()) { hull, p ->
        while (hull.size > 1 && turn(hull[hull.size - 2], hull.last(), p) <= 0f) hull.removeAt(hull.lastIndex)
        hull.apply { add(p) }
    }
    return (half(sorted).dropLast(1) + half(sorted.asReversed()).dropLast(1)).asReversed()
}

private fun turn(a: Point, b: Point, c: Point) = (b.x - a.x) * (c.z - a.z) - (b.z - a.z) * (c.x - a.x)
