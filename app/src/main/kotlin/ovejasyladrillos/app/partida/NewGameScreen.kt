package ovejasyladrillos.app.partida

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import ovejasyladrillos.app.PixelifySans
import ovejasyladrillos.app.R
import ovejasyladrillos.core.BoardType
import ovejasyladrillos.core.Bot
import ovejasyladrillos.core.DiceMode
import ovejasyladrillos.core.GameConfig

/** Armar una partida contra la compu, eligiendo quién ocupa cada lugar. */
@Composable
fun NewGameScreen(hasSaved: Boolean, onContinue: () -> Unit, onStart: (GameConfig, List<String>) -> Unit) {
    var players by remember { mutableIntStateOf(4) }
    // Un lugar por rival. Al pasar de 4 a 3 se recuerda el tercero, por si vuelve.
    var seats by remember { mutableStateOf(List<String?>(3) { null }) }
    var config by remember { mutableStateOf(GameConfig()) }
    var choosing by remember { mutableStateOf<Int?>(null) }
    var confirming by remember { mutableStateOf(false) }
    val rivals = seats.take(players - 1)
    val start = { onStart(config, rivals.filterNotNull()) }

    Column(
        Modifier
            .fillMaxSize()
            .background(Ui.Sea)
            .safeDrawingPadding()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 24.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Image(painterResource(R.drawable.recurso_lana), null, Modifier.size(44.dp))
            Image(painterResource(R.drawable.recurso_arcilla), null, Modifier.size(40.dp))
            Text(
                "Ovejas y Ladrillos",
                Modifier.padding(start = 10.dp).weight(1f),
                color = Color.White,
                fontFamily = PixelifySans,
                fontWeight = FontWeight.Bold,
                fontSize = 32.sp,
            )
            SoundButton()
            if (hasSaved) MainButton("Seguir la partida", onContinue, Modifier.padding(start = 8.dp))
        }
        Row(
            Modifier.fillMaxWidth().background(Ui.Panel, Ui.Shape).padding(16.dp),
            horizontalArrangement = Arrangement.spacedBy(24.dp),
        ) {
            Column(Modifier.weight(1.2f), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Label("Jugadores")
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Choice("3 jugadores", players == 3, { players = 3 })
                    Choice("4 jugadores", players == 4, { players = 4 })
                }
                Label("Lugares")
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Seat(Match.HUMAN, R.drawable.avatar_oveja, onClick = null)
                    rivals.forEachIndexed { i, name -> Seat(name, R.drawable.avatar_compu) { choosing = i } }
                }
            }
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Label("Tablero")
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Choice("Al azar", config.boardType == BoardType.RANDOM, { config = config.copy(boardType = BoardType.RANDOM) })
                    Choice("Principiantes", config.boardType == BoardType.BEGINNER, {
                        config = config.copy(boardType = BoardType.BEGINNER)
                    })
                }
                Label("Números")
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Choice("Dados al azar", config.diceMode == DiceMode.RANDOM, { config = config.copy(diceMode = DiceMode.RANDOM) })
                    Choice("Mazo de 36", config.diceMode == DiceMode.DECK, { config = config.copy(diceMode = DiceMode.DECK) })
                }
            }
        }
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            val missing = rivals.count { it == null }
            Text(
                when (missing) {
                    0 -> ""
                    1 -> "Falta elegir un rival"
                    else -> "Faltan elegir $missing rivales"
                },
                Modifier.weight(1f),
                color = Color.White,
                fontSize = 16.sp,
            )
            MainButton("Empezar", { if (hasSaved) confirming = true else start() }, Modifier.width(160.dp), enabled = missing == 0)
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
                    Seat(name, R.drawable.avatar_compu) { choose(name) }
                }
            }
            if (seats[seat] != null) MainButton("Dejar libre", { choose(null) }, primary = false)
        }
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
private fun Label(text: String) = Text(text, color = Ui.Faded, fontWeight = FontWeight.Bold, fontSize = 14.sp)

@Composable
private fun Seat(name: String?, avatar: Int, onClick: (() -> Unit)?) {
    Column(
        Modifier
            .width(88.dp)
            .clip(Ui.Shape)
            .background(Ui.PanelLight)
            .clickable(enabled = onClick != null, onClick = withClick { onClick?.invoke() })
            .padding(8.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Image(painterResource(avatar), null, Modifier.size(52.dp).clip(CircleShape).alpha(if (name == null) 0.35f else 1f))
        Text(
            name ?: "Elegir",
            color = if (name == null) Ui.Accent else Color.White,
            fontWeight = FontWeight.Bold,
            fontSize = 15.sp,
        )
    }
}
