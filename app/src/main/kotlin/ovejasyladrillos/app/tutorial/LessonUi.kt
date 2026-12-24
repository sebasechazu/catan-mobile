package ovejasyladrillos.app.tutorial

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.key
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import ovejasyladrillos.app.FitText
import ovejasyladrillos.app.partida.Body
import ovejasyladrillos.app.partida.GameDialog
import ovejasyladrillos.app.partida.MainButton
import ovejasyladrillos.app.partida.Ui
import ovejasyladrillos.app.reglamento.LocalOpenRules

/** Lo que explica [step]. Va en la esquina libre, al lado del tablero. */
@Composable
internal fun LessonPanel(lesson: Lesson, step: LessonStep, modifier: Modifier) {
    // Arriba queda la ficha del rival de ese lado; abajo, la flecha que señala “Terminar”.
    val bottom = if ((step as? LessonStep.Do)?.button == LessonButton.END) 62.dp else 8.dp
    Box(modifier.padding(start = 8.dp, top = 62.dp, end = 8.dp, bottom = bottom)) {
        key(step) {
            FitText {
                Column(
                    Modifier
                        .width(212.dp)
                        .background(Ui.Panel, Ui.Shape)
                        .border(1.5.dp, Ui.Accent, Ui.Shape)
                        .padding(10.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Text(
                        "Paso ${lesson.steps.indexOf(step) + 1} de ${lesson.steps.size}",
                        color = Ui.Faded, fontWeight = FontWeight.Bold, fontSize = 12.sp, lineHeight = 14.sp,
                    )
                    Column(Modifier.semantics(mergeDescendants = true) { liveRegion = LiveRegionMode.Polite }, Arrangement.spacedBy(4.dp)) {
                        Text(step.title, color = Ui.Accent, fontWeight = FontWeight.Black, fontSize = 16.sp, lineHeight = 19.sp)
                        Text(step.text, color = Color.White, fontSize = 14.sp, lineHeight = 18.sp)
                    }
                    // Con el paso ya cumplido, el botón no hace nada mientras cambia el texto.
                    if (step is LessonStep.Read) MainButton("Seguir", { if (lesson.step == step) lesson.next() }, Modifier.fillMaxWidth())
                }
            }
        }
    }
}

@Composable
internal fun LessonEnd(onLeave: () -> Unit) {
    val openRules = LocalOpenRules.current
    GameDialog("Ya sabés jugar", onLeave) {
        Body("Lo demás está en el reglamento, que se abre en cualquier momento con el botón del libro.")
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            if (openRules != null) MainButton("Ver el reglamento", openRules, primary = false)
            MainButton("Crear una partida", onLeave)
        }
    }
}
