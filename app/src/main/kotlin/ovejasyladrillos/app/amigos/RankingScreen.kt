package ovejasyladrillos.app.amigos

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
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
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.launch
import ovejasyladrillos.app.FitText
import ovejasyladrillos.app.R
import ovejasyladrillos.app.partida.GameDialog
import ovejasyladrillos.app.partida.IconButton
import ovejasyladrillos.app.partida.MainButton
import ovejasyladrillos.app.partida.ScreenBar
import ovejasyladrillos.app.partida.Section
import ovejasyladrillos.app.partida.Ui
import ovejasyladrillos.app.partida.hexagons
import ovejasyladrillos.app.partida.placeColor
import ovejasyladrillos.app.partida.symmetricHorizontal
import ovejasyladrillos.app.perfil.avatarNamed
import ovejasyladrillos.app.perfil.humanAvatar
import ovejasyladrillos.core.RANKING_POINTS
import ovejasyladrillos.core.RankingEntry

/** Los puntos de la persona y sus amigos: los tres primeros en el podio y el resto en una lista. */
@Composable
internal fun RankingScreen(friends: Friends, onClose: () -> Unit) {
    val scope = rememberCoroutineScope()
    BackHandler(onBack = onClose)
    LaunchedEffect(friends) { friends.loadRanking() }
    val entries = friends.ranking?.entries
    val rest = entries.orEmpty().drop(PODIUM)
    var howOpen by remember { mutableStateOf(false) }
    Column(Modifier.fillMaxSize().background(Ui.Bar)) {
        ScreenBar("Ranking entre amigos", "Cerrar el ranking", onClose) {
            // Con la lista a la vista, la tabla no entra al lado.
            if (rest.isNotEmpty()) MainButton(HOW, { howOpen = true }, primary = false)
            IconButton(R.drawable.icono_refrescar, "Actualizar el ranking") { scope.launch { friends.loadRanking() } }
        }
        Row(
            Modifier
                .weight(1f)
                .fillMaxWidth()
                .hexagons()
                .windowInsetsPadding(WindowInsets.safeDrawing.symmetricHorizontal().only(WindowInsetsSides.Horizontal + WindowInsetsSides.Bottom))
                .padding(horizontal = 16.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Column(Modifier.weight(1.15f)) {
                FitText {
                    Section("Podio") {
                        when {
                            friends.rankingProblem != null -> Note(friends.rankingProblem!!)
                            entries == null -> Note("Buscando…")
                            entries.isEmpty() -> Note("Todavía no hay puntos. Se suman al terminar una partida online de 2, 3 o 4 personas, sin la compu.")
                            else -> Row(Modifier.fillMaxWidth(), Arrangement.spacedBy(8.dp), Alignment.Bottom) {
                                // El primero en el medio, como en el final de la partida.
                                for (entry in listOf(entries.getOrNull(1), entries[0], entries.getOrNull(2))) {
                                    if (entry != null) Step(entry, Modifier.weight(1f))
                                }
                            }
                        }
                    }
                }
            }
            Column(Modifier.weight(1f)) {
                FitText {
                    Column {
                        if (rest.isNotEmpty()) {
                            val you = rest.find { it.isYou }
                            Section(if (you == null) "Los demás" else "Los demás: vas ${you.place}.º") {
                                val byName = rest.associateBy { it.name }
                                Pages(rest.map { it.name }, PER_PAGE) { name -> Line(byName.getValue(name)) }
                            }
                        } else {
                            Section(HOW) { PointsTable() }
                        }
                    }
                }
            }
        }
    }
    if (howOpen) GameDialog(HOW, onDismiss = { howOpen = false }) {
        Column(Modifier.width(400.dp), Arrangement.spacedBy(6.dp)) { PointsTable() }
    }
}

/** Lo que suma cada puesto. */
@Composable
private fun PointsTable() {
    for ((players, points) in RANKING_POINTS) {
        Row(Modifier.fillMaxWidth()) {
            Text("De a $players", Modifier.weight(1f), color = Color.White, fontWeight = FontWeight.Bold, fontSize = 15.sp, lineHeight = 19.sp)
            Text(
                points.withIndex().joinToString("   ") { (i, it) -> "${i + 1}.º ${if (it > 0) "+" else ""}$it" },
                color = Ui.Faded, fontWeight = FontWeight.Bold, fontSize = 15.sp, lineHeight = 19.sp,
            )
        }
    }
    Text("Solo online y sin compu. Quien abandona no suma.", color = Ui.Faded, fontSize = 14.sp, lineHeight = 17.sp)
}

@Composable
private fun Note(text: String) = Text(text, color = Color.White, fontSize = 16.sp, lineHeight = 20.sp)

@Composable
private fun Step(entry: RankingEntry, modifier: Modifier) {
    val color = placeColor(entry.place)
    val isFirst = entry.place == 1
    Column(modifier, Arrangement.spacedBy(4.dp), Alignment.CenterHorizontally) {
        Image(
            painterResource((if (entry.isYou) humanAvatar else avatarNamed(entry.score.avatar)).image), null,
            Modifier.size(if (isFirst) 64.dp else 52.dp).clip(CircleShape).border(3.dp, color, CircleShape),
        )
        Text(
            entry.shownName, color = if (entry.isYou) Ui.Accent else Color.White, fontWeight = FontWeight.Black, fontSize = 15.sp, lineHeight = 18.sp,
            maxLines = 1, overflow = TextOverflow.Ellipsis,
        )
        Column(
            Modifier
                .fillMaxWidth()
                .height(if (isFirst) 116.dp else if (entry.place == 2) 96.dp else 84.dp)
                .background(color.copy(alpha = 0.2f), Ui.Shape)
                .border(2.dp, color, Ui.Shape),
            Arrangement.Center, Alignment.CenterHorizontally,
        ) {
            Text("${entry.place}.º", color = Ui.Faded, fontWeight = FontWeight.Black, fontSize = 14.sp, lineHeight = 17.sp)
            Text(entry.pointsText, color = Color.White, fontWeight = FontWeight.Black, fontSize = 19.sp, lineHeight = 23.sp)
            Text(entry.winsText, color = Ui.Faded, fontSize = 13.sp, lineHeight = 16.sp)
        }
    }
}

@Composable
private fun Line(entry: RankingEntry) = PersonRow("${entry.place}.º ${entry.shownName}", entry.winsText) {
    Text(
        entry.pointsText, Modifier.padding(vertical = 4.dp).padding(end = 7.dp),
        color = if (entry.isYou) Ui.Accent else Color.White, fontWeight = FontWeight.Black, fontSize = 15.sp,
    )
}

private val RankingEntry.shownName get() = if (isYou) "Vos" else name
private val RankingEntry.pointsText get() = if (score.points == 1) "1 punto" else "${score.points} puntos"
private val RankingEntry.winsText get() = "Ganó ${score.wins} de ${score.games}".let { if (isYou) it.replace("Ganó", "Ganaste") else it }

private const val PODIUM = 3
private const val PER_PAGE = 4
private const val HOW = "Cómo se suma"
