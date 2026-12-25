package ovejasyladrillos.app.partida

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.AnimationVector1D
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlin.math.PI
import kotlin.math.sin
import ovejasyladrillos.app.R
import ovejasyladrillos.app.tablero.PLAYER_COLORS
import ovejasyladrillos.app.tablero.tableSeats
import ovejasyladrillos.core.PlayerGameView
import ovejasyladrillos.core.Username

/** Los lugares de quienes no tienen la partida abierta. */
internal val LocalAway = compositionLocalOf { emptySet<Int>() }

/** Una esquina del tablero. */
internal enum class Corner(val isTop: Boolean, val isStart: Boolean) {
    TOP_START(true, true),
    TOP_END(true, false),
    BOTTOM_START(false, true),
    BOTTOM_END(false, false),
}

/** Dónde va cada jugador: [me] abajo a la izquierda y los rivales en las otras, siguiendo la ronda. */
internal fun corners(players: Int, me: Int): Map<Int, Corner> =
    (0 until players).associate { turns -> (me + turns) % players to SEATS[turns] }

private val SEATS = listOf(Corner.BOTTOM_START, Corner.TOP_START, Corner.TOP_END, Corner.BOTTOM_END)

/**
 * Los jugadores en las esquinas del tablero, con lo que dice [said]. [flying] es la carta robada y [moves] las otras
 * que todavía no llegaron. La ficha de quien acaba de tomar [award] brilla. El detalle de [selected] se abre al lado de su ficha.
 */
@Composable
internal fun BoxScope.Seats(
    view: PlayerGameView,
    said: Said?,
    flying: Theft?,
    moves: TableMoves?,
    award: Award?,
    selected: Int?,
    onSelect: (Int?) -> Unit,
    modifier: Modifier = Modifier,
) {
    if (selected != null) {
        // Tocar afuera cierra el detalle, sin elegir nada en el tablero.
        Box(Modifier.fillMaxSize().clickable(remember { MutableInteractionSource() }, indication = null) { onSelect(null) })
    }
    Box(modifier.matchParentSize().padding(8.dp)) {
        for ((player, corner) in corners(view.players.size, view.player)) {
            val isOpen = player == selected
            val phrase = said?.text?.takeIf { said.player == player && selected == null }
            Column(
                Modifier.align(
                    when (corner) {
                        Corner.TOP_START -> Alignment.TopStart
                        Corner.TOP_END -> Alignment.TopEnd
                        Corner.BOTTOM_START -> Alignment.BottomStart
                        Corner.BOTTOM_END -> Alignment.BottomEnd
                    },
                ),
                verticalArrangement = Arrangement.spacedBy(6.dp),
                horizontalAlignment = if (corner.isStart) Alignment.Start else Alignment.End,
            ) {
                if (!corner.isTop) SeatPopups(view, player, corner, isOpen, phrase) { onSelect(null) }
                PlayerSeat(view, player, view.shownCards(player, flying, moves), award?.takeIf { it.player == player }, corner, isOpen) { onSelect(if (isOpen) null else player) }
                if (corner.isTop) SeatPopups(view, player, corner, isOpen, phrase) { onSelect(null) }
            }
        }
    }
}

/** Lo que se abre al lado de una ficha: su detalle o lo que dice. Comparten el lugar para que ninguno empuje al otro. */
@Composable
private fun SeatPopups(view: PlayerGameView, player: Int, corner: Corner, isOpen: Boolean, phrase: String?, onClose: () -> Unit) {
    // Mientras el globito se va, sigue mostrando lo último que dijo.
    var lastPhrase by remember { mutableStateOf("") }
    if (phrase != null) lastPhrase = phrase
    Box(
        contentAlignment = when (corner) {
            Corner.TOP_START -> Alignment.TopStart
            Corner.TOP_END -> Alignment.TopEnd
            Corner.BOTTOM_START -> Alignment.BottomStart
            Corner.BOTTOM_END -> Alignment.BottomEnd
        },
    ) {
        GrowFromSeat(phrase != null, corner) { SpeechBubble(lastPhrase) }
        GrowFromSeat(isOpen, corner) { SeatDetail(view, player, onClose) }
    }
}

/** Aparece creciendo desde la ficha y se va achicándose hacia ella. */
@Composable
private fun GrowFromSeat(visible: Boolean, corner: Corner, content: @Composable () -> Unit) {
    val origin = TransformOrigin(if (corner.isStart) 0.1f else 0.9f, if (corner.isTop) 0f else 1f)
    AnimatedVisibility(
        visible,
        enter = fadeIn(tween(160)) + scaleIn(tween(220), initialScale = 0.4f, transformOrigin = origin),
        exit = fadeOut(tween(160)) + scaleOut(tween(180), targetScale = 0.4f, transformOrigin = origin),
    ) { content() }
}

/** Lo esencial de un jugador: quién es, sus puntos visibles y cuántas cartas tiene. */
@Composable
private fun PlayerSeat(view: PlayerGameView, player: Int, cards: Int, award: Award?, corner: Corner, isOpen: Boolean, onClick: () -> Unit) {
    val name = view.players[player].id
    val points = view.visiblePoints(player)
    val isActive = player == view.activePlayer
    val isAway = player in LocalAway.current
    val pulse = rememberTurnPulse(isActive)
    val shine = remember { Animatable(1f) }
    LaunchedEffect(award) {
        if (award == null) return@LaunchedEffect
        shine.snapTo(0f)
        shine.animateTo(1f, tween(SHINE_TIME, easing = LinearEasing))
    }
    val avatar = @Composable {
        Box {
            Image(
                painterResource(avatarAt(player, name)), null,
                Modifier.size(42.dp).clip(CircleShape).background(Ui.PanelLight).border(3.dp, PLAYER_COLORS[player], CircleShape).alpha(if (isAway) 0.35f else 1f),
            )
            if (isAway) Box(Modifier.align(Alignment.Center)) { Icon(R.drawable.icono_sin_conexion, 22.dp) }
            PlayerBadge(player, 17.dp, Modifier.align(if (corner.isStart) Alignment.BottomEnd else Alignment.BottomStart))
        }
    }
    Row(
        Modifier
            .turnPulse { pulse.value }
            // Dos destellos: con cada uno sale también un aro.
            .turnPulse { shine.value.beat }
            .clip(CircleShape)
            .shine { shine.value.beat }
            .background(Ui.Panel)
            .border(
                if (isActive) 3.dp else 1.dp,
                if (isActive) Ui.Accent else if (isOpen) Color.White else Ui.Line,
                CircleShape,
            )
            .clickable(onClick = withClick(onClick))
            .clearAndSetSemantics {
                contentDescription = "$name: $points puntos, $cards cartas" +
                    (if (isActive) ", está jugando" else "") + (if (isAway) ", sin conexión" else "") + if (isOpen) ". Cerrar detalle" else ". Ver detalle"
            }
            .padding(5.dp),
        horizontalArrangement = Arrangement.spacedBy(7.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (corner.isStart) avatar()
        Column(
            // El lado redondeado se come lugar: ahí va más aire.
            if (corner.isStart) Modifier.padding(end = 9.dp) else Modifier.padding(start = 9.dp),
            horizontalAlignment = if (corner.isStart) Alignment.Start else Alignment.End,
        ) {
            Text(
                // Entero no entra.
                if (name == Username.DELETED) "Eliminado" else name, Modifier.widthIn(max = 84.dp),
                color = Color.White, fontWeight = FontWeight.Black, fontSize = 13.sp, lineHeight = 16.sp,
                maxLines = 1, overflow = TextOverflow.Ellipsis,
            )
            Row(horizontalArrangement = Arrangement.spacedBy(7.dp), verticalAlignment = Alignment.CenterVertically) {
                Text("$points PV", color = Ui.Accent, fontWeight = FontWeight.Black, fontSize = 13.sp, lineHeight = 17.sp, maxLines = 1)
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                    Icon(R.drawable.icono_mazo, 13.dp, Ui.Faded)
                    Text("$cards", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 13.sp, lineHeight = 17.sp, maxLines = 1)
                }
            }
        }
        if (!corner.isStart) avatar()
    }
}

/** De 0 a 1 cada vez que a este jugador le empieza el turno. Quieto está en 1. */
@Composable
private fun rememberTurnPulse(isActive: Boolean): Animatable<Float, AnimationVector1D> {
    val pulse = remember { Animatable(1f) }
    // Al abrir la partida no empieza ningún turno.
    var wasActive by remember { mutableStateOf(isActive) }
    LaunchedEffect(isActive) {
        if (isActive && !wasActive) {
            pulse.snapTo(0f)
            wasActive = true
            pulse.animateTo(1f, tween(TURN_PULSE_TIME))
        }
        wasActive = isActive
    }
    return pulse
}

/** La ficha se agranda apenas y suelta un aro dorado que se abre y se apaga. */
private fun Modifier.turnPulse(progress: () -> Float): Modifier = graphicsLayer {
    val scale = 1f + 0.07f * sin(PI * progress()).toFloat()
    scaleX = scale
    scaleY = scale
}.drawBehind {
    val p = progress()
    if (p >= 1f) return@drawBehind
    val spread = 14.dp.toPx() * p
    drawRoundRect(
        Ui.Accent,
        Offset(-spread, -spread),
        Size(size.width + 2 * spread, size.height + 2 * spread),
        CornerRadius(size.height / 2 + spread),
        Stroke(4.dp.toPx()),
        alpha = 1f - p,
    )
}

private const val TURN_PULSE_TIME = 480
private const val SHINE_TIME = 2 * TURN_PULSE_TIME

/** De 0 a 1 dos veces seguidas. Quieto está en 1. */
internal val Float.beat: Float get() = if (this >= 1f) 1f else this * 2 % 1

/** Una franja de luz dorada que cruza la ficha de punta a punta, por encima de todo. */
private fun Modifier.shine(progress: () -> Float): Modifier = drawWithContent {
    drawContent()
    val p = progress()
    if (p >= 1f) return@drawWithContent
    val band = size.height * 1.3f
    val x = -band + (size.width + band) * p
    drawRect(
        Brush.linearGradient(
            listOf(Color.Transparent, SHINE, Color.Transparent), Offset(x, 0f), Offset(x + band, size.height * 0.5f),
        ),
    )
}

private val SHINE = Color(0xD9FFF3C4)

/** Todo lo que se sabe de un jugador. */
@Composable
private fun SeatDetail(view: PlayerGameView, player: Int, onClose: () -> Unit) {
    val isMe = player == view.player
    val public = view.players[player]
    val shape = RoundedCornerShape(14.dp)
    Column(
        Modifier
            .width(264.dp)
            .background(Ui.Panel, shape)
            .border(1.dp, Color(0x4DFFFFFF), shape)
            // Tocar adentro no la cierra.
            .clickable(remember { MutableInteractionSource() }, indication = null) {}
            .padding(8.dp),
        verticalArrangement = Arrangement.spacedBy(5.dp),
    ) {
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
            PlayerBadge(player, 18.dp)
            Row(Modifier.weight(1f), Arrangement.spacedBy(6.dp), Alignment.CenterVertically) {
                Text(
                    public.id, Modifier.weight(1f, fill = false),
                    color = Color.White, fontWeight = FontWeight.Black, fontSize = 14.sp, maxLines = 1, overflow = TextOverflow.Ellipsis,
                )
                Text(if (player in LocalAway.current) "Sin conexión" else if (tableSeats?.get(player)?.isBot ?: !isMe) "Compu" else "Jugador", color = Ui.Faded, fontSize = 12.sp, maxLines = 1)
            }
            Box(
                Modifier.size(32.dp).clip(CircleShape).clickable(onClick = withClick(onClose)),
                contentAlignment = Alignment.Center,
            ) { Icon(R.drawable.icono_cerrar, 16.dp, description = "Cerrar") }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(5.dp)) {
            Stat("Puntos", "${view.visiblePoints(player)} PV", color = Ui.Accent)
            Stat("Cartas", "${public.handSize}", R.drawable.icono_mazo)
        }
        Row(horizontalArrangement = Arrangement.spacedBy(5.dp)) {
            Stat("Caballeros", "${public.playedKnights}", R.drawable.icono_escudo)
            Stat("Caminos", "${view.roads.values.count { it == player }}", R.drawable.icono_ruta)
        }
        Row(horizontalArrangement = Arrangement.spacedBy(5.dp)) {
            Stat("Desarrollo", "${public.devCardCount}", R.drawable.icono_desarrollo)
            if (view.isDuel) Stat("Fichas", "${public.tokens}", R.drawable.icono_fichas)
            // Los puntos de las cartas propias no los ve nadie más.
            val hidden = view.totalPoints - view.visiblePoints(player)
            if (isMe && hidden > 0) Stat("Ocultos", "+$hidden PV", color = Ui.Accent)
        }
        val hasRoad = view.longestRoadHolder == player
        val hasArmy = view.largestArmyHolder == player
        if (hasRoad || hasArmy) {
            Row(horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                if (hasRoad) Award("Gran Ruta +2", Ui.Green)
                if (hasArmy) Award("Gran Ejército +2", Ui.Purple)
            }
        }
    }
}

@Composable
private fun RowScope.Stat(label: String, value: String, icon: Int? = null, color: Color = Color.White) {
    Row(
        Modifier
            .weight(1f)
            .background(Ui.PanelLight, RoundedCornerShape(8.dp))
            .padding(horizontal = 7.dp, vertical = 3.dp),
        horizontalArrangement = Arrangement.spacedBy(4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (icon != null) Icon(icon, 12.dp, Ui.Faded)
        Text(
            label, Modifier.weight(1f),
            color = Ui.Faded, fontSize = 12.sp, lineHeight = 17.sp, maxLines = 1, overflow = TextOverflow.Ellipsis,
        )
        Text(value, color = color, fontWeight = FontWeight.Black, fontSize = 13.sp, lineHeight = 17.sp, maxLines = 1)
    }
}

@Composable
private fun RowScope.Award(text: String, color: Color) = Text(
    text,
    Modifier.weight(1f).background(color.copy(alpha = 0.55f), RoundedCornerShape(8.dp)).padding(horizontal = 7.dp, vertical = 3.dp),
    color = Color.White, fontWeight = FontWeight.Bold, fontSize = 12.sp, lineHeight = 17.sp, maxLines = 1,
)
