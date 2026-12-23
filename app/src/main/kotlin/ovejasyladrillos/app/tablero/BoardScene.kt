package ovejasyladrillos.app.tablero

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalResources
import com.google.android.filament.Engine
import com.google.android.filament.Fence
import io.github.sceneview.FrameRatePolicy
import io.github.sceneview.RenderInvalidator
import io.github.sceneview.RenderQuality
import io.github.sceneview.SceneScope
import io.github.sceneview.SceneView
import io.github.sceneview.loaders.MaterialLoader
import io.github.sceneview.math.Position
import io.github.sceneview.node.Node
import io.github.sceneview.rememberCameraNode
import io.github.sceneview.rememberEngine
import io.github.sceneview.rememberMainLightNode
import io.github.sceneview.rememberMaterialLoader
import io.github.sceneview.rememberView
import io.github.sceneview.texture.ImageTexture
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import ovejasyladrillos.app.R
import ovejasyladrillos.core.Board
import ovejasyladrillos.core.Building
import ovejasyladrillos.core.EdgeId
import ovejasyladrillos.core.Hex
import ovejasyladrillos.core.VertexId

/** Lo que hay puesto sobre el tablero. */
data class BoardPieces(val buildings: Map<VertexId, Building>, val roads: Map<EdgeId, Int>, val robber: Hex)

/** El tablero en 3D. No atiende toques: de eso se ocupa quien lo usa, con [BoardCamera.groundAt]. */
@Composable
fun BoardScene(
    board: Board,
    pieces: BoardPieces,
    spots: List<BoardTarget>,
    chosen: BoardTarget?,
    camera: BoardCamera,
    aspect: Float,
    modifier: Modifier = Modifier,
) {
    val engine = rememberEngine()
    val materials = rememberMaterialLoader(engine)
    val cameraNode = rememberCameraNode(engine) {
        focalLength = BoardCamera.FOCAL_LENGTH
        near = 1f
        far = 60f
    }
    LaunchedEffect(camera, aspect) {
        val (eye, height) = camera.eye(aspect)
        cameraNode.position = Position(eye.x, height, eye.z)
        cameraNode.lookAt(Position(camera.target.x, 0f, camera.target.z))
    }

    val resources = LocalResources.current
    val labels = remember(engine) {
        ImageTexture.Builder().bitmap(labelAtlas(resources.getFont(R.font.nunito))).build(engine)
    }
    // Mientras se calcula lo nuevo se sigue viendo lo anterior.
    val ground by produceState<ReadyBoard?>(null, board) { value = withContext(Dispatchers.Default) { readyBoard(board) } }
    val standing by produceState<Map<Color, ReadyMesh>?>(null, pieces) {
        value = withContext(Dispatchers.Default) { pieceMeshes(pieces.buildings, pieces.roads, pieces.robber).ready() }
    }
    val marks by produceState<Map<Color, ReadyMesh>?>(null, spots, chosen) {
        value = withContext(Dispatchers.Default) { spotMeshes(spots, chosen).ready() }
    }
    val view = rememberView(engine)
    val invalidator = remember { RenderInvalidator() }

    SceneView(
        modifier = modifier.fillMaxSize(),
        engine = engine,
        materialLoader = materials,
        view = view,
        cameraNode = cameraNode,
        mainLightNode = rememberMainLightNode(engine) {
            lightDirection = SUN
            intensity = MAIN_LIGHT
        },
        fillLightNode = null,
        cameraManipulator = null,
        onGestureListener = null,
        autoCenterContent = false,
        renderInvalidator = invalidator,
        renderQuality = RenderQuality.Default,
        frameRatePolicy = FrameRatePolicy.OnDemand(),
    ) {
        MeshGroup(ground) { root, ready ->
            root.add(engine, materials, ready.meshes)
            root.addChildNode(ready.labels.upload(engine, materials.createImageInstance(labels)))
        }
        MeshGroup(standing) { root, ready -> root.add(engine, materials, ready) }
        MeshGroup(marks) { root, ready -> root.add(engine, materials, ready) }
    }

    // Hasta que se dibuja el primer tablero, el hueco se ve del color del mar y no negro.
    var covered by remember { mutableStateOf(true) }
    val loaded = ground != null && standing != null
    LaunchedEffect(loaded) {
        if (!loaded) return@LaunchedEffect
        repeat(FRAMES_TO_SHOW) { withFrameNanos {} }
        // La placa va atrasada: recién cuando avisa que terminó esos cuadros hay algo para ver.
        val drawn = engine.createFence()
        try {
            while (drawn.wait(Fence.Mode.FLUSH, 0) == Fence.FenceStatus.TIMEOUT_EXPIRED) withFrameNanos {}
        } finally {
            engine.destroyFence(drawn)
        }
        covered = false
    }
    if (covered) Box(modifier.fillMaxSize().background(OPEN_SEA))

    // Va después de SceneView, que al empezar aplica su modo encima de lo que haya. No sirve partir del modo
    // rápido: baja la resolución hasta emborronar los números. Las sombras ya vienen en las mallas.
    LaunchedEffect(view) {
        view.isShadowingEnabled = false
        view.ambientOcclusionOptions = view.ambientOcclusionOptions.apply { enabled = false }
        view.bloomOptions = view.bloomOptions.apply { enabled = false }
        view.multiSampleAntiAliasingOptions = view.multiSampleAntiAliasingOptions.apply {
            enabled = true
            sampleCount = 4
        }
        invalidator.requestRender()
    }
}

private const val MAIN_LIGHT = 20_000f
private const val FRAMES_TO_SHOW = 4
private val OPEN_SEA = Color(0xFF0585CC)
private val CHOSEN = Color(0xFFFFFF3D)

private class ReadyBoard(val meshes: Map<Color, ReadyMesh>, val labels: ReadyMesh)

private suspend fun readyBoard(board: Board) = ReadyBoard(boardMeshes(board).ready(), labelMesh(board).ready())

/** Las marcas de los lugares que se pueden tocar. */
private fun spotMeshes(spots: List<BoardTarget>, chosen: BoardTarget?) = ColoredMeshes().apply {
    for (spot in spots) {
        if (spot == chosen) continue
        // El borde oscuro la despega de la arena y de la nieve.
        val size = if (spot is BoardTarget.OnVertex) 0.62f else 0.8f
        this[Palette.DARK].addHighlight(spot, size, top = 0.045f)
        this[Palette.WHITE].addHighlight(spot, size - 0.25f, top = 0.07f)
    }
    if (chosen != null) this[CHOSEN].addHighlight(chosen, size = 1f, top = 0.03f)
}

/** Nodo que se vuelve a armar entero cuando cambia [content], y libera lo que ocupaba en la placa. */
@Composable
private fun <T : Any> SceneScope.MeshGroup(content: T?, fill: (Node, T) -> Unit) {
    if (content == null) return
    key(content) {
        val meshes = remember { mutableListOf<MeshNode>() }
        Node(apply = {
            fill(this, content)
            childNodes.filterIsInstanceTo(meshes)
        })
        DisposableEffect(Unit) {
            onDispose {
                meshes.forEach(MeshNode::destroy)
            }
        }
    }
}

private fun Node.add(engine: Engine, materials: MaterialLoader, meshes: Map<Color, ReadyMesh>) {
    for ((color, mesh) in meshes) {
        addChildNode(mesh.upload(engine, materials.createColorInstance(color, metallic = 0f, roughness = 0.55f)))
    }
}
