package ovejasyladrillos.app.tutorial

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.FloatState
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import kotlin.math.PI
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.roundToInt
import ovejasyladrillos.app.partida.Ui
import ovejasyladrillos.app.tablero.BoardCamera
import ovejasyladrillos.app.tablero.BoardTarget
import ovejasyladrillos.app.tablero.GLOW_PERIOD
import ovejasyladrillos.app.tablero.ROBBER_HEIGHT
import ovejasyladrillos.app.tablero.ROBBER_OFFSET
import ovejasyladrillos.app.tablero.calmFrames
import ovejasyladrillos.app.tablero.center
import ovejasyladrillos.core.Hex

/** Los botones que hay que señalar con una flecha. Falta fuera del tutorial. */
internal val LocalLessonPointer = staticCompositionLocalOf<LessonPointer?> { null }

/** Dónde está cada botón señalado, medido en toda la pantalla. */
internal class LessonPointer {
    class Spot(val bounds: Rect, val fromSide: Boolean)

    val spots = mutableStateMapOf<Any, Spot>()
}

/** Si [isOn], una flecha señala esto: desde arriba o, con [fromSide], desde la derecha. */
@Composable
internal fun Modifier.pointed(isOn: Boolean, fromSide: Boolean = false): Modifier {
    val pointer = LocalLessonPointer.current
    if (!isOn || pointer == null) return this
    val key = remember { Any() }
    DisposableEffect(pointer) { onDispose { pointer.spots -= key } }
    return onGloballyPositioned { pointer.spots[key] = LessonPointer.Spot(it.boundsInRoot(), fromSide) }
}

/** Las flechas de los botones señalados. Va por encima de todo, también de las ventanas, y no recibe toques. */
@Composable
internal fun LessonPointers(pointer: LessonPointer) {
    if (pointer.spots.isEmpty()) return
    val time = lessonTime()
    val origin = remember { arrayOf(Offset.Zero) }
    Canvas(Modifier.fillMaxSize().onGloballyPositioned { origin[0] = it.positionInRoot() }) {
        for (spot in pointer.spots.values) {
            // Mientras entra o sale puede no verse.
            if (spot.bounds.isEmpty) continue
            val at = spot.bounds.translate(-origin[0])
            val lift = BUTTON_GAP.toPx() + hop(time.floatValue).toPx()
            if (spot.fromSide) rotate(90f, at.centerRight) { arrow(at.centerRight - Offset(0f, lift)) }
            else arrow(at.topCenter - Offset(0f, lift))
        }
    }
}

/**
 * Una flecha que sube y baja sobre [target], el lugar del tablero que pide el paso. Va por encima del tablero para
 * que no la tape nada, y tocarla es lo mismo que tocar el lugar. Si hay que mover al ladrón, otra señala dónde está
 * ([robber]) y unas puntas van de uno al otro.
 */
@Composable
internal fun LessonArrow(target: BoardTarget, robber: Hex?, camera: () -> BoardCamera, onChoose: () -> Unit) {
    val time = lessonTime()
    BoxWithConstraints(Modifier.fillMaxSize()) {
        val width = constraints.maxWidth
        val height = constraints.maxHeight
        if (robber != null) Canvas(Modifier.fillMaxSize()) {
            val from = robber.center + ROBBER_OFFSET
            val foot = camera().screenAt(from, 0f, width, height)
            val end = camera().screenAt(target.center, 0f, width, height)
            val angle = Math.toDegrees(atan2(end.y - foot.y, end.x - foot.x).toDouble()).toFloat()
            repeat(TRAIL) { i ->
                val along = (i + time.floatValue / GLOW_PERIOD % 1f) / TRAIL
                val at = foot + (end - foot) * (0.15f + 0.7f * along)
                rotate(angle, at) { chevron(at) }
            }
            arrow(camera().screenAt(from, ROBBER_HEIGHT, width, height) - Offset(0f, hop(time.floatValue).toPx()))
        }
        val gap = if (target is BoardTarget.OnEdge) EDGE_GAP else GAP
        Box(
            Modifier
                .offset {
                    val at = camera().screenAt(target.center, 0f, width, height)
                    val lift = gap + hop(time.floatValue)
                    IntOffset((at.x - SIZE.width.toPx() / 2).roundToInt(), (at.y - SIZE.height.toPx() - lift.toPx()).roundToInt())
                }
                .size(SIZE)
                .clickable(interactionSource = null, indication = null, onClick = onChoose)
                .semantics { contentDescription = "Elegir el lugar que señala la flecha" },
        ) { Canvas(Modifier.fillMaxSize()) { arrow(Offset(size.width / 2, size.height)) } }
    }
}

/** Los segundos que pasaron. Con las animaciones apagadas en el celular queda quieto. */
@Composable
private fun lessonTime(): FloatState {
    val time = remember { mutableFloatStateOf(0f) }
    LaunchedEffect(Unit) { calmFrames { time.floatValue = it } }
    return time
}

private fun hop(time: Float): Dp = HOP * (0.5f + 0.5f * cos(2 * PI.toFloat() * time / GLOW_PERIOD))

/** Una flecha para abajo con la punta en [tip]. */
private fun DrawScope.arrow(tip: Offset) {
    val edge = EDGE.toPx()
    val half = SIZE.width.toPx() / 2 - edge
    val top = tip.y - SIZE.height.toPx() + edge
    val bottom = tip.y - edge
    val neck = top + (bottom - top) * 0.45f
    val shaft = half * 0.48f
    outlined(listOf(
        Offset(tip.x - shaft, top), Offset(tip.x + shaft, top), Offset(tip.x + shaft, neck), Offset(tip.x + half, neck),
        Offset(tip.x, bottom), Offset(tip.x - half, neck), Offset(tip.x - shaft, neck),
    ))
}

/** Una punta hacia la derecha, centrada en [at]. */
private fun DrawScope.chevron(at: Offset) {
    val r = 6.dp.toPx()
    outlined(listOf(at + Offset(-r, -r), at + Offset(r, 0f), at + Offset(-r, r), at + Offset(-r * 0.4f, 0f)))
}

/** Los dos bordes la despegan de cualquier fondo, claro u oscuro. */
private fun DrawScope.outlined(points: List<Offset>) {
    val shape = Path().apply {
        points.forEachIndexed { i, p -> if (i == 0) moveTo(p.x, p.y) else lineTo(p.x, p.y) }
        close()
    }
    drawPath(shape, Color.White, style = Stroke(EDGE.toPx() * 2, join = StrokeJoin.Round))
    drawPath(shape, Ui.Ink, style = Stroke(EDGE.toPx(), join = StrokeJoin.Round))
    drawPath(shape, Ui.Accent)
}

private const val TRAIL = 3
private val SIZE = DpSize(38.dp, 46.dp)
private val EDGE = 3.dp
private val GAP = 10.dp
/** El camino sube hacia los costados del medio: más lejos, para no taparlo. */
private val EDGE_GAP = 23.dp
private val BUTTON_GAP = 2.dp
private val HOP = 10.dp
