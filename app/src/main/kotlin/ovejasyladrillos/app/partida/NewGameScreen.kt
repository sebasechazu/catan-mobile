package ovejasyladrillos.app.partida

import androidx.annotation.DrawableRes
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import ovejasyladrillos.app.PixelifySans
import ovejasyladrillos.app.R
import ovejasyladrillos.app.reglamento.RulesButton
import ovejasyladrillos.app.perfil.ProfileFace
import ovejasyladrillos.app.version.Update
import ovejasyladrillos.app.version.UpdateDialog
import ovejasyladrillos.core.BoardType
import ovejasyladrillos.core.Bot
import ovejasyladrillos.core.DiceMode
import ovejasyladrillos.core.GameConfig
import ovejasyladrillos.core.LobbyView

/** Armar una partida: contra la compu, eligiendo quién ocupa cada lugar, o con amigos, que pasa a la sala. */
@Composable
fun NewGameScreen(
    hasSaved: Boolean,
    onContinue: () -> Unit,
    onTutorial: () -> Unit,
    onSettings: () -> Unit,
    onProfile: () -> Unit,
    onFriends: () -> Unit,
    requests: Int,
    /** Falta si todavía no entró con su cuenta. */
    onInvite: ((players: Int, GameConfig, isByTurns: Boolean) -> Unit)?,
    /** Vuelve a la partida online, si hay una. */
    onOnline: (() -> Unit)?,
    /** Las partidas online en pausa. */
    paused: List<LobbyView>,
    time: () -> Long,
    onResume: (LobbyView) -> Unit,
    inviteProblem: String?,
    isInviting: Boolean,
    update: Update?,
    onCloseUpdate: () -> Unit,
    onStart: (GameConfig, List<String>) -> Unit,
) {
    var players by remember { mutableIntStateOf(4) }
    // Un lugar por rival. Al bajar la cantidad se recuerdan los que sobran, por si vuelven.
    var seats by remember { mutableStateOf(List<String?>(3) { null }) }
    var config by remember { mutableStateOf(GameConfig()) }
    var choosing by remember { mutableStateOf<Int?>(null) }
    var confirming by remember { mutableStateOf(false) }
    var showsPaused by remember { mutableStateOf(false) }
    var updating by remember { mutableStateOf(false) }
    var choosingPace by remember { mutableStateOf(false) }
    val rivals = seats.take(players - 1)
    val start = { onStart(config, rivals.filterNotNull()) }

    Column(Modifier.fillMaxSize().background(Ui.Bar)) {
        Row(
            Modifier
                .fillMaxWidth()
                .windowInsetsPadding(WindowInsets.safeDrawing.symmetricHorizontal().only(WindowInsetsSides.Horizontal + WindowInsetsSides.Top))
                .padding(horizontal = 16.dp)
                .height(58.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Image(painterResource(R.drawable.icono_app), null, Modifier.size(52.dp).scale(1.35f))
            Text(
                "Ovejas y Ladrillos",
                Modifier.weight(1f),
                color = Ui.Accent,
                fontFamily = PixelifySans,
                fontWeight = FontWeight.Bold,
                fontSize = 26.sp,
                maxLines = 1,
            )
            if (hasSaved) MainButton("Seguir la partida", onContinue, color = Ui.Blue)
            MainButton("Tutorial", onTutorial, primary = false, icon = R.drawable.icono_tutorial)
            if (paused.isNotEmpty()) Box {
                IconButton(R.drawable.icono_pausa, "Partidas en pausa: ${paused.size}", withClick { showsPaused = true })
                CountBadge(paused.size, Modifier.align(Alignment.TopEnd).clearAndSetSemantics {})
            }
            Box {
                IconButton(
                    R.drawable.icono_jugadores_2,
                    if (requests == 0) "Abrir tus amigos" else "Abrir tus amigos: $requests para contestar", withClick(onFriends),
                )
                if (requests > 0) CountBadge(requests, Modifier.align(Alignment.TopEnd).clearAndSetSemantics {})
            }
            RulesButton()
            IconButton(R.drawable.icono_ajustes, "Abrir la configuración", withClick(onSettings))
            ProfileFace(
                ICON_BUTTON,
                Modifier.clip(CircleShape).clickable(onClick = withClick(onProfile)).semantics { contentDescription = "Abrir tu perfil" },
            )
        }
        Row(
            Modifier
                .weight(1f)
                .fillMaxWidth()
                .hexagons()
                .windowInsetsPadding(WindowInsets.safeDrawing.symmetricHorizontal().only(WindowInsetsSides.Horizontal + WindowInsetsSides.Bottom))
                .padding(horizontal = 16.dp, vertical = 9.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Section("Cantidad de jugadores") {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        for ((count, icon) in PLAYER_ICONS) {
                            PlayerCountChoice(count, icon, players == count, { players = count }, Modifier.weight(1f))
                        }
                    }
                }
                Section("Lugares") {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Seat(Match.HUMAN, avatarOf(Match.HUMAN), onProfile, Modifier.weight(1f))
                        rivals.forEachIndexed { i, name ->
                            Seat(name, avatarOf(name), { choosing = i }, Modifier.weight(1f))
                        }
                        if (players == 2) DuelHint(Modifier.weight(2f))
                    }
                }
                Row(
                    Modifier.fillMaxWidth().padding(top = 8.dp),
                    Arrangement.spacedBy(8.dp),
                    Alignment.CenterVertically,
                ) {
                    val missing = when (val count = rivals.count { it == null }) {
                        0 -> null
                        1 -> "Falta elegir un rival"
                        else -> "Falta elegir $count rivales"
                    }
                    if (update != null) {
                        MainButton("Actualizar", { updating = true }, Modifier.weight(1f), color = Ui.Purple, icon = R.drawable.icono_actualizar)
                    }
                    // Con amigos los lugares se ocupan en la sala.
                    MainButton(
                        if (onOnline != null) "Partida online" else if (isInviting) "Creando…" else "Con amigos", onOnline ?: { if (onInvite == null) onFriends() else choosingPace = true },
                        Modifier.weight(1f), enabled = !isInviting, color = Ui.Blue, icon = R.drawable.icono_jugadores_2,
                    )
                    MainButton(
                        missing ?: "Contra la compu",
                        { if (hasSaved) confirming = true else start() },
                        Modifier.weight(1.2f),
                        enabled = missing == null,
                    )
                }
                if (inviteProblem != null) Text(inviteProblem, color = Ui.Accent, fontWeight = FontWeight.Bold, fontSize = 14.sp)
            }
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Section("Tablero") {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Choice("Principiantes", config.boardType == BoardType.BEGINNER, {
                            config = config.copy(boardType = BoardType.BEGINNER)
                        }, Modifier.weight(1f), R.drawable.icono_principiantes)
                        Choice("Al azar", config.boardType == BoardType.RANDOM, {
                            config = config.copy(boardType = BoardType.RANDOM)
                        }, Modifier.weight(1f), R.drawable.icono_azar)
                    }
                }
                Section("Números") {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Choice("Dados al azar", config.diceMode == DiceMode.RANDOM, {
                            config = config.copy(diceMode = DiceMode.RANDOM)
                        }, Modifier.weight(1f), R.drawable.icono_dados)
                        Choice("Mazo de 36", config.diceMode == DiceMode.DECK, {
                            config = config.copy(diceMode = DiceMode.DECK)
                        }, Modifier.weight(1f), R.drawable.icono_mazo)
                    }
                }
                Section("Reglas caseras") {
                    Row(Modifier.height(IntrinsicSize.Max), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        HouseRule(
                            "Ladrón amigable", "No molesta a quien tiene 2 puntos o menos",
                            config.friendlyRobber, { config = config.copy(friendlyRobber = it) }, Modifier.weight(1f).fillMaxHeight(),
                        )
                        HouseRule(
                            "Sin ladrón al principio", "Actúa cuando todos tienen 3 puntos",
                            config.delayedRobber, { config = config.copy(delayedRobber = it) }, Modifier.weight(1f).fillMaxHeight(),
                        )
                    }
                }
            }
        }
    }

    choosing?.let { seat ->
        fun choose(name: String?) {
            seats = seats.mapIndexed { i, current ->
                // Uno guardado en el lugar que no se usa se puede volver a elegir.
                if (i == seat) name else current.takeIf { it != name }
            }
            choosing = null
        }
        GameDialog("¿Quién se sienta acá?", onDismiss = { choosing = null }) {
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                for (name in Bot.NAMES.filter { it == seats[seat] || it !in rivals }) {
                    Seat(name, avatarOf(name), { choose(name) }, Modifier.width(96.dp))
                }
            }
            if (seats[seat] != null) MainButton("Dejar libre", { choose(null) }, primary = false)
        }
    }
    if (showsPaused && paused.isNotEmpty()) PausedDialog(paused, isPlaying = onOnline != null, time(), onResume) { showsPaused = false }
    if (choosingPace && onInvite != null) {
        fun invite(isByTurns: Boolean) {
            choosingPace = false
            onInvite(players, config, isByTurns)
        }
        GameDialog("¿Cómo la juegan?", onDismiss = { choosingPace = false }) {
            Row(Modifier.height(IntrinsicSize.Max), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Pace("En vivo", "5 minutos por turno, con todos conectados.", R.drawable.icono_en_vivo, { invite(false) })
                Pace("Por turnos", "24 horas por turno. Cada uno juega cuando puede, y puede durar semanas.", R.drawable.icono_por_turnos, { invite(true) })
            }
        }
    }
    if (updating && update != null) {
        UpdateDialog(
            update,
            onLater = {
                updating = false
                onCloseUpdate()
            },
            onClose = { updating = false },
        )
    }
    if (confirming) {
        GameDialog("¿Empezar otra partida?", onDismiss = { confirming = false }) {
            Body("La que tenés guardada se pierde.")
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                MainButton("Volver", { confirming = false }, primary = false)
                MainButton("Empezar otra", start)
            }
        }
    }
}

@Composable
internal fun Section(title: String, content: @Composable () -> Unit) {
    Column(
        Modifier.fillMaxWidth().background(Ui.Panel, Ui.Shape).border(1.dp, Ui.Line, Ui.Shape).padding(horizontal = 10.dp, vertical = 7.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Label(title)
        content()
    }
}

private val PLAYER_ICONS =
    mapOf(2 to R.drawable.icono_jugadores_2, 3 to R.drawable.icono_jugadores_3, 4 to R.drawable.icono_jugadores_4)

/** Qué cambia al jugar de a dos. */
@Composable
private fun DuelHint(modifier: Modifier) {
    Column(modifier.padding(horizontal = 8.dp, vertical = 6.dp), verticalArrangement = Arrangement.spacedBy(3.dp)) {
        Text("Duelo en la isla", color = Ui.Accent, fontWeight = FontWeight.Black, fontSize = 15.sp, lineHeight = 18.sp)
        Text(
            "Dos neutrales en el tablero, dos tiradas por turno y fichas de comercio.",
            color = Color.White, fontSize = 13.sp, lineHeight = 17.sp,
        )
    }
}

/** Botón con solo el ícono de la cantidad de jugadores, grande y sin distorsión. */
@Composable
private fun PlayerCountChoice(
    count: Int,
    @DrawableRes icon: Int,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier,
) {
    Box(
        modifier
            .height(46.dp)
            .clip(Ui.Shape)
            .background(if (selected) Ui.Green else Ui.PanelLight)
            .border(1.5.dp, if (selected) Color(0x40000000) else Ui.Line, Ui.Shape)
            .selectable(selected, role = Role.RadioButton, onClick = withClick(onClick))
            .semantics { contentDescription = "$count jugadores" },
        contentAlignment = Alignment.Center,
    ) {
        Image(painterResource(icon), null, Modifier.height(28.dp), colorFilter = ColorFilter.tint(Color.White))
    }
}

/** Una forma de jugar con amigos. */
@Composable
private fun Pace(name: String, about: String, @DrawableRes icon: Int, onClick: () -> Unit) {
    Column(
        Modifier.width(210.dp).fillMaxHeight().clip(Ui.Shape).background(Ui.PanelLight).border(1.5.dp, Ui.Line, Ui.Shape)
            .clickable(role = Role.Button, onClick = withClick(onClick)).padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(5.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Image(painterResource(icon), null, Modifier.size(30.dp), colorFilter = ColorFilter.tint(Ui.Accent))
        Text(name, color = Color.White, fontWeight = FontWeight.Black, fontSize = 17.sp)
        Text(about, color = Color.White, fontSize = 14.sp, lineHeight = 18.sp, textAlign = TextAlign.Center)
    }
}

/** Una regla que se prende o se apaga. Se pueden combinar. */
@Composable
private fun HouseRule(name: String, about: String, isOn: Boolean, onChange: (Boolean) -> Unit, modifier: Modifier) {
    val click = withClick { onChange(!isOn) }
    val density = LocalDensity.current
    var shrink by remember(name, density) { mutableFloatStateOf(1f) }
    Column(
        modifier
            .clip(Ui.Shape)
            .background(if (isOn) Ui.Green else Ui.PanelLight)
            .border(1.5.dp, if (isOn) Color(0x40000000) else Ui.Line, Ui.Shape)
            .toggleable(value = isOn, role = Role.Switch) { click() }
            .padding(horizontal = 10.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        Text(
            name,
            color = Color.White,
            fontWeight = FontWeight.Black,
            fontSize = 15.sp * shrink,
            lineHeight = 18.sp,
            maxLines = 1,
            softWrap = false,
            onTextLayout = { if (it.didOverflowWidth && shrink > 0.75f) shrink -= 0.05f },
        )
        Text(about, color = Color.White.copy(alpha = 0.9f), fontSize = 12.sp, lineHeight = 15.sp)
    }
}

/** El fondo azul con hexágonos apenas marcados. */
internal fun Modifier.hexagons() = drawWithCache {
    val radius = 34.dp.toPx()
    val halfWidth = radius * 0.866f
    val path = Path()
    var row = 0
    while (row * radius * 1.5f < size.height + radius) {
        var x = if (row % 2 == 0) 0f else halfWidth
        val y = row * radius * 1.5f
        while (x < size.width + halfWidth) {
            path.moveTo(x, y - radius)
            path.lineTo(x + halfWidth, y - radius / 2)
            path.lineTo(x + halfWidth, y + radius / 2)
            path.lineTo(x, y + radius)
            path.lineTo(x - halfWidth, y + radius / 2)
            path.lineTo(x - halfWidth, y - radius / 2)
            path.close()
            x += halfWidth * 2
        }
        row++
    }
    val background = Brush.linearGradient(listOf(Color(0xFF1E293B), Color(0xFF0C4A6E), Color(0xFF0F172A)))
    onDrawBehind {
        drawRect(background)
        clipRect { drawPath(path, Color(0x12FFFFFF), style = Stroke(1.5.dp.toPx())) }
    }
}

@Composable
private fun Seat(name: String?, avatar: Int, onClick: () -> Unit, modifier: Modifier) {
    Column(
        modifier
            .clip(Ui.Shape)
            .background(Ui.PanelLight)
            .clickable(onClick = withClick(onClick))
            .padding(vertical = 6.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Image(painterResource(avatar), null, Modifier.size(52.dp).clip(CircleShape).alpha(if (name == null) 0.35f else 1f))
        Text(
            name ?: "Elegir",
            color = if (name == null) Ui.Accent else Color.White,
            fontWeight = FontWeight.Bold,
            fontSize = 14.sp,
            lineHeight = 18.sp,
        )
    }
}
