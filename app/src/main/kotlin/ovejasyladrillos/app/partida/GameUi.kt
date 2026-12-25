package ovejasyladrillos.app.partida

import androidx.activity.compose.BackHandler
import androidx.annotation.DrawableRes
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.waitForUpOrCancellation
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawOutline
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.inset
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay
import ovejasyladrillos.app.FitText
import ovejasyladrillos.app.Nunito
import ovejasyladrillos.app.PixelifySans
import ovejasyladrillos.app.R
import ovejasyladrillos.app.perfil.Avatar
import ovejasyladrillos.app.perfil.humanAvatar
import ovejasyladrillos.app.reglamento.RulesButton
import ovejasyladrillos.app.tablero.GLOW
import ovejasyladrillos.app.tablero.PLAYER_COLORS
import ovejasyladrillos.app.tablero.calmFrames
import ovejasyladrillos.app.tablero.glowAlpha
import ovejasyladrillos.app.tablero.playerSymbol
import ovejasyladrillos.app.tablero.symbolColor
import ovejasyladrillos.app.tablero.tableSeats
import ovejasyladrillos.app.tutorial.pointed
import ovejasyladrillos.core.DevCard
import ovejasyladrillos.core.LobbySeat
import ovejasyladrillos.core.Resource
import ovejasyladrillos.core.ResourceCounts

internal object Ui {
    val Bar = Color(0xFF070D1F)
    val Panel = Color(0xF20B1226)
    val PanelLight = Color(0xFF1E293B)
    val Line = Color(0x26FFFFFF)
    val Ink = Color(0xFF020617)
    val Faded = Color(0xFFCBD5E1)
    val Accent = Color(0xFFFBBF24)
    val Green = Color(0xFF059669)
    val Blue = Color(0xFF0369A1)
    val Purple = Color(0xFF9333EA)
    val Orange = Color(0xFFC2560C)
    val Red = Color(0xFFE11D48)
    val Shape = RoundedCornerShape(12.dp)
}

/** El fondo de las cartas de cada recurso. */
internal val Resource.color: Color
    get() = when (this) {
        Resource.WOOD -> Color(0xFF047857)
        Resource.BRICK -> Color(0xFFC2410C)
        Resource.WOOL -> Color(0xFF4D7C0F)
        Resource.GRAIN -> Color(0xFFB45309)
        Resource.ORE -> Color(0xFF475569)
    }

@get:DrawableRes
internal val Resource.image: Int
    get() = when (this) {
        Resource.WOOD -> R.drawable.recurso_madera
        Resource.BRICK -> R.drawable.recurso_arcilla
        Resource.WOOL -> R.drawable.recurso_lana
        Resource.GRAIN -> R.drawable.recurso_cereal
        Resource.ORE -> R.drawable.recurso_mineral
    }

@get:DrawableRes
internal val DevCard.image: Int
    get() = when (this) {
        DevCard.KNIGHT -> R.drawable.carta_caballero
        DevCard.ROAD_BUILDING -> R.drawable.carta_carreteras
        DevCard.YEAR_OF_PLENTY -> R.drawable.carta_abundancia
        DevCard.MONOPOLY -> R.drawable.carta_monopolio
        DevCard.VICTORY_POINT -> R.drawable.carta_punto_victoria
    }

/** La cara de quien está en ese lugar de la mesa. */
@DrawableRes
internal fun avatarAt(player: Int, name: String): Int = tableSeats?.getOrNull(player)?.image ?: avatarOf(name)

/** La que eligió. Si es de una versión más nueva, la oveja. */
internal val LobbySeat.image: Int
    @DrawableRes get() = if (isBot) avatarOf(name) else (Avatar.entries.find { it.name == avatar } ?: Avatar.SHEEP).image

/** La cara de cada jugador. Un lugar sin elegir lleva el robot. */
@DrawableRes
internal fun avatarOf(name: String?): Int = when (name) {
    Match.HUMAN -> humanAvatar.image
    "Yorch" -> R.drawable.avatar_yorch
    "Turco" -> R.drawable.avatar_turco
    "Gushtavo" -> R.drawable.avatar_gushtavo
    else -> R.drawable.avatar_compu
}

/** Lo mismo que [action], con el ruidito de los botones. */
@Composable
internal fun withClick(action: () -> Unit): () -> Unit {
    val sounds = LocalSounds.current
    return {
        sounds?.play(Sound.CLICK)
        action()
    }
}

@Composable
internal fun Icon(@DrawableRes icon: Int, size: Dp, tint: Color = Color.White, description: String? = null) =
    Image(painterResource(icon), description, Modifier.size(size), colorFilter = ColorFilter.tint(tint))

/** El alto de los botones de la barra de arriba. */
internal val ICON_BUTTON = 42.dp

/** Botón chico, solo con un icono. */
@Composable
internal fun IconButton(@DrawableRes icon: Int, description: String, onClick: () -> Unit) {
    Box(
        Modifier.size(ICON_BUTTON).clip(Ui.Shape).background(Ui.PanelLight).border(1.dp, Ui.Line, Ui.Shape).clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) { Icon(icon, 22.dp, description = description) }
}

/** Prende y apaga los sonidos. */
@Composable
internal fun SoundButton() {
    val sounds = LocalSounds.current ?: return
    if (sounds.isOn) IconButton(R.drawable.icono_sonido, "Apagar los sonidos", sounds::toggle)
    else IconButton(R.drawable.icono_sin_sonido, "Prender los sonidos", sounds::toggle)
}

@Composable
internal fun MainButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    primary: Boolean = true,
    color: Color = if (primary) Ui.Accent else Ui.PanelLight,
    @DrawableRes icon: Int? = null,
    badge: String? = null,
) {
    val ink = if (color == Ui.Accent || color == Color.White) Ui.Ink else Color.White
    val alpha = animateFloatAsState(if (enabled) 1f else 0.4f, tween(200), label = "encendido")
    Button(
        withClick(onClick),
        modifier.height(46.dp).graphicsLayer { this.alpha = alpha.value },
        enabled = enabled,
        shape = Ui.Shape,
        colors = ButtonDefaults.buttonColors(color, ink, color, ink),
        border = BorderStroke(1.5.dp, if (color == Ui.PanelLight) Ui.Line else Color(0x40000000)),
        contentPadding = PaddingValues(horizontal = 10.dp),
    ) {
        if (icon != null) {
            Icon(icon, 19.dp, ink)
            Spacer(Modifier.width(6.dp))
        }
        // Si no entra se achica un poco, en vez de cortarse.
        val density = LocalDensity.current
        var shrink by remember(text, density) { mutableFloatStateOf(1f) }
        Text(
            text, Modifier.weight(1f, fill = false),
            fontWeight = FontWeight.Black, fontSize = 15.sp * shrink, maxLines = 1, softWrap = false,
            onTextLayout = { if (it.didOverflowWidth && shrink > 0.75f) shrink -= 0.05f },
        )
        if (badge != null) {
            Text(
                badge,
                Modifier.padding(start = 6.dp).background(Color(0x40000000), RoundedCornerShape(8.dp)).padding(horizontal = 6.dp),
                fontWeight = FontWeight.Black, fontSize = 13.sp, lineHeight = 18.sp,
            )
        }
    }
}

/** Un borde dorado que late como las marcas del tablero, pero más leve. [description] lo cuenta a quien no lo ve. */
@Composable
internal fun Modifier.glowing(description: String): Modifier {
    val pulse = remember { mutableFloatStateOf(0f) }
    LaunchedEffect(Unit) { calmFrames { pulse.floatValue = glowAlpha(it) * 0.7f } }
    return semantics { stateDescription = description }.drawWithContent {
        drawContent()
        // Se lee acá para redibujar solo el borde, sin rearmar el botón.
        val width = 3.dp.toPx()
        inset(width / 2) {
            drawOutline(Ui.Shape.createOutline(size, layoutDirection, this), GLOW, pulse.floatValue, Stroke(width))
        }
    }
}

/** Si [isNext], es lo que toca en el tutorial: brilla y lo señala una flecha. */
@Composable
internal fun Modifier.next(isNext: Boolean): Modifier = if (isNext) glowing("Es lo que sigue").pointed(true) else this

/** El símbolo de cada jugador sobre su color, para no depender solo del color. */
@Composable
internal fun PlayerBadge(player: Int, size: Dp, modifier: Modifier = Modifier, color: Color = PLAYER_COLORS[player]) {
    Canvas(modifier.size(size)) {
        drawCircle(color)
        drawCircle(Color.White, style = Stroke(1.5.dp.toPx()))
        val path = Path()
        playerSymbol(player).forEachIndexed { i, p ->
            val x = center.x + p.x * this.size.width * 0.28f
            val y = center.y - p.z * this.size.height * 0.28f
            if (i == 0) path.moveTo(x, y) else path.lineTo(x, y)
        }
        path.close()
        drawPath(path, symbolColor(color))
    }
}

@Composable
internal fun Die(value: Int, size: Dp, color: Color) {
    val pip = if (color == Color.White) Ui.Ink else Color.White
    Canvas(Modifier.size(size).clearAndSetSemantics { contentDescription = "Dado $value" }) {
        drawRoundRect(color, cornerRadius = CornerRadius(this.size.width * 0.2f))
        val step = this.size.width * 0.26f
        fun dot(x: Int, y: Int) = drawCircle(pip, this.size.width * 0.09f, center + Offset(x * step, y * step))
        if (value % 2 == 1) dot(0, 0)
        if (value >= 2) { dot(-1, -1); dot(1, 1) }
        if (value >= 4) { dot(1, -1); dot(-1, 1) }
        if (value == 6) { dot(-1, 0); dot(1, 0) }
    }
}

@Composable
internal fun ResourceIcon(resource: Resource, size: Dp) =
    Image(painterResource(resource.image), resource.label, Modifier.size(size))

/** Levanta apenas una carta mientras [isUp], con un rebote suave. */
@Composable
internal fun Modifier.lifted(isUp: Boolean): Modifier {
    val lift by animateFloatAsState(
        if (isUp) 1f else 0f, spring(Spring.DampingRatioMediumBouncy, Spring.StiffnessMedium), label = "carta",
    )
    return graphicsLayer {
        translationY = -4.dp.toPx() * lift
        scaleX = 1f + 0.08f * lift
        scaleY = scaleX
    }
}

/** Se levanta mientras la tocan. No se queda con el toque: el botón que haya abajo anda igual. */
@Composable
internal fun Modifier.liftOnPress(): Modifier {
    var isPressed by remember { mutableStateOf(false) }
    var isUp by remember { mutableStateOf(false) }
    LaunchedEffect(isPressed) {
        // En un toque corto, que igual se llegue a ver.
        if (!isPressed) delay(MIN_LIFT)
        isUp = isPressed
    }
    return pointerInput(Unit) {
        awaitEachGesture {
            awaitFirstDown(requireUnconsumed = false)
            isPressed = true
            isUp = true
            waitForUpOrCancellation()
            isPressed = false
        }
    }.lifted(isUp)
}

private const val MIN_LIFT = 140L

/** La cantidad, sobre la esquina de una carta. */
@Composable
internal fun CountBadge(count: Int, modifier: Modifier = Modifier) = Text(
    "$count",
    modifier
        .widthIn(min = 20.dp)
        .background(Ui.Ink, CircleShape)
        .border(1.dp, Ui.Accent, CircleShape)
        .padding(horizontal = 5.dp),
    color = Ui.Accent, fontWeight = FontWeight.Black, fontSize = 13.sp, lineHeight = 19.sp, textAlign = TextAlign.Center,
)

/** Las cartas de [cards], con dibujo y cantidad. */
@Composable
internal fun CardsRow(cards: ResourceCounts, size: Dp = 26.dp, color: Color = Color.White) {
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
        for (resource in Resource.entries) {
            if (cards[resource] == 0) continue
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("${cards[resource]}", color = color, fontWeight = FontWeight.Bold, fontSize = 16.sp)
                ResourceIcon(resource, size)
            }
        }
    }
}

/**
 * Elegir cuántas cartas de cada recurso, hasta [max] de cada una. Con [hand], arriba de cada una dice cuántas
 * hay en la mano; sin ella, el nombre del recurso.
 */
@Composable
internal fun ResourcePicker(
    value: ResourceCounts,
    max: (Resource) -> Int,
    hand: ResourceCounts? = null,
    /** En el tutorial, el que hay que sumar. */
    pointed: Resource? = null,
    onChange: (ResourceCounts) -> Unit,
) {
    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        for (resource in Resource.entries) {
            val count = value[resource]
            val missing = hand != null && hand[resource] == 0
            Column(
                Modifier
                    .background(Ui.Ink.copy(alpha = 0.6f), RoundedCornerShape(10.dp))
                    .border(1.dp, if (count > 0) Ui.Accent else Color.Transparent, RoundedCornerShape(10.dp))
                    .padding(horizontal = 4.dp)
                    .alpha(if (missing) 0.45f else 1f),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    // La que se elige se levanta de la mesa.
                    Box(Modifier.lifted(count > 0)) { ResourceIcon(resource, 28.dp) }
                    Text(
                        if (hand == null) resource.label.replaceFirstChar(Char::uppercase) else "Tenés ${hand[resource]}",
                        color = if (hand == null) Ui.Faded else Ui.Accent,
                        fontWeight = FontWeight.Bold,
                        fontSize = 13.sp,
                        maxLines = 1,
                    )
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    StepButton("−", "Sacar ${resource.label}", count > 0) { onChange(value - ResourceCounts.of(resource)) }
                    Text(
                        "$count",
                        Modifier.widthIn(min = 22.dp),
                        color = Color.White,
                        fontWeight = FontWeight.Black,
                        fontSize = 18.sp,
                        textAlign = TextAlign.Center,
                    )
                    StepButton("+", "Sumar ${resource.label}", count < max(resource), Modifier.next(resource == pointed)) {
                        onChange(value + ResourceCounts.of(resource))
                    }
                }
            }
        }
    }
}

@Composable
private fun StepButton(text: String, description: String, enabled: Boolean, modifier: Modifier = Modifier, onClick: () -> Unit) {
    Box(
        modifier
            .size(38.dp, 38.dp)
            .clip(CircleShape)
            .clickable(enabled, onClick = withClick(onClick))
            .clearAndSetSemantics { contentDescription = description }
            .alpha(if (enabled) 1f else 0.3f),
        contentAlignment = Alignment.Center,
    ) {
        Text(text, color = Color.White, fontSize = 24.sp, fontWeight = FontWeight.Bold)
    }
}

/** Opción que se puede marcar. */
@Composable
internal fun Choice(
    text: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    @DrawableRes icon: Int? = null,
    color: Color = Ui.Green,
) = MainButton(
    text,
    onClick,
    modifier.semantics { this.selected = selected },
    color = if (selected) color else Ui.PanelLight,
    icon = icon,
)

/** Iguala los márgenes izquierdo y derecho al mayor de los dos, para que la cámara no deje un lado más ancho. */
internal fun WindowInsets.symmetricHorizontal(): WindowInsets = object : WindowInsets {
    override fun getLeft(density: Density, layoutDirection: LayoutDirection): Int =
        maxOf(this@symmetricHorizontal.getLeft(density, layoutDirection), this@symmetricHorizontal.getRight(density, layoutDirection))

    override fun getTop(density: Density): Int = this@symmetricHorizontal.getTop(density)

    override fun getRight(density: Density, layoutDirection: LayoutDirection): Int =
        maxOf(this@symmetricHorizontal.getLeft(density, layoutDirection), this@symmetricHorizontal.getRight(density, layoutDirection))

    override fun getBottom(density: Density): Int = this@symmetricHorizontal.getBottom(density)
}

/** La barra de arriba de una pantalla que se abre desde otra: cómo volver, el título y lo que haga falta a la derecha. */
@Composable
internal fun ScreenBar(title: String, closeName: String, onClose: () -> Unit, content: @Composable RowScope.() -> Unit = {}) {
    Row(
        Modifier
            .fillMaxWidth()
            .windowInsetsPadding(WindowInsets.safeDrawing.symmetricHorizontal().only(WindowInsetsSides.Horizontal + WindowInsetsSides.Top))
            .padding(horizontal = 16.dp)
            .height(58.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        IconButton(R.drawable.icono_izquierda, closeName, withClick(onClose))
        Text(
            title, Modifier.weight(1f),
            color = Ui.Accent, fontFamily = PixelifySans, fontWeight = FontWeight.Bold, fontSize = 28.sp, maxLines = 1,
        )
        content()
    }
}

/** Los títulos chicos de cada parte. */
@Composable
internal fun Label(text: String, modifier: Modifier = Modifier) = Text(
    text.uppercase(), modifier,
    color = Ui.Accent, fontWeight = FontWeight.Black, fontSize = 12.sp, lineHeight = 15.sp, letterSpacing = 0.5.sp,
)

/** El globito con lo que dice un jugador. Si es largo se corta, para no tapar las pestañas: entero está en el chat. No recibe toques. */
@Composable
internal fun SpeechBubble(text: String, modifier: Modifier = Modifier) = Text(
    text,
    modifier
        .widthIn(max = 240.dp)
        .background(Color.White, Ui.Shape)
        .border(2.dp, Ui.Accent, Ui.Shape)
        .padding(horizontal = 9.dp, vertical = 5.dp)
        .semantics { liveRegion = LiveRegionMode.Polite },
    color = Ui.Ink, fontWeight = FontWeight.Bold, fontSize = 13.sp, lineHeight = 16.sp, maxLines = 2, overflow = TextOverflow.Ellipsis,
)

private val NUMBERS = Regex("""\+?\d+(\.\d+)*""")

/** Los números con la letra común: en la pixelada, el 5 parece una S. */
private fun readableNumbers(title: String): AnnotatedString = buildAnnotatedString {
    append(title)
    for (number in NUMBERS.findAll(title)) {
        addStyle(SpanStyle(fontFamily = Nunito, fontWeight = FontWeight.Black), number.range.first, number.range.last + 1)
    }
}

/** Ventana sobre el tablero. Sin [onDismiss] hay que contestarla para seguir. */
@Composable
internal fun GameDialog(
    title: String,
    onDismiss: (() -> Unit)? = null,
    border: Color = Ui.Accent,
    header: (@Composable RowScope.() -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit,
) {
    if (onDismiss != null) BackHandler(onBack = onDismiss)
    Box(
        Modifier
            .fillMaxSize()
            .background(Color(0xB3020617))
            .clickable(remember { MutableInteractionSource() }, indication = null) { onDismiss?.invoke() }
            .windowInsetsPadding(WindowInsets.safeDrawing.symmetricHorizontal())
            .padding(6.dp),
        contentAlignment = Alignment.Center,
    ) {
        FitText {
            Column(
                Modifier
                    .width(IntrinsicSize.Max)
                    .border(2.dp, border, Ui.Shape)
                    .background(Ui.Panel, Ui.Shape)
                    // Tocar adentro no la cierra.
                    .clickable(remember { MutableInteractionSource() }, indication = null) {}
                    .padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(9.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    if (header != null) {
                        header()
                        Spacer(Modifier.weight(1f))
                    } else {
                        Text(
                            readableNumbers(title), Modifier.weight(1f).padding(end = 12.dp),
                            color = Color.White, fontFamily = PixelifySans, fontWeight = FontWeight.Bold, fontSize = 24.sp, maxLines = 1,
                        )
                    }
                    // Las que hay que contestar tapan la barra de arriba: el reglamento también se abre desde acá.
                    if (onDismiss != null) IconButton(R.drawable.icono_cerrar, "Cerrar", onDismiss) else RulesButton()
                }
                content()
            }
        }
    }
}

@Composable
internal fun Body(text: String, color: Color = Color.White) = Text(text, color = color, fontSize = 15.sp)
