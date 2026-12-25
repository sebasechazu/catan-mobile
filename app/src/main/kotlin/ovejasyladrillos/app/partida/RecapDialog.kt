package ovejasyladrillos.app.partida

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import ovejasyladrillos.app.amigos.Pages

private const val PER_PAGE = 3

/** Lo que pasó mientras la persona no estaba. [action] dice qué sigue al cerrarlo. */
@Composable
internal fun RecapDialog(rows: List<RecapRow>, names: List<String>, action: String, onClose: () -> Unit) {
    GameDialog("Desde tu último turno", onDismiss = onClose) {
        if (rows.isEmpty()) Body("Todavía no pasó nada.")
        else Pages(rows.indices.map(Int::toString), PER_PAGE) { i ->
            val row = rows[i.toInt()]
            Row(
                Modifier
                    .width(560.dp)
                    .background(Ui.PanelLight, Ui.Shape)
                    .border(1.dp, Ui.Line, Ui.Shape)
                    .padding(horizontal = 12.dp, vertical = 7.dp)
                    .semantics(mergeDescendants = true) {},
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                PlayerBadge(row.player, 24.dp)
                Column(Modifier.weight(1f)) {
                    Text(names[row.player], color = Color.White, fontWeight = FontWeight.Black, fontSize = 15.sp, lineHeight = 19.sp)
                    Text(row.text, color = Color.White, fontSize = 14.sp, lineHeight = 18.sp)
                }
            }
        }
        MainButton(action, onClose)
    }
}
