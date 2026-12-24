package ovejasyladrillos.app.tablero

import androidx.compose.ui.geometry.Offset
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.sin

/** Cámara fija, inclinada. Solo cambian el punto al que mira y el acercamiento. */
data class BoardCamera(val target: Point = HOME, val zoom: Float = 1f) {
    private fun distance(aspect: Float): Float = max(FIT_DEPTH, FIT_WIDTH / aspect) / zoom

    /** Altura y posición de la cámara sobre el plano. */
    fun eye(aspect: Float): Pair<Point, Float> {
        val d = distance(aspect)
        return Point(target.x, target.z + d * COS) to d * SIN
    }

    /** Punto del tablero que se ve en ese lugar de la pantalla, o nada si apunta al cielo. */
    fun groundAt(xPx: Float, yPx: Float, widthPx: Int, heightPx: Int): Point? {
        val aspect = widthPx.toFloat() / heightPx
        val right = (2 * xPx / widthPx - 1) * TAN_HALF_FOV * aspect
        val up = (1 - 2 * yPx / heightPx) * TAN_HALF_FOV
        // Adelante es (0, -SIN, -COS) y arriba es (0, COS, -SIN).
        val dirY = -SIN + up * COS
        val dirZ = -COS - up * SIN
        if (dirY >= -0.01f) return null
        val (eye, eyeY) = eye(aspect)
        val t = eyeY / -dirY
        return Point(eye.x + right * t, eye.z + dirZ * t)
    }

    /** En qué lugar de la pantalla se ve el punto [p], a la altura [y]. Puede caer afuera. */
    fun screenAt(p: Point, y: Float, widthPx: Int, heightPx: Int): Offset {
        val aspect = widthPx.toFloat() / heightPx
        val (eye, eyeY) = eye(aspect)
        val (x, down, z) = Triple(p.x - eye.x, y - eyeY, p.z - eye.z)
        // Lo que queda atrás de la cámara no pasa: el tablero está siempre adelante.
        val depth = (-down * SIN - z * COS).coerceAtLeast(0.1f)
        val right = x / (depth * TAN_HALF_FOV * aspect)
        val up = (down * COS - z * SIN) / (depth * TAN_HALF_FOV)
        return Offset((right + 1) / 2 * widthPx, (1 - up) / 2 * heightPx)
    }

    /** Mueve la mirada sin alejarse del tablero. A la vista completa no se mueve. */
    fun panBy(delta: Point): BoardCamera = copy(target = limit(target + delta, zoom))

    /** Acerca o aleja [factor] veces, sin pasarse de la vista completa ni de [MAX_ZOOM]. */
    fun zoomedBy(factor: Float): BoardCamera {
        val next = (zoom * factor).coerceIn(1f, MAX_ZOOM)
        return BoardCamera(limit(target, next), next)
    }

    /** Si está acercada lo suficiente como para que tenga sentido volver a la vista completa. */
    val isClose: Boolean get() = zoom > 1.1f

    fun zoomedAt(p: Point): BoardCamera = BoardCamera(limit(p, ZOOMED), ZOOMED)

    companion object {
        /** Lo que acerca el doble toque. */
        const val ZOOMED = 2f
        const val MAX_ZOOM = 3f
        const val FOCAL_LENGTH = 40.0

        // El sensor de Filament mide 24 mm de alto.
        private const val TAN_HALF_FOV = (12.0 / FOCAL_LENGTH).toFloat()
        private val TILT = Math.toRadians(58.0)
        private val SIN = sin(TILT).toFloat()
        private val COS = cos(TILT).toFloat()
        private const val FIT_DEPTH = 18.3f
        private const val FIT_WIDTH = 20f
        private const val MAX_X = 4f
        private const val MAX_Z = 3.2f

        val HOME = Point(0f, -0.25f)

        /** Cuánto correr hacia la cámara algo que está a la altura [y] para que se lo vea sobre su lugar del piso. */
        fun towardsEye(y: Float): Float = y * COS / SIN

        /** Cuánto agrandar algo que está en [p] para que en la vista completa se vea igual de grande en todos lados. */
        fun sizeAt(p: Point): Float = 1f - (p.z - HOME.z) * COS / FIT_DEPTH

        /** Cuanto más cerca, más lejos del centro se puede mirar. Así, al alejar, vuelve al centro sin saltos. */
        private fun limit(p: Point, zoom: Float): Point {
            val room = (zoom - 1f).coerceIn(0f, 1f)
            return Point(
                p.x.coerceIn(HOME.x - MAX_X * room, HOME.x + MAX_X * room),
                p.z.coerceIn(HOME.z - (MAX_Z + HOME.z) * room, HOME.z + (MAX_Z - HOME.z) * room),
            )
        }
    }
}
