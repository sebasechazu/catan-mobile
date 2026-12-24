package ovejasyladrillos.app.tablero

import io.github.sceneview.math.Position
import io.github.sceneview.node.Node
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.sin

/** Lo que tarda el ladrón en llegar al nuevo hexágono, en milisegundos. */
const val ROBBER_TIME = 600

private const val HOP_HEIGHT = 0.55f

/** Hasta dónde llega con dos saltitos. Más lejos da tres. */
private const val NEAR = 4f

/** Por dónde va el ladrón cuando hizo [progress] (de 0 a 1) del camino: el punto del tablero y su altura. */
internal fun robberHop(from: Point, to: Point, progress: Float): Pair<Point, Float> {
    val hops = if (from.distanceTo(to) <= NEAR) 2 else 3
    return from + (to - from) * progress to abs(sin(PI * hops * progress)).toFloat() * HOP_HEIGHT
}

/** Algo que se mueve sobre el tablero, como el ladrón. Su sombra va aparte porque se queda en el piso cuando sube. */
internal class MovingFigure(start: Point, private var height: Float = 0f) {
    var at: Point = start
        private set
    private var body: List<Node> = emptyList()
    private var shadow: List<Node> = emptyList()

    // Se mueven las mallas y no el nodo que las junta: a ese, SceneView le vuelve a poner su lugar.
    fun attachBody(root: Node) { body = root.childNodes.toList(); place() }
    fun attachShadow(root: Node) { shadow = root.childNodes.toList(); place() }

    fun moveTo(point: Point, y: Float) {
        at = point
        height = y
        place()
    }

    private fun place() {
        for (node in body) node.position = Position(at.x, height, at.z)
        for (node in shadow) node.position = Position(at.x, 0f, at.z)
    }
}
