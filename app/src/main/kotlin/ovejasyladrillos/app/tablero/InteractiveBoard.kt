package ovejasyladrillos.app.tablero

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.pointerInput
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import ovejasyladrillos.core.Board

/** La cámara del tablero y sus movimientos suaves. */
class BoardCameraState(private val scope: CoroutineScope) {
    var camera by mutableStateOf(BoardCamera())
        private set
    private var moving: Job? = null

    fun showAll() = moveTo(BoardCamera())

    /** Lo mismo que el doble toque, en el medio del tablero. */
    fun zoomIn() = moveTo(camera.zoomedAt(camera.target))

    fun moveTo(end: BoardCamera) {
        val start = camera
        moving?.cancel()
        moving = scope.launch {
            Animatable(0f).animateTo(1f, tween(300)) {
                camera = BoardCamera(
                    start.target + (end.target - start.target) * value,
                    start.zoom + (end.zoom - start.zoom) * value,
                )
            }
        }
    }

    fun jumpTo(next: BoardCamera) {
        moving?.cancel()
        camera = next
    }
}

@Composable
fun rememberBoardCameraState(): BoardCameraState {
    val scope = rememberCoroutineScope()
    return remember { BoardCameraState(scope) }
}

/** El tablero con sus gestos: tocar un lugar de [spots], doble toque, pellizco y arrastre. */
@Composable
fun InteractiveBoard(
    board: Board,
    pieces: BoardPieces,
    preview: BoardPieces?,
    spots: List<BoardTarget>,
    chosen: BoardTarget?,
    cameraState: BoardCameraState,
    onChoose: (BoardTarget?) -> Unit,
    modifier: Modifier = Modifier,
    action: BoardAction? = null,
    isGuided: Boolean = false,
) {
    val currentSpots by rememberUpdatedState(spots)
    val currentOnChoose by rememberUpdatedState(onChoose)
    BoxWithConstraints(modifier) {
        val width = constraints.maxWidth
        val height = constraints.maxHeight
        BoardScene(board, pieces, preview, spots, chosen, action, cameraState.camera, aspect = width.toFloat() / height, isGuided = isGuided)
        Box(
            Modifier
                .fillMaxSize()
                .pointerInput(width, height) {
                    detectTapGestures(
                        onTap = { p ->
                            val at = cameraState.camera.groundAt(p.x, p.y, width, height)
                            currentOnChoose(at?.let { nearestSpot(it, currentSpots) })
                        },
                        onDoubleTap = { p ->
                            val camera = cameraState.camera
                            val at = camera.groundAt(p.x, p.y, width, height)
                            cameraState.moveTo(if (camera.isClose || at == null) BoardCamera() else camera.zoomedAt(at))
                        },
                    )
                }
                .pointerInput(width, height) {
                    // Un dedo arrastra; dos dedos además acercan. Lo que está entre los dedos queda entre los dedos.
                    detectTransformGestures { centroid, pan, zoom, _ ->
                        val camera = cameraState.camera
                        val before = centroid - pan
                        val from = camera.groundAt(before.x, before.y, width, height)
                        val scaled = camera.zoomedBy(zoom)
                        val to = scaled.groundAt(centroid.x, centroid.y, width, height)
                        cameraState.jumpTo(if (from != null && to != null) scaled.panBy(from - to) else scaled)
                    }
                },
        )
    }
}
