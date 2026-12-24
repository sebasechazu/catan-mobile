package ovejasyladrillos.app.tablero

import android.graphics.BitmapFactory
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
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
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.MotionDurationScale
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.colorspace.ColorSpaces
import androidx.compose.ui.platform.LocalResources
import com.google.android.filament.Engine
import com.google.android.filament.Fence
import com.google.android.filament.MaterialInstance
import io.github.sceneview.FrameRatePolicy
import io.github.sceneview.RenderInvalidator
import io.github.sceneview.RenderQuality
import io.github.sceneview.SceneScope
import io.github.sceneview.SceneView
import io.github.sceneview.loaders.MaterialLoader
import io.github.sceneview.math.Position
import io.github.sceneview.math.Scale
import io.github.sceneview.node.Node
import io.github.sceneview.rememberCameraNode
import io.github.sceneview.rememberEngine
import io.github.sceneview.rememberMainLightNode
import io.github.sceneview.rememberMaterialLoader
import io.github.sceneview.rememberView
import io.github.sceneview.texture.ImageTexture
import kotlin.coroutines.coroutineContext
import kotlin.math.PI
import kotlin.math.cos
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import ovejasyladrillos.app.R
import ovejasyladrillos.app.partida.image
import ovejasyladrillos.core.Board
import ovejasyladrillos.core.Building
import ovejasyladrillos.core.DiceRoll
import ovejasyladrillos.core.EdgeId
import ovejasyladrillos.core.Hex
import ovejasyladrillos.core.Resource
import ovejasyladrillos.core.VertexId

/** Lo que hay puesto sobre el tablero. */
data class BoardPieces(val buildings: Map<VertexId, Building>, val roads: Map<EdgeId, Int>, val robber: Hex)

/**
 * Lo que está pasando sobre el tablero con una tirada: los dados que ruedan ([roll]) o los hexágonos que producen
 * ([lit]). [progress] dice cuánto pasó, de 0 a 1.
 */
class BoardAction(val roll: DiceRoll? = null, val lit: List<Hex> = emptyList(), val progress: () -> Float = { 1f })

/**
 * El tablero en 3D. Lo que [preview] cambia de [pieces] se ve translúcido. Con [isGuided] las marcas son todavía más
 * grandes y brillan más. No atiende toques: de eso se ocupa quien lo usa, con [BoardCamera.groundAt].
 */
@Composable
fun BoardScene(
    board: Board,
    pieces: BoardPieces,
    preview: BoardPieces?,
    spots: List<BoardTarget>,
    chosen: BoardTarget?,
    action: BoardAction?,
    camera: BoardCamera,
    aspect: Float,
    modifier: Modifier = Modifier,
    isGuided: Boolean = false,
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
    val portLabels = remember(engine) {
        val image = { resource: Resource -> BitmapFactory.decodeResource(resources, resource.image) }
        ImageTexture.Builder().bitmap(portAtlas(resources.getFont(R.font.nunito), image)).build(engine)
    }
    // Mientras se calcula lo nuevo se sigue viendo lo anterior.
    val ground by produceState<ReadyBoard?>(null, board) { value = withContext(Dispatchers.Default) { readyBoard(board) } }
    // Las piezas y la vista previa cambian juntas: al confirmar, la pieza no parpadea.
    var settled by remember(board) { mutableStateOf(pieces) }
    // Los colores se pueden cambiar en medio de la partida.
    val colors = PLAYER_COLORS
    val standing by produceState<ReadyPieces?>(null, pieces, settled, preview, colors) {
        value = withContext(Dispatchers.Default) {
            ReadyPieces(
                pieces.standingMeshes(preview, settled).ready(),
                preview?.previewMeshes(pieces)?.ready(),
                pieces.fallingMeshes(settled)?.ready()?.let { ReadyDrop(it, lands = pieces) },
            )
        }
    }
    val robber by produceState<Pair<Map<Color, ReadyMesh>, Map<Color, ReadyMesh>>?>(null) {
        value = withContext(Dispatchers.Default) { robberMeshes().let { (body, shadow) -> body.ready() to shadow.ready() } }
    }
    val marks by produceState<ReadyMarks?>(null, spots, chosen) {
        value = withContext(Dispatchers.Default) {
            ReadyMarks(spotMeshes(spots, chosen, isGuided).ready(), glowMesh(spots - setOfNotNull(chosen), isGuided)?.ready())
        }
    }
    val view = rememberView(engine)
    val invalidator = remember { RenderInvalidator() }
    // El agua, los barcos y las nubes se mueven todo el tiempo. Solo se dibuja a pleno cuando se mueve la cámara o el ladrón.
    var isLively by remember { mutableStateOf(false) }
    LaunchedEffect(camera, pieces, action) {
        isLively = true
        if (action != null) return@LaunchedEffect
        delay(LIVELY_TIME)
        isLively = false
    }
    val robberFigure = remember { MovingFigure(pieces.robber.center) }
    LaunchedEffect(pieces.robber) {
        val from = robberFigure.at
        val to = pieces.robber.center
        if (from == to) return@LaunchedEffect
        Animatable(0f).animateTo(1f, tween(ROBBER_TIME, easing = LinearEasing)) {
            val (point, height) = robberHop(from, to, value)
            robberFigure.moveTo(point, height)
            invalidator.requestRender()
        }
    }
    // Los dados se arman una sola vez; en cada tirada solo cambia cómo se mueven.
    val dice by produceState<List<Pair<Map<Color, ReadyMesh>, Map<Color, ReadyMesh>>>?>(null) {
        value = withContext(Dispatchers.Default) { List(2) { dieMeshes(it).ready() to dieShadow().ready() } }
    }
    val tray by produceState<List<Pair<Color, ReadyMesh>>?>(null) {
        value = withContext(Dispatchers.Default) {
            trayMeshes().let { (inside, edge) -> listOf(Palette.TRAY to inside.ready(), Palette.TRAY_EDGE to edge.ready()) }
        }
    }
    val roll = action?.roll
    val figures = remember(roll, action) { roll?.let(::DiceFigures) }
    val currentCamera by rememberUpdatedState(camera)
    LaunchedEffect(figures) {
        if (figures == null) return@LaunchedEffect
        snapshotFlow { action!!.progress() to currentCamera }.collect { (progress, camera) ->
            figures.place(progress, camera, aspect)
            figures.tray.zip(tray.orEmpty()) { node, (color, _) ->
                (node as MeshNode).materialInstance.setSeeThrough(color.copy(alpha = color.alpha * trayAlpha(progress)))
            }
            invalidator.requestRender()
        }
    }
    val lit = action?.lit.orEmpty()
    val harvest by produceState<ReadyHarvest?>(null, lit) {
        value = if (lit.isEmpty()) null else withContext(Dispatchers.Default) { readyHarvest(board, lit) }
    }
    val tokens = remember(harvest) { mutableListOf<Node>() }
    LaunchedEffect(harvest, action) {
        if (harvest == null || action == null) return@LaunchedEffect
        snapshotFlow { action.progress() }.collect { progress ->
            for (token in tokens) token.scale = Scale(tokenBeat(progress))
            invalidator.requestRender()
        }
    }
    // Las piezas nuevas caen y rebotan apenas.
    val drop = standing?.drop
    val falling = remember(drop) { MovingFigure(Point(0f, 0f), dropHeight(0f)) }
    LaunchedEffect(drop) {
        if (drop == null) return@LaunchedEffect
        Animatable(0f).animateTo(1f, tween(DROP_TIME, easing = LinearEasing)) {
            falling.moveTo(Point(0f, 0f), dropHeight(value))
            invalidator.requestRender()
        }
        settled = drop.lands
    }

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
        frameRatePolicy = FrameRatePolicy.OnDemand(if (isLively) null else CALM_FPS),
    ) {
        MeshGroup(ground) { root, ready ->
            root.add(engine, materials, ready.meshes)
            root.addChildNode(ready.labels.upload(engine, materials.createImageInstance(labels)))
            root.addChildNode(ready.ports.upload(engine, materials.createImageInstance(portLabels)))
        }
        // Todo el ambiente junto, con un solo reloj: por separado cada parte pedía sus propios cuadros.
        MeshGroup(ground?.moving, onFrame = { meshes, time ->
            ground?.moving?.place(meshes, time)
            invalidator.requestRender()
        }) { root, ready ->
            for (part in ready) root.add(engine, materials, part.meshes)
            ready.place(root.childNodes, 0f)
        }
        MeshGroup(standing?.placed) { root, ready -> root.add(engine, materials, ready) }
        MeshGroup(standing?.preview) { root, ready -> root.add(engine, materials, ready, PREVIEW_ALPHA) }
        MeshGroup(drop?.body) { root, ready ->
            root.add(engine, materials, ready)
            falling.attachBody(root)
        }
        MeshGroup(drop?.shadow) { root, ready -> root.add(engine, materials, ready) }
        MeshGroup(robber?.first) { root, ready ->
            root.add(engine, materials, ready)
            robberFigure.attachBody(root)
        }
        MeshGroup(robber?.second) { root, ready ->
            root.add(engine, materials, ready)
            robberFigure.attachShadow(root)
        }
        MeshGroup(harvest) { root, ready ->
            root.addChildNode(ready.rings.upload(engine, materials.createUnlitColorInstance(GLOW)))
            val light = GLOW.copy(alpha = 0.5f)
            root.addChildNode(ready.light.upload(engine, materials.createUnlitColorInstance(light).apply { setSeeThrough(light) }))
            for (token in ready.tokens) {
                val before = root.childNodes.toSet()
                root.add(engine, materials, token.body)
                root.addChildNode(token.label.upload(engine, materials.createImageInstance(labels)))
                for (node in root.childNodes - before) {
                    node.position = token.at
                    tokens += node
                }
            }
        }
        if (figures != null) key(figures) {
            MeshGroup(tray) { root, ready ->
                for ((color, mesh) in ready) {
                    val hidden = color.copy(alpha = 0f)
                    val material = materials.createUnlitColorInstance(color).apply { setSeeThrough(hidden) }
                    root.addChildNode(mesh.upload(engine, material).apply { setPriority(TRAY_PRIORITY) })
                }
                figures.tray = root.childNodes.toList()
            }
        }
        if (figures != null) dice?.forEach { (body, shadow) ->
            key(figures, body) {
                MeshGroup(shadow) { root, ready ->
                    root.add(engine, materials, ready)
                    // Las sombras van sobre la bandeja.
                    for (node in root.childNodes) (node as MeshNode).setPriority(TRAY_PRIORITY + 1)
                    figures.shadows += root.childNodes.toList()
                }
                MeshGroup(body) { root, ready ->
                    root.add(engine, materials, ready)
                    figures.bodies += root.childNodes.toList()
                    figures.place(action?.progress?.invoke() ?: 0f, camera, aspect)
                }
            }
        }
        MeshGroup(marks?.spots) { root, ready -> root.add(engine, materials, ready) }
        MeshGroup(marks?.glow, onFrame = { glow, time ->
            glow.single().materialInstance.setSeeThrough(GLOW.copy(alpha = glowAlpha(time, isGuided)))
            invalidator.requestRender()
        }) { root, ready ->
            val color = GLOW.copy(alpha = glowAlpha(0f, isGuided))
            root.addChildNode(ready.upload(engine, materials.createUnlitColorInstance(color).apply { setSeeThrough(color) }))
        }
    }

    // Hasta que se dibuja el primer tablero, el hueco se ve del color del mar y no negro.
    var covered by remember { mutableStateOf(true) }
    val loaded = ground != null && standing != null && robber != null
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
private const val CALM_FPS = 30
private const val FRAME_REST = 20L
private const val LIVELY_TIME = ROBBER_TIME + 200L
private val OPEN_SEA = Color(0xFF0585CC)
private val CHOSEN = Color(0xFFFFFF3D)


/** El resplandor de las marcas, y cuántos segundos tarda en latir. */
internal val GLOW = Color(0xFFFFD21F)
internal const val GLOW_PERIOD = 1.4f
/** Después del tablero y de las marcas, que usan la prioridad normal (4). */
private const val PREVIEW_PRIORITY = 5
private const val TRAY_PRIORITY = 6
private const val PREVIEW_ALPHA = 0.85f

private class ReadyPieces(val placed: Map<Color, ReadyMesh>, val preview: Map<Color, ReadyMesh>?, val drop: ReadyDrop?)

/** Piezas que están cayendo. Al apoyarse, el tablero queda como en [lands]. */
private class ReadyDrop(meshes: Map<Color, ReadyMesh>, val lands: BoardPieces) {
    val body = meshes - Palette.SHADOW
    val shadow = meshes.filterKeys { it == Palette.SHADOW }
}

private class ReadyMarks(val spots: Map<Color, ReadyMesh>, val glow: ReadyMesh?)

/**
 * Pone un color translúcido. El `setColor` de SceneView ya lo multiplica por su transparencia y el material lo
 * vuelve a hacer, así que cuanto más transparente, más oscuro se veía.
 */
private fun MaterialInstance.setSeeThrough(color: Color) {
    val linear = color.convert(ColorSpaces.LinearSrgb)
    setParameter("color", linear.red, linear.green, linear.blue, linear.alpha)
    // El material translúcido viene dibujándose por encima de todo, aunque tenga algo adelante.
    setDepthCulling(true)
}

/** Qué tan fuerte brillan las marcas a los [time] segundos: late suave, sin apagarse nunca. */
internal fun glowAlpha(time: Float, isGuided: Boolean = false): Float {
    val alpha = 0.5f - 0.35f * cos(2 * PI.toFloat() * time / GLOW_PERIOD)
    return if (isGuided) 0.4f + 0.6f * alpha else alpha
}

/**
 * Llama a [onFrame] con los segundos que pasaron, para movimientos lentos que no terminan: unas 30 veces por segundo
 * alcanzan y gastan menos batería. Con las animaciones apagadas en el celular queda quieto, en el punto más visible.
 */
internal suspend fun calmFrames(onFrame: (Float) -> Unit) {
    if (coroutineContext[MotionDurationScale]?.scaleFactor == 0f) return onFrame(GLOW_PERIOD / 2)
    val start = withFrameNanos { it }
    while (true) {
        withFrameNanos { now -> onFrame((now - start) / 1e9f) }
        delay(FRAME_REST)
    }
}

/** El resplandor alrededor de cada marca, todo en una sola malla. */
private fun glowMesh(spots: List<BoardTarget>, isGuided: Boolean): MeshBuilder? =
    if (spots.isEmpty()) null
    else MeshBuilder().apply { for (spot in spots) addHighlight(spot, (if (spot is BoardTarget.OnVertex) 1.05f else 1.7f) * markScale(isGuided), top = 0.03f) }

/** Cuánto agrandar las marcas para que se noten: en el tutorial, más. */
private fun markScale(isGuided: Boolean) = if (isGuided) 1.4f else 1.2f

private class ReadyBoard(
    val meshes: Map<Color, ReadyMesh>,
    val labels: ReadyMesh,
    val ports: ReadyMesh,
    val moving: List<ReadyPart>,
)

private class ReadyHarvest(val rings: ReadyMesh, val light: ReadyMesh, val tokens: List<ReadyToken>)

private class ReadyToken(val at: Position, val body: Map<Color, ReadyMesh>, val label: ReadyMesh)

private suspend fun readyHarvest(board: Board, hexes: List<Hex>) = ReadyHarvest(
    harvestRings(hexes).ready(),
    harvestLight(hexes).ready(),
    looseTokens(board, hexes).map { ReadyToken(it.at, it.body.ready(), it.label.ready()) },
)

private class ReadyPart(val meshes: Map<Color, ReadyMesh>, val pose: (Float) -> Pose)

/** Pone cada parte donde va a los [time] segundos. En [nodes] van las mallas de todas, una parte después de la otra. */
private fun List<ReadyPart>.place(nodes: Collection<Node>, time: Float) {
    val rest = nodes.iterator()
    for (part in this) {
        val pose = part.pose(time)
        repeat(part.meshes.size) {
            rest.next().apply {
                position = pose.position
                rotation = pose.rotation
                scale = pose.scale
            }
        }
    }
}

private suspend fun readyBoard(board: Board) = ReadyBoard(
    boardMeshes(board).ready(),
    labelMesh(board).ready(),
    portSignMesh(board).ready(),
    movingParts(board).map { ReadyPart(it.meshes.ready(), it.pose) },
)

/** Las marcas de los lugares que se pueden tocar. */
private fun spotMeshes(spots: List<BoardTarget>, chosen: BoardTarget?, isGuided: Boolean) = ColoredMeshes().apply {
    for (spot in spots) {
        if (spot == chosen) continue
        // El borde oscuro la despega de la arena y de la nieve.
        val size = if (spot is BoardTarget.OnVertex) 0.62f else 0.8f
        val scale = markScale(isGuided)
        this[Palette.DARK].addHighlight(spot, size * scale, top = 0.045f)
        this[GLOW].addHighlight(spot, (size - 0.25f) * scale, top = 0.07f)
    }
    if (chosen != null) this[CHOSEN].addHighlight(chosen, size = 1f, top = 0.03f)
}

/**
 * Nodo que se vuelve a armar entero cuando cambia [content], y libera lo que ocupaba en la placa. Con [onFrame] se
 * mueve sin rearmarse: recibe sus mallas y los segundos que pasaron. Con la app en segundo plano no hay cuadros.
 */
@Composable
private fun <T : Any> SceneScope.MeshGroup(
    content: T?,
    onFrame: ((List<MeshNode>, Float) -> Unit)? = null,
    fill: (Node, T) -> Unit,
) {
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
        if (onFrame != null) LaunchedEffect(Unit) {
            calmFrames { time -> onFrame(meshes, time) }
        }
    }
}

private fun Node.add(engine: Engine, materials: MaterialLoader, meshes: Map<Color, ReadyMesh>, alpha: Float = 1f) {
    for ((color, mesh) in meshes) {
        if (color == Palette.CLOUD_SHADOW || color == Palette.SOFT_SHADOW) {
            // Con luz encima, una sombra tan suave aclara en vez de oscurecer.
            addChildNode(mesh.upload(engine, materials.createUnlitColorInstance(color).apply { setSeeThrough(color) }))
            continue
        }
        val seen = color.copy(alpha = color.alpha * alpha)
        val material = materials.createColorInstance(seen, metallic = 0f, roughness = 0.55f)
        if (alpha == 1f) {
            addChildNode(mesh.upload(engine, material))
            continue
        }
        // Entre el tablero y el color se anota solo la profundidad: se transparenta el tablero, y no la pieza por dentro.
        if (color.alpha == 1f) {
            val depth = materials.createColorInstance(color).apply { setColorWrite(false) }
            addChildNode(mesh.upload(engine, depth).apply { setPriority(PREVIEW_PRIORITY) })
        }
        material.setSeeThrough(seen)
        addChildNode(mesh.upload(engine, material).apply { setPriority(PREVIEW_PRIORITY) })
    }
}
