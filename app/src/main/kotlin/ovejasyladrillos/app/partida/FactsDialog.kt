package ovejasyladrillos.app.partida

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import ovejasyladrillos.core.GameFacts
import ovejasyladrillos.core.Leaders
import ovejasyladrillos.core.Resource
import ovejasyladrillos.core.ResourceCounts

/** Lo que pasó en la partida, contado con números. */
@Composable
internal fun FactsDialog(facts: GameFacts, names: List<String>, onRematch: (() -> Unit)?, onBack: () -> Unit) {
    BackHandler(onBack = onBack)
    GameDialog("Datos curiosos") {
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Fact("Lo que salió en los dados", Modifier.width(330.dp)) { RollChart(facts.rolls) }
            Fact("Cartas cobradas", Modifier.width(230.dp)) { ProducedChart(facts.produced) }
        }
        Row(Modifier.width(570.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Leader("Quién robó más", facts.thieves, names, "Nadie robó") { if (it == 1) "1 carta" else "$it cartas" }
            Leader("Camino más largo", facts.roads, names, "Nadie") { if (it == 1) "1 tramo" else "$it tramos" }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            MainButton("Volver al podio", onBack, primary = false)
            if (onRematch != null) MainButton("Revancha", onRematch)
        }
    }
}

@Composable
private fun Fact(title: String, modifier: Modifier, content: @Composable () -> Unit) {
    Column(
        modifier.height(172.dp).background(Ui.PanelLight, Ui.Shape).border(1.dp, Ui.Line, Ui.Shape).padding(horizontal = 10.dp, vertical = 7.dp),
        verticalArrangement = Arrangement.SpaceBetween,
    ) {
        Label(title)
        content()
    }
}

/** Una barra por número. La del que más salió va en dorado. */
@Composable
private fun RollChart(rolls: Map<Int, Int>) {
    val most = rolls.values.max()
    Row(
        Modifier.fillMaxWidth().clearAndSetSemantics {
            contentDescription = rolls.entries.joinToString { (number, times) -> "$number: $times" }
        },
        horizontalArrangement = Arrangement.spacedBy(5.dp),
        verticalAlignment = Alignment.Bottom,
    ) {
        for ((number, times) in rolls) {
            Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                Text("$times", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 12.sp, lineHeight = 15.sp)
                Box(
                    Modifier
                        .fillMaxWidth()
                        .height(2.dp + 84.dp * times.shareOf(most))
                        .background(if (times == most && most > 0) Ui.Accent else Ui.Blue, RoundedCornerShape(topStart = 4.dp, topEnd = 4.dp)),
                )
                Text("$number", color = Ui.Faded, fontWeight = FontWeight.Black, fontSize = 13.sp, lineHeight = 17.sp)
            }
        }
    }
}

/** Una barra por recurso, de lo que cobraron todos. */
@Composable
private fun ProducedChart(produced: ResourceCounts) {
    val most = Resource.entries.maxOf { produced[it] }
    Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
        for (resource in Resource.entries) {
            val count = produced[resource]
            Row(
                Modifier.semantics(mergeDescendants = true) {},
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                ResourceIcon(resource, 24.dp)
                Box(Modifier.weight(1f)) {
                    Box(
                        Modifier
                            .fillMaxWidth(count.shareOf(most).coerceAtLeast(0.02f))
                            .height(12.dp)
                            .background(if (count == most && most > 0) Ui.Accent else Ui.Blue, RoundedCornerShape(4.dp)),
                    )
                }
                Text(
                    "$count", Modifier.width(30.dp),
                    color = Color.White, fontWeight = FontWeight.Black, fontSize = 13.sp, lineHeight = 17.sp, textAlign = TextAlign.End,
                )
            }
        }
    }
}

private fun Int.shareOf(most: Int): Float = if (most == 0) 0f else toFloat() / most

/** Quién ganó en algo. Si empataron, van todos. */
@Composable
private fun RowScope.Leader(title: String, leaders: Leaders?, names: List<String>, nobody: String, amount: (Int) -> String) {
    Row(
        Modifier.weight(1f).background(Ui.PanelLight, Ui.Shape).border(1.dp, Ui.Line, Ui.Shape).padding(horizontal = 10.dp, vertical = 6.dp),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Label(title)
            Text(
                leaders?.players?.joinToString { names[it] } ?: nobody,
                color = Color.White, fontWeight = FontWeight.Black, fontSize = 14.sp, lineHeight = 18.sp,
            )
        }
        if (leaders != null) Text(amount(leaders.count), color = Ui.Accent, fontWeight = FontWeight.Black, fontSize = 14.sp)
    }
}
