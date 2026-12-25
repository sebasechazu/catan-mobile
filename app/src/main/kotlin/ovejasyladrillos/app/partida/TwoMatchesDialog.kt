package ovejasyladrillos.app.partida

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/** Al entrar con una cuenta que ya tenía una partida guardada. [onKeep] dice si se queda la que se jugaba sin cuenta. */
@Composable
internal fun TwoMatchesDialog(two: TwoMatches, onKeep: (isGuest: Boolean) -> Unit) {
    GameDialog("¿Con qué partida seguís?", onDismiss = { onKeep(two.isGuestNewer) }) {
        Body("Se guarda una sola, y la otra se borra. Si cerrás, queda la más reciente.")
        Row(Modifier.height(IntrinsicSize.Max), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Option("La que jugabas sin cuenta", two.guest, two.isGuestNewer, { onKeep(true) }, Modifier.weight(1f).fillMaxHeight())
            Option("La de tu cuenta", two.account, !two.isGuestNewer, { onKeep(false) }, Modifier.weight(1f).fillMaxHeight())
        }
    }
}

@Composable
private fun Option(title: String, match: LocalMatch, isNewer: Boolean, onKeep: () -> Unit, modifier: Modifier) {
    val points = match.view.totalPoints
    Column(
        modifier.background(Ui.PanelLight, Ui.Shape).padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(title, color = Ui.Accent, fontWeight = FontWeight.Black, fontSize = 15.sp)
        Body("Contra " + match.rivals.inWords())
        Body((if (points == 1) "Tenés 1 punto" else "Tenés $points puntos") + if (isNewer) " · la más reciente" else "", Color.White)
        MainButton("Seguir con esta", onKeep, Modifier.padding(top = 6.dp))
    }
}

internal fun List<String>.inWords(): String = if (size < 2) joinToString() else dropLast(1).joinToString() + " y " + last()
