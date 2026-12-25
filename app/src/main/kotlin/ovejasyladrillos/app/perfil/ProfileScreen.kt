package ovejasyladrillos.app.perfil

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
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
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import ovejasyladrillos.app.FitText
import ovejasyladrillos.app.R
import ovejasyladrillos.app.partida.Choice
import ovejasyladrillos.app.partida.Icon
import ovejasyladrillos.app.cuenta.Session
import ovejasyladrillos.app.cuenta.UsernameDialog
import ovejasyladrillos.app.partida.MainButton
import ovejasyladrillos.app.partida.Match
import ovejasyladrillos.app.partida.ScreenBar
import ovejasyladrillos.app.partida.Section
import ovejasyladrillos.app.partida.Ui
import ovejasyladrillos.app.partida.symmetricHorizontal
import ovejasyladrillos.app.partida.hexagons
import ovejasyladrillos.app.partida.withClick
import ovejasyladrillos.app.tablero.PieceDesign
import ovejasyladrillos.app.tablero.playerPalette
import ovejasyladrillos.app.tablero.preferredColor
import ovejasyladrillos.core.AccountProgress
import ovejasyladrillos.core.Achievement
import ovejasyladrillos.core.Level
import ovejasyladrillos.core.PlayerHistory
import ovejasyladrillos.core.PlayerProgress
import ovejasyladrillos.core.achievements

private enum class Tab(val label: String) { LOOK("Aspecto"), ACHIEVEMENTS("Logros"), STATS("Estadísticas") }

/** Cómo te ven en la partida y cómo te fue. Cada cambio queda guardado enseguida. */
@Composable
internal fun ProfileScreen(profile: Profile, session: Session, progress: PlayerProgress, onClose: () -> Unit) {
    val history = progress.history
    var tab by rememberSaveable { mutableStateOf(Tab.LOOK) }
    var renaming by rememberSaveable { mutableStateOf(false) }
    val username = (session.status as? Session.Status.Player)?.username
    val won = remember(history) { history.achievements }
    BackHandler(onBack = onClose)
    Column(Modifier.fillMaxSize().background(Ui.Bar)) {
        ScreenBar("Perfil", "Cerrar el perfil", onClose) {
            for (it in Tab.entries) Choice(it.label, tab == it, { tab = it })
        }
        Row(
            Modifier
                .weight(1f)
                .fillMaxWidth()
                .hexagons()
                .windowInsetsPadding(WindowInsets.safeDrawing.symmetricHorizontal().only(WindowInsetsSides.Horizontal + WindowInsetsSides.Bottom))
                .padding(horizontal = 16.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Column(
                Modifier.weight(1f).background(Ui.Panel, Ui.Shape).border(1.dp, Ui.Line, Ui.Shape).padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                ProfileFace(96.dp)
                Text(username ?: Match.HUMAN, color = Color.White, fontWeight = FontWeight.Black, fontSize = 20.sp)
                LevelBar(progress.level)
                Text(
                    when {
                        username != null && progress.pendingXp > 0 -> "Te faltan acreditar ${progress.pendingXp} XP. Contra la compu entran hasta ${AccountProgress.DAILY_XP} por día."
                        tab != Tab.LOOK && username != null -> "Cuentan todas las partidas de tu cuenta."
                        tab != Tab.LOOK -> "Cuentan las partidas que terminás en este celular."
                        username != null -> "Tu avatar, tu color y tus piezas quedan en este celular."
                        else -> "Jugás como invitado. Tu perfil queda en este celular."
                    },
                    color = Ui.Faded, fontSize = 14.sp, lineHeight = 18.sp, textAlign = TextAlign.Center,
                )
                if (username != null && tab == Tab.LOOK) MainButton("Cambiar nombre", { renaming = true }, primary = false)
            }
            Column(Modifier.weight(2.4f), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                when (tab) {
                    Tab.LOOK -> Look(profile, won, onLocked = { tab = Tab.ACHIEVEMENTS })
                    Tab.ACHIEVEMENTS -> Achievements(history, won)
                    Tab.STATS -> Stats(history)
                }
            }
        }
    }
    if (renaming) UsernameDialog(session, username, onClose = { renaming = false }, onDone = { renaming = false })
}

/** El nivel y cuánto falta para el próximo. */
@Composable
private fun LevelBar(level: Level) {
    Column(
        Modifier.fillMaxWidth().semantics(mergeDescendants = true) {},
        verticalArrangement = Arrangement.spacedBy(5.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("Nivel ${level.number}", Modifier.weight(1f), color = Ui.Accent, fontWeight = FontWeight.Black, fontSize = 16.sp)
            Text("${level.xp} / ${level.needed} XP", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 13.sp)
        }
        ProgressBar(level.xp.toFloat() / level.needed, 9.dp)
    }
}

@Composable
private fun ProgressBar(done: Float, height: Dp) {
    Box(Modifier.fillMaxWidth().height(height).clip(CircleShape).background(Ui.Bar)) {
        Box(Modifier.fillMaxWidth(done).fillMaxHeight().background(Ui.Green, CircleShape))
    }
}

/** Con qué cara, qué color y qué piezas jugás. Tocar algo que falta ganar lleva a los logros. */
@Composable
private fun Look(profile: Profile, won: Set<Achievement>, onLocked: () -> Unit) {
    Section("Avatar: ${profile.avatar.label}") {
        for (row in Avatar.entries.chunked(7)) {
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                for (avatar in row) {
                    val isLocked = avatar.achievement != null && avatar.achievement !in won
                    Option(avatar.label, profile.avatar == avatar, isLocked, { if (isLocked) onLocked() else profile.avatar = avatar }) {
                        Image(painterResource(avatar.image), null, Modifier.size(42.dp).clip(CircleShape).alpha(if (isLocked) 0.3f else 1f))
                        if (isLocked) Icon(R.drawable.icono_candado, 20.dp)
                    }
                }
                // Que los de la segunda fila midan lo mismo.
                if (row.size < 7) Spacer(Modifier.weight((7 - row.size).toFloat()))
            }
        }
    }
    Section("Color preferido: ${playerPalette.choices[profile.color].label}") {
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            playerPalette.choices.forEachIndexed { i, choice ->
                Option(choice.label, profile.color == i, isLocked = false, { profile.color = i }) {
                    Box(Modifier.size(30.dp).background(choice.color, CircleShape).border(2.dp, Color.White, CircleShape))
                }
            }
        }
    }
    Section("Piezas") {
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            for (design in PieceDesign.entries) {
                val isLocked = design.achievement !in won
                Choice(
                    design.label, design in profile.designs, { if (isLocked) onLocked() else profile.toggle(design) },
                    Modifier.weight(1f).alpha(if (isLocked) 0.6f else 1f).semantics { if (isLocked) stateDescription = LOCKED },
                    if (isLocked) R.drawable.icono_candado else design.icon,
                )
            }
        }
    }
}

private const val LOCKED = "Falta ganarlo con un logro"

@Composable
private fun Achievements(history: PlayerHistory, won: Set<Achievement>) {
    Section("Logros: ${won.size} de ${Achievement.entries.size}") {
        FitText {
            Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
                for (pair in Achievement.entries.chunked(2)) {
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        for (achievement in pair) AchievementCard(achievement, achievement.progress(history), achievement in won, Modifier.weight(1f))
                    }
                }
            }
        }
    }
}

@Composable
private fun AchievementCard(achievement: Achievement, progress: Int, isWon: Boolean, modifier: Modifier) {
    Row(
        modifier
            .background(if (isWon) Ui.Green.copy(alpha = 0.3f) else Ui.PanelLight, Ui.Shape)
            .border(1.dp, if (isWon) Ui.Green else Ui.Line, Ui.Shape)
            .padding(horizontal = 7.dp, vertical = 5.dp)
            .clearAndSetSemantics {
                val state = if (isWon) "Conseguido" else "Vas $progress de ${achievement.goal}"
                contentDescription = "${achievement.label}: ${achievement.about}. Premio: ${achievement.prize}. $state"
            },
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        PrizePicture(achievement, 38.dp, Modifier.alpha(if (isWon) 1f else 0.45f))
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                Text(
                    achievement.label, Modifier.weight(1f),
                    color = Color.White, fontWeight = FontWeight.Black, fontSize = 13.sp, lineHeight = 16.sp, maxLines = 1,
                )
                if (isWon) Icon(R.drawable.icono_listo, 15.dp)
                else Text("$progress/${achievement.goal}", color = Ui.Accent, fontWeight = FontWeight.Black, fontSize = 12.sp, lineHeight = 16.sp)
            }
            Text(achievement.about, color = Color.White, fontSize = 11.sp, lineHeight = 13.sp)
        }
    }
}

/** El premio: la cara, o el dibujo del diseño de piezas. */
@Composable
internal fun PrizePicture(achievement: Achievement, size: Dp, modifier: Modifier = Modifier) {
    val avatar = achievement.avatar
    if (avatar != null) {
        Image(painterResource(avatar.image), null, modifier.size(size).clip(CircleShape))
    } else {
        Box(modifier.size(size).background(Ui.Bar, CircleShape), contentAlignment = Alignment.Center) {
            Icon(checkNotNull(achievement.design).icon, size * 0.6f, Ui.Accent)
        }
    }
}

@Composable
private fun Stats(history: PlayerHistory) {
    val totals = history.totals
    Section("Partidas") {
        Tiles(
            "Terminadas" to history.games.size,
            "Online" to history.games.count { it.online },
            "Ganadas" to history.wins,
            "Ganadas en duelo" to history.games.count { it.won && it.playerCount == 2 },
            "Mejor puntaje" to history.bestPoints,
        )
    }
    Section("En total") {
        Tiles(
            "Cartas robadas" to totals.stolen,
            "Cambios con jugadores" to totals.trades,
            "Cambios con la banca" to totals.bankTrades,
        )
        Tiles(
            "Gran Ruta" to totals.longestRoads,
            "Gran Ejército" to totals.largestArmies,
            "Ciudades" to totals.cities,
        )
    }
}

@Composable
private fun Tiles(vararg tiles: Pair<String, Int>) {
    Row(Modifier.height(IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        for ((name, value) in tiles) {
            Column(
                Modifier
                    .weight(1f)
                    .fillMaxHeight()
                    .background(Ui.PanelLight, Ui.Shape)
                    .padding(horizontal = 6.dp, vertical = 5.dp)
                    .semantics(mergeDescendants = true) {},
                verticalArrangement = Arrangement.Center,
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Text("$value", color = Ui.Accent, fontWeight = FontWeight.Black, fontSize = 20.sp, lineHeight = 24.sp)
                Text(name, color = Color.White, fontSize = 13.sp, lineHeight = 16.sp, textAlign = TextAlign.Center)
            }
        }
    }
}

/** La cara de la persona, con el borde de su color. */
@Composable
internal fun ProfileFace(size: Dp, modifier: Modifier = Modifier) = Image(
    painterResource(humanAvatar.image), null,
    modifier.size(size).clip(CircleShape).border(size / 24 + 1.dp, playerPalette.choices[preferredColor].color, CircleShape),
)

/** Algo para elegir, solo con su dibujo. El nombre del elegido va en el título. */
@Composable
private fun RowScope.Option(name: String, selected: Boolean, isLocked: Boolean, onClick: () -> Unit, picture: @Composable () -> Unit) {
    Box(
        Modifier
            .weight(1f)
            .clip(Ui.Shape)
            .background(if (selected) Ui.Green else Ui.PanelLight)
            .border(1.5.dp, if (selected) Color.White else Ui.Line, Ui.Shape)
            .selectable(selected, onClick = withClick(onClick))
            .semantics {
                contentDescription = name
                if (isLocked) stateDescription = LOCKED
            }
            .padding(vertical = 5.dp),
        contentAlignment = Alignment.Center,
    ) { picture() }
}
