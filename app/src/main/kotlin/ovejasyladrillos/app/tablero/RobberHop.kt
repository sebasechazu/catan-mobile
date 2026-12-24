package ovejasyladrillos.app.tablero

import io.github.sceneview.math.Position
import io.github.sceneview.node.Node
import ovejasyladrillos.core.Hex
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

/** El ladrón sobre el tablero. Su sombra va aparte porque se queda en el piso cuando salta. */
internal class RobberFigure(start: Hex) {
    var at: Point = start.center
        private set
    private var height = 0f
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
