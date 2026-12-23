package ovejasyladrillos.app.tablero

import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalResources
import com.google.android.filament.Engine
import io.github.sceneview.FrameRatePolicy
import io.github.sceneview.RenderInvalidator
import io.github.sceneview.RenderQuality
import io.github.sceneview.SceneScope
import io.github.sceneview.SceneView
import io.github.sceneview.loaders.MaterialLoader
import io.github.sceneview.math.Position
import io.github.sceneview.node.GeometryNode
import io.github.sceneview.node.Node
import io.github.sceneview.rememberCameraNode
import io.github.sceneview.rememberEngine
import io.github.sceneview.rememberMainLightNode
import io.github.sceneview.rememberMaterialLoader
import io.github.sceneview.rememberView
import io.github.sceneview.safeDestroyGeometry
import io.github.sceneview.texture.ImageTexture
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
        MeshGroup(board) { root ->
            root.add(engine, materials, boardMeshes(board))
            val material = materials.createImageInstance(labels)
            root.addChildNode(
                GeometryNode(engine, labelMesh(board).build(engine), material, destroyMaterialsOnDispose = true),
            )
        }
        MeshGroup(pieces) { root ->
            root.add(engine, materials, pieceMeshes(pieces.buildings, pieces.roads, pieces.robber))
        }
        MeshGroup(spots to chosen) { root ->
            val marks = ColoredMeshes()
            for (spot in spots) {
                if (spot == chosen) continue
                // El borde oscuro la despega de la arena y de la nieve.
                val size = if (spot is BoardTarget.OnVertex) 0.62f else 0.8f
                marks[Palette.DARK].addHighlight(spot, size, top = 0.045f)
                marks[Palette.WHITE].addHighlight(spot, size - 0.25f, top = 0.07f)
            }
            if (chosen != null) marks[CHOSEN].addHighlight(chosen, size = 1f, top = 0.03f)
            root.add(engine, materials, marks)
        }
    }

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
private val CHOSEN = Color(0xFFFFFF3D)

/** Nodo que se vuelve a armar entero cuando cambia [content], y libera lo que ocupaba en la placa. */
@Composable
private fun SceneScope.MeshGroup(content: Any?, fill: (Node) -> Unit) {
    key(content) {
        val meshes = remember { mutableListOf<GeometryNode>() }
        Node(apply = {
            fill(this)
            childNodes.filterIsInstanceTo(meshes)
        })
        DisposableEffect(Unit) {
            onDispose {
                for (node in meshes) {
                    node.destroy()
                    node.engine.safeDestroyGeometry(node.geometry)
                }
            }
        }
    }
}

private fun Node.add(engine: Engine, materials: MaterialLoader, meshes: ColoredMeshes) {
    for ((color, mesh) in meshes.byColor) {
        val material = materials.createColorInstance(color, metallic = 0f, roughness = 0.55f)
        addChildNode(GeometryNode(engine, mesh.build(engine), material, destroyMaterialsOnDispose = true))
    }
}
