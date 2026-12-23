package ovejasyladrillos.app.partida

import androidx.annotation.DrawableRes
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import ovejasyladrillos.app.PixelifySans
import ovejasyladrillos.app.R
import ovejasyladrillos.app.tablero.PLAYER_COLORS
import ovejasyladrillos.app.tablero.playerSymbol
import ovejasyladrillos.app.tablero.symbolColor
import ovejasyladrillos.core.DevCard
import ovejasyladrillos.core.Resource
import ovejasyladrillos.core.ResourceCounts

internal object Ui {
    val Sea = Color(0xFF1C86C9)
    val Panel = Color(0xF20E2A44)
    val PanelLight = Color(0xFF1E4468)
    val Paper = Color(0xFFFFF6E0)
    val Ink = Color(0xFF2B2B33)
    val Faded = Color(0xFFB9CCDD)
    val Accent = Color(0xFFFFC83D)
    val Shape = RoundedCornerShape(14.dp)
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

/** Lo mismo que [action], con el ruidito de los botones. */
@Composable
internal fun withClick(action: () -> Unit): () -> Unit {
    val sounds = LocalSounds.current
    return {
        sounds?.play(Sound.CLICK)
        action()
    }
}

/** Prende y apaga los sonidos. */
@Composable
internal fun SoundButton() {
    val sounds = LocalSounds.current ?: return
    Box(
        Modifier.size(48.dp).clip(Ui.Shape).background(Ui.PanelLight).clickable(onClick = sounds::toggle),
        contentAlignment = Alignment.Center,
    ) {
        Image(
            painterResource(if (sounds.isOn) R.drawable.icono_sonido else R.drawable.icono_sin_sonido),
            if (sounds.isOn) "Apagar los sonidos" else "Prender los sonidos",
            Modifier.size(26.dp),
        )
    }
}

@Composable
internal fun MainButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    primary: Boolean = true,
) {
    Button(
        withClick(onClick),
        modifier.heightIn(min = 48.dp),
        enabled = enabled,
        shape = Ui.Shape,
        colors = ButtonDefaults.buttonColors(
            containerColor = if (primary) Ui.Accent else Ui.PanelLight,
            contentColor = if (primary) Ui.Ink else Color.White,
            disabledContainerColor = Ui.PanelLight.copy(alpha = 0.5f),
            disabledContentColor = Ui.Faded.copy(alpha = 0.7f),
        ),
        contentPadding = PaddingValues(horizontal = 14.dp),
    ) {
        Text(text, fontWeight = FontWeight.Bold, fontSize = 15.sp, maxLines = 1)
    }
}

/** El símbolo de cada jugador sobre su color, para no depender solo del color. */
@Composable
internal fun PlayerBadge(player: Int, size: Dp, modifier: Modifier = Modifier) {
    val color = PLAYER_COLORS[player]
    Canvas(modifier.size(size)) {
        drawCircle(color)
        drawCircle(Color.White, style = androidx.compose.ui.graphics.drawscope.Stroke(1.5.dp.toPx()))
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

/** Una pila de cartas del mismo recurso. */
@Composable
internal fun ResourceCard(resource: Resource, count: Int) {
    Column(
        Modifier
            .alpha(if (count == 0) 0.45f else 1f)
            .background(Ui.Paper, RoundedCornerShape(8.dp))
            .padding(horizontal = 6.dp, vertical = 3.dp)
            .clearAndSetSemantics { contentDescription = "$count ${resource.label}" },
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Image(painterResource(resource.image), null, Modifier.size(32.dp))
        Text("$count", color = Ui.Ink, fontWeight = FontWeight.Black, fontSize = 17.sp)
    }
}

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

/** Elegir cuántas cartas de cada recurso, hasta [max] de cada una. */
@Composable
internal fun ResourcePicker(value: ResourceCounts, max: (Resource) -> Int, onChange: (ResourceCounts) -> Unit) {
    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        for (resource in Resource.entries) {
            val count = value[resource]
            Column(
                Modifier.background(Ui.PanelLight, RoundedCornerShape(10.dp)).padding(4.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    ResourceIcon(resource, 28.dp)
                    Text(
                        "$count",
                        Modifier.widthIn(min = 22.dp),
                        color = Color.White,
                        fontWeight = FontWeight.Black,
                        fontSize = 18.sp,
                        textAlign = TextAlign.Center,
                    )
                }
                Row {
                    StepButton("−", "Sacar ${resource.label}", count > 0) { onChange(value - ResourceCounts.of(resource)) }
                    StepButton("+", "Sumar ${resource.label}", count < max(resource)) {
                        onChange(value + ResourceCounts.of(resource))
                    }
                }
            }
        }
    }
}

@Composable
private fun StepButton(text: String, description: String, enabled: Boolean, onClick: () -> Unit) {
    Box(
        Modifier
            .size(40.dp)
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
internal fun Choice(text: String, selected: Boolean, onClick: () -> Unit, modifier: Modifier = Modifier) {
    Button(
        withClick(onClick),
        modifier.heightIn(min = 48.dp),
        shape = Ui.Shape,
        colors = ButtonDefaults.buttonColors(
            containerColor = if (selected) Ui.Paper else Ui.PanelLight,
            contentColor = if (selected) Ui.Ink else Color.White,
        ),
        border = if (selected) BorderStroke(3.dp, Ui.Accent) else null,
        contentPadding = PaddingValues(horizontal = 14.dp),
    ) { Text(text, fontWeight = FontWeight.Bold, fontSize = 15.sp) }
}

/** Ventana sobre el tablero. Sin [onDismiss] hay que contestarla para seguir. */
@Composable
internal fun GameDialog(title: String, onDismiss: (() -> Unit)? = null, content: @Composable ColumnScope.() -> Unit) {
    Box(
        Modifier
            .fillMaxSize()
            .background(Color(0x99001020))
            .clickable(remember { MutableInteractionSource() }, indication = null) { onDismiss?.invoke() }
            .safeDrawingPadding()
            .padding(8.dp),
        contentAlignment = Alignment.Center,
    ) {
        Column(
            Modifier
                .border(2.dp, Ui.Accent, Ui.Shape)
                .background(Ui.Panel, Ui.Shape)
                // Tocar adentro no la cierra.
                .clickable(remember { MutableInteractionSource() }, indication = null) {}
                .verticalScroll(rememberScrollState())
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text(title, color = Color.White, fontFamily = PixelifySans, fontWeight = FontWeight.Bold, fontSize = 24.sp)
            content()
        }
    }
}

@Composable
internal fun Body(text: String, color: Color = Color.White) = Text(text, color = color, fontSize = 15.sp)
