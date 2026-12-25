package ovejasyladrillos.app.partida

import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay

/** Desde cuándo el reloj avisa que queda poco. */
private const val HURRY = 30_000L

/** Un rojo claro: el de los botones no se lee sobre el fondo oscuro. */
private val HurryColor = Color(0xFFFB7185)

/** 65.000 ms es "1:05", y desde una hora, "17 h 20 min". Para arriba: en 0:00 ya no queda nada. */
internal fun clockText(left: Long): String {
    val seconds = (left.coerceAtLeast(0) + 999) / 1_000
    if (seconds >= 3_600) {
        val minutes = (seconds + 59) / 60
        return "${minutes / 60} h" + if (minutes % 60 > 0) " ${minutes % 60} min" else ""
    }
    return "${seconds / 60}:${(seconds % 60).toString().padStart(2, '0')}"
}

/** Lo que falta para [endsAt], que se va actualizando. */
@Composable
internal fun timeLeft(match: Match, endsAt: Long): Long {
    val left by produceState(endsAt - match.time(), match, endsAt) {
        while (true) {
            value = endsAt - match.time()
            if (value <= 0) break
            // Hasta el próximo cambio de segundo.
            delay((value - 1) % 1_000 + 1)
        }
    }
    return left
}

/** Lo que le queda al turno. No aparece si no corre ningún reloj. */
@Composable
internal fun TurnClock(match: Match) {
    val clock = match.clock
    val endsAt = clock.turnEndsAt
    when {
        endsAt != null -> ClockText(timeLeft(match, endsAt), "Quedan")
        clock.turnLeft != null -> ClockText(clock.turnLeft!!, "Reloj frenado: quedan", Ui.Faded)
    }
}

/** Lo que le queda a la persona para contestar. [then] dice qué pasa si no llega. */
@Composable
internal fun AnswerClock(match: Match, then: String = "") {
    val endsAt = match.clock.answerBy ?: return
    val left = clockText(timeLeft(match, endsAt))
    Body("Te quedan $left. $then".trim(), Ui.Accent)
}

@Composable
private fun ClockText(left: Long, label: String, color: Color = if (left <= HURRY) HurryColor else Ui.Accent) {
    val text = clockText(left)
    Text(
        text,
        Modifier.clearAndSetSemantics { contentDescription = "$label $text" },
        color = color,
        fontWeight = FontWeight.Black,
        fontSize = 14.sp,
        // Todos los números del mismo ancho, para que no baile.
        style = TextStyle(fontFeatureSettings = "tnum"),
    )
}
