package ovejasyladrillos.app.tablero

import dev.romainguy.kotlin.math.Float2
import dev.romainguy.kotlin.math.Float3
import dev.romainguy.kotlin.math.cross
import dev.romainguy.kotlin.math.dot
import dev.romainguy.kotlin.math.normalize
import io.github.sceneview.geometries.Geometry
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/** Junta muchas formas del mismo color en una sola malla, para dibujarlas de una vez. */
class MeshBuilder {
    private val vertices = mutableListOf<Geometry.Vertex>()
    private val indices = mutableListOf<Int>()

    /** Cara plana y convexa, que mira hacia el lado contrario a [inside]. */
    private fun face(points: List<Float3>, inside: Float3) {
        val normal = normalize(cross(points[1] - points[0], points[2] - points[0]))
        val outward = dot(normal, points[0] - inside) >= 0
        val first = vertices.size
        (if (outward) points else points.reversed()).mapTo(vertices) {
            // Los materiales de SceneView piden siempre coordenadas de textura, aunque no la usen.
            Geometry.Vertex(it, if (outward) normal else -normal, uvCoordinate = Float2(0f, 0f))
        }
        for (i in 1 until points.size - 1) indices += listOf(first, first + i, first + i + 1)
    }

    /** Une un contorno de abajo con otro de arriba de la misma cantidad de puntos. */
    fun frustum(bottom: List<Point>, y0: Float, top: List<Point>, y1: Float) = apply {
        val low = bottom.map { Float3(it.x, y0, it.z) }
        val high = top.map { Float3(it.x, y1, it.z) }
        val inside = (low + high).reduce(Float3::plus) / (low.size * 2f)
        face(high, inside)
        for (i in low.indices) {
            val j = (i + 1) % low.size
            face(listOf(low[i], low[j], high[j], high[i]), inside)
        }
    }

    fun cone(center: Point, radius: Float, y0: Float, y1: Float, sides: Int = 6, turn: Float = 0f) = apply {
        val base = circle(center, radius, sides, turn).map { Float3(it.x, y0, it.z) }
        val tip = Float3(center.x, y1, center.z)
        val inside = Float3(center.x, (y0 * 3 + y1) / 4, center.z)
        for (i in base.indices) face(listOf(base[i], base[(i + 1) % sides], tip), inside)
    }

    fun cylinder(center: Point, radius: Float, y0: Float, y1: Float, sides: Int = 8, topRadius: Float = radius) =
        frustum(circle(center, radius, sides), y0, circle(center, topRadius, sides), y1)

    /** Caja de [length] a lo largo de [angle], en radianes desde el eje x hacia z. */
    fun box(center: Point, length: Float, width: Float, y0: Float, y1: Float, angle: Float = 0f) =
        rectangle(center, length, width, angle).let { frustum(it, y0, it, y1) }

    /** Techo a dos aguas sobre una caja. */
    fun roof(center: Point, length: Float, width: Float, y0: Float, y1: Float, angle: Float = 0f) =
        frustum(rectangle(center, length, width, angle), y0, rectangle(center, length, 0.02f, angle), y1)

    /** Dibujo plano pegado sobre una superficie: [right] y [up] son los ejes de esa superficie. */
    fun badge(shape: List<Point>, at: Float3, right: Float3, up: Float3) = apply {
        face(shape.map { at + right * it.x + up * it.z }, at - cross(right, up))
    }

    /** Tabla con la forma [outline], centrada en [at] y con los ejes [right] y [up]. */
    fun slab(outline: List<Point>, at: Float3, right: Float3, up: Float3, thickness: Float) = apply {
        val half = cross(right, up) * (thickness / 2)
        val (back, front) = listOf(at - half, at + half).map { middle -> outline.map { middle + right * it.x + up * it.z } }
        face(front, at)
        face(back, at)
        for (i in outline.indices) {
            val j = (i + 1) % outline.size
            face(listOf(back[i], back[j], front[j], front[i]), at)
        }
    }

    /**
     * La imagen de la celda [cell] de una grilla de [columns] por [rows], recortada con la forma [outline]. La celda
     * entera mide [width] por [height].
     */
    fun picture(
        outline: List<Point>, at: Float3, right: Float3, up: Float3,
        width: Float, height: Float, cell: Int, columns: Int, rows: Int,
    ) = apply {
        val first = vertices.size
        for (p in outline) {
            val uv = Float2(
                (cell % columns + 0.5f + p.x / width) / columns,
                1f - (cell / columns + 0.5f - p.z / height) / rows,
            )
            vertices += Geometry.Vertex(at + right * p.x + up * p.z, cross(right, up), uvCoordinate = uv)
        }
        for (i in 1 until outline.lastIndex) indices += listOf(first, first + i, first + i + 1)
    }

    fun append(other: MeshBuilder) = apply {
        val first = vertices.size
        vertices += other.vertices
        other.indices.forEach { indices += first + it }
    }

    /** Lo que esta malla tapa del sol, aplastado sobre el piso a la altura [y] y sin salirse del hexágono. */
    fun shadowOn(target: MeshBuilder, y: Float, center: Point, apothem: Float) {
        val flat = vertices.map { (it.position.shadowAt(y) - center).insideHexagon(apothem) + center }
        for ((a, b, c) in indices.chunked(3)) {
            val (p, q, r) = listOf(flat[a], flat[b], flat[c])
            // Alcanza con las caras que miran al sol: las de atrás tapan lo mismo.
            if ((q.z - p.z) * (r.x - p.x) - (q.x - p.x) * (r.z - p.z) > 1e-6f) target.flatPolygon(listOf(p, q, r), y)
        }
    }

    /** Sombra de una pieza entera: el contorno de todos sus puntos proyectados. */
    fun hullShadow(meshes: Collection<MeshBuilder>, y: Float) = apply {
        flatPolygon(convexHull(meshes.flatMap { mesh -> mesh.vertices.map { it.position.shadowAt(y) } }), y)
    }

    /** Cubo centrado en el origen, con los bordes redondeados. [half] es medio lado. */
    fun roundedCube(half: Float, radius: Float) = apply {
        val inner = half - radius
        val steps = List(CUBE_STEPS + 1) { -half + radius * it / CUBE_STEPS } + List(CUBE_STEPS + 1) { inner + radius * it / CUBE_STEPS }
        val axes = listOf(Float3(1f, 0f, 0f), Float3(0f, 1f, 0f), Float3(0f, 0f, 1f))
        for (side in 0 until 6) {
            val out = axes[side / 2] * (if (side % 2 == 0) 1f else -1f)
            val right = axes[(side / 2 + 1) % 3]
            val up = cross(out, right)
            val first = vertices.size
            for (v in steps) for (u in steps) {
                val p = out * half + right * u + up * v
                val core = Float3(p.x.coerceIn(-inner, inner), p.y.coerceIn(-inner, inner), p.z.coerceIn(-inner, inner))
                val normal = normalize(p - core)
                vertices += Geometry.Vertex(core + normal * radius, normal, uvCoordinate = Float2(0f, 0f))
            }
            val row = steps.size
            for (j in 0 until row - 1) for (i in 0 until row - 1) {
                val a = first + j * row + i
                indices += listOf(a, a + 1, a + row, a + 1, a + row + 1, a + row)
            }
        }
    }

    /** Punto de un dado: un disco apoyado en la cara que mira hacia [out], corrido [spot] del medio. */
    fun pip(out: Float3, right: Float3, spot: Point, half: Float, radius: Float) = apply {
        val up = cross(out, right)
        slab(circle(Point(0f, 0f), radius, 16), out * half + right * spot.x + up * spot.z, right, up, 0.012f)
    }

    /** Mancha plana con la forma [outline], que se tiene que ver entera desde el origen. */
    fun blob(outline: List<Point>, y: Float) = apply {
        val first = vertices.size
        for (p in outline + Point(0f, 0f)) {
            vertices += Geometry.Vertex(Float3(p.x, y, p.z), Float3(0f, 1f, 0f), uvCoordinate = Float2(0f, 0f))
        }
        val middle = first + outline.size
        // Siempre mirando para arriba, vaya para donde vaya el contorno.
        val (a, b) = outline[0] to outline[1]
        val isClockwise = a.x * b.z - a.z * b.x > 0
        for (i in outline.indices) {
            val (from, to) = first + i to first + (i + 1) % outline.size
            indices += if (isClockwise) listOf(middle, to, from) else listOf(middle, from, to)
        }
    }

    /** Franja plana entre dos contornos de la misma cantidad de puntos, uno adentro del otro. */
    fun band(inside: List<Point>, outside: List<Point>, y: Float) = apply {
        val below = Float3(0f, y - 1f, 0f)
        for (i in inside.indices) {
            val j = (i + 1) % inside.size
            face(listOf(inside[i], outside[i], outside[j], inside[j]).map { Float3(it.x, y, it.z) }, below)
        }
    }

    private fun flatPolygon(points: List<Point>, y: Float) {
        val first = vertices.size
        for (p in points) {
            vertices += Geometry.Vertex(Float3(p.x, y, p.z), Float3(0f, 1f, 0f), uvCoordinate = Float2(0f, 0f))
        }
        for (i in 1 until points.lastIndex) indices += listOf(first, first + i, first + i + 1)
    }

    /** Caja con el borde de arriba matado, para que agarre luz. */
    fun softBox(center: Point, length: Float, width: Float, y0: Float, y1: Float, angle: Float = 0f, bevel: Float = 0.03f) =
        apply {
            val base = rectangle(center, length, width, angle)
            frustum(base, y0, base, y1 - bevel)
            frustum(base, y1 - bevel, rectangle(center, length - 2 * bevel, width - 2 * bevel, angle), y1)
        }

    /**
     * Forma redonda como hecha en un torno: [profile] da el radio y la altura de cada anillo, de abajo a arriba.
     * Queda lisa, sin caras marcadas.
     */
    fun lathe(center: Point, profile: List<Pair<Float, Float>>, sides: Int = 12) = apply {
        val slopes = profile.zipWithNext { (r0, y0), (r1, y1) -> normalize(Float2(y1 - y0, r0 - r1)) }
        val first = vertices.size
        profile.forEachIndexed { ring, (radius, y) ->
            val n = normalize(slopes[maxOf(ring - 1, 0)] + slopes[minOf(ring, slopes.lastIndex)])
            for (i in 0..sides) {
                val a = 2 * PI * i / sides
                val (c, s) = cos(a).toFloat() to sin(a).toFloat()
                vertices += Geometry.Vertex(
                    Float3(center.x + c * radius, y, center.z + s * radius),
                    normalize(Float3(c * n.x, n.y, s * n.x)),
                    uvCoordinate = Float2(0f, 0f),
                )
            }
        }
        val row = sides + 1
        for (ring in 0 until profile.lastIndex) for (i in 0 until sides) {
            val a = first + ring * row + i
            indices += listOf(a, a + row, a + 1, a + 1, a + row, a + row + 1)
        }
    }

    fun ball(center: Point, y: Float, radius: Float, radiusY: Float = radius, sides: Int = 10) =
        lathe(center, arc(-PI / 2, radius, y, radiusY), sides)

    /** Media bola apoyada en el piso. */
    fun dome(center: Point, radius: Float, y0: Float, y1: Float, sides: Int = 14) =
        lathe(center, arc(0.0, radius, y0, y1 - y0), sides)

    private fun arc(from: Double, radius: Float, y: Float, radiusY: Float): List<Pair<Float, Float>> = List(7) {
        val a = from + (PI / 2 - from) * it / 6
        (radius * cos(a)).toFloat().coerceAtLeast(0.001f) to y + (radiusY * sin(a)).toFloat()
    }

    /** Anillos de puntos irregulares unidos por triángulos, para rocas y montañas. */
    fun crag(rings: List<List<Float3>>, inside: Float3) = apply {
        for ((low, high) in rings.zipWithNext()) for (i in low.indices) {
            val j = (i + 1) % low.size
            face(listOf(low[i], low[j], high[j]), inside)
            if (high[i] != high[j]) face(listOf(low[i], high[j], high[i]), inside)
        }
    }

    /** Disco con la imagen de la celda [cell] de una grilla de [grid] por [grid]. */
    fun decal(center: Point, radius: Float, y: Float, cell: Int, grid: Int) = apply {
        val sides = 24
        val u0 = (cell % grid + 0.5f) / grid
        val v0 = (cell / grid + 0.5f) / grid
        val first = vertices.size
        for (i in 0 until sides) {
            val a = -2 * PI * i / sides
            val (dx, dz) = cos(a).toFloat() to sin(a).toFloat()
            vertices += Geometry.Vertex(
                position = Float3(center.x + dx * radius, y, center.z + dz * radius),
                normal = Float3(0f, 1f, 0f),
                uvCoordinate = Float2(u0 + dx * 0.5f / grid, 1f - (v0 + dz * 0.5f / grid)),
            )
        }
        for (i in 1 until sides - 1) indices += listOf(first, first + i, first + i + 1)
    }

    fun ready() = ReadyMesh(vertices, indices)

    companion object {
        fun circle(center: Point, radius: Float, sides: Int, turn: Float = 0f): List<Point> = List(sides) {
            val a = turn + 2 * PI * it / sides
            center + Point((cos(a) * radius).toFloat(), (sin(a) * radius).toFloat())
        }

        fun rectangle(center: Point, length: Float, width: Float, angle: Float): List<Point> {
            val along = Point(cos(angle), sin(angle)) * (length / 2)
            val across = Point(-sin(angle), cos(angle)) * (width / 2)
            return listOf(along + across, along - across, Point(0f, 0f) - along - across, across - along)
                .map { center + it }
        }

        /** Rectángulo de [width] por [height] con las esquinas redondeadas, centrado en el origen. */
        fun roundedRectangle(width: Float, height: Float, radius: Float): List<Point> {
            val (x, z) = width / 2 - radius to height / 2 - radius
            return listOf(Point(x, z), Point(-x, z), Point(-x, -z), Point(x, -z)).flatMapIndexed { corner, center ->
                List(CORNER_STEPS + 1) {
                    val a = PI / 2 * (corner + it.toDouble() / CORNER_STEPS)
                    center + Point(cos(a).toFloat(), sin(a).toFloat()) * radius
                }
            }
        }

        private const val CORNER_STEPS = 5
        private const val CUBE_STEPS = 4

        /** Hexágono con la punta hacia arriba. */
        fun hexagon(center: Point, radius: Float): List<Point> = circle(center, radius, 6, (PI / 6).toFloat())
    }
}
