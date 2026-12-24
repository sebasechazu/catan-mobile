package ovejasyladrillos.app.tablero

/** Lo que tarda una pieza nueva en caer y quedar quieta, en milisegundos. */
const val DROP_TIME = 420

/** Cuándo toca el tablero por primera vez: ahí va el ruido. */
const val LANDING_TIME = 260L

private const val DROP_HEIGHT = 1.5f
private const val BOUNCE_HEIGHT = 0.13f
private const val LANDING = LANDING_TIME.toFloat() / DROP_TIME

/** A qué altura está la pieza cuando hizo [progress] (de 0 a 1) de la caída: baja cada vez más rápido y rebota una vez. */
internal fun dropHeight(progress: Float): Float {
    if (progress < LANDING) return DROP_HEIGHT * (1 - (progress / LANDING).let { it * it })
    val bounce = (progress - LANDING) / (1 - LANDING)
    return BOUNCE_HEIGHT * 4 * bounce * (1 - bounce)
}

/** Si acá hay alguna construcción o camino que no está en [settled]. */
internal fun BoardPieces.hasNewPieces(settled: BoardPieces): Boolean =
    buildings.any { (vertex, it) -> settled.buildings[vertex] != it } || roads.keys.any { it !in settled.roads }
