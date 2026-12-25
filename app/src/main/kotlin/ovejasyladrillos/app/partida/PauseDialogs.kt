package ovejasyladrillos.app.partida

import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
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
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import ovejasyladrillos.app.amigos.Pages
import ovejasyladrillos.app.amigos.PersonRow
import ovejasyladrillos.core.GameBreak
import ovejasyladrillos.core.LobbyView
import ovejasyladrillos.core.PauseAction
import ovejasyladrillos.core.PauseVote

private const val DAY = 24 * 60 * 60_000L

/** Cuánto falta para que se cierre una partida en pausa. Redondea para arriba. */
internal fun daysText(left: Long): String = ((left + DAY - 1) / DAY).coerceAtLeast(1).let { if (it == 1L) "1 día" else "$it días" }

@Composable
internal fun AskPauseDialog(onAsk: () -> Unit, onDismiss: () -> Unit) = GameDialog("¿Pedir una pausa?", onDismiss = onDismiss) {
    Body("Si todos los conectados aceptan, la siguen otro día.")
    Body("Podés pedirla una vez entre un turno tuyo y el siguiente.")
    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        MainButton("Seguir jugando", onDismiss, primary = false)
        MainButton("Pedir pausa", onAsk)
    }
}

/** La votación. Tapa la mesa, porque mientras dura no se juega. */
@Composable
internal fun VoteDialog(match: OnlineMatch, vote: PauseVote, names: List<String>) {
    val me = match.human
    GameDialog(if (vote.by == me) "Pediste una pausa" else "${names[vote.by]} quiere pausar") {
        Body("Si todos aceptan, la siguen otro día.")
        val left = clockText(timeLeft(match, vote.endsAt))
        if (me in vote.voters && me !in vote.yes) {
            Body("Te quedan $left. Si no contestás, la partida sigue.", Ui.Accent)
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                MainButton("Seguir jugando", { match.pause(PauseAction.REFUSE) }, primary = false, enabled = !match.isAnswering)
                MainButton("Pausar", { match.pause(PauseAction.ACCEPT) }, enabled = !match.isAnswering)
            }
        } else {
            val missing = (vote.voters - vote.yes).map { names[it] }
            Body("Falta que ${if (missing.size == 1) "conteste" else "contesten"} ${missing.inWords()}. Quedan $left.", Ui.Accent)
        }
        match.note?.let { Body(it, Ui.Accent) }
    }
}

/** La partida en pausa y la sala para seguirla: quién llegó y quién falta. */
@Composable
internal fun BreakDialog(match: OnlineMatch, rest: GameBreak, names: List<String>, onLeave: () -> Unit) {
    val me = match.human
    val view = match.view
    val away = LocalAway.current
    var isAbandoning by remember { mutableStateOf(false) }
    if (isAbandoning && !view.isWatching) return GameDialog("¿Abandonar la partida?", onDismiss = { isAbandoning = false }, border = Ui.Red) {
        Body("La compu juega en tu lugar hasta el final, y ya no te esperan para seguir.")
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            MainButton("Volver", { isAbandoning = false }, primary = false)
            MainButton("Abandonar", match::abandon, enabled = !match.isBusy, color = Ui.Red)
        }
        match.problem?.let { Body(it, Ui.Accent) }
    }
    GameDialog("Partida en pausa") {
        val needed = view.players.indices.filter { !match.seats[it].isBot && !view.players[it].isReplaced }
        val present = needed.filter { it in rest.arrived && it !in away }
        val missing = (needed - present.toSet()).map { names[it] }
        Row(horizontalArrangement = Arrangement.spacedBy(14.dp)) {
            for (seat in needed) Column(Modifier.widthIn(min = 84.dp, max = 130.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                val isHere = seat in present
                Image(painterResource(match.seats[seat].image), null, Modifier.size(56.dp).clip(CircleShape).alpha(if (isHere || rest.arrived.isEmpty()) 1f else 0.35f))
                Text(names[seat], color = Color.White, fontWeight = FontWeight.Black, fontSize = 15.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                if (rest.arrived.isNotEmpty()) Text(if (isHere) "Llegó" else "Falta", color = if (isHere) Ui.Accent else Ui.Faded, fontWeight = FontWeight.Bold, fontSize = 14.sp)
            }
        }
        val isWaiting = me in rest.arrived && !view.isWatching
        Body(
            when {
                view.isWatching -> "La compu juega en tu lugar."
                rest.arrived.isEmpty() -> "Quedó guardada. Para seguirla tienen que volver todos."
                !isWaiting -> "${rest.arrived.map { names[it] }.inWords()} ${if (rest.arrived.size == 1) "quiere" else "quieren"} seguir. Falta que entres vos."
                missing.isEmpty() -> "Ya están todos. Empezando…"
                else -> if (missing.size == 1) "Falta ${missing[0]}. El aviso le aparece en el inicio de la app." else "Faltan ${missing.inWords()}. El aviso les aparece en el inicio de la app."
            },
        )
        Text("Si no la siguen, se cierra sola en ${daysText(rest.closesAt - match.time())}.", color = Ui.Faded, fontSize = 14.sp)
        match.note?.let { Body(it, Ui.Accent) }
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            if (!view.isWatching) MainButton("Abandonar", { isAbandoning = true }, color = Ui.Red)
            MainButton("Volver al inicio", onLeave, primary = isWaiting || view.isWatching || rest.arrived.isEmpty())
            if (!isWaiting && !view.isWatching) MainButton(
                if (rest.arrived.isEmpty()) "Proponer seguir" else "Entrar", { match.pause(PauseAction.RESUME) },
                enabled = !match.isAnswering, primary = rest.arrived.isNotEmpty(),
            )
        }
    }
}

/** Las partidas en pausa, desde el inicio. Con [isPlaying] no se puede volver a ninguna: hay una sola en vivo a la vez. */
@Composable
internal fun PausedDialog(games: List<LobbyView>, isPlaying: Boolean, now: Long, onResume: (LobbyView) -> Unit, onDismiss: () -> Unit) =
    GameDialog("Partidas en pausa", onDismiss = onDismiss) {
        Column(Modifier.widthIn(min = 440.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            if (isPlaying) Body("Para seguir una, primero terminá la que estás jugando.", Ui.Accent)
            Pages(games.map { it.id }, 3) { id ->
                val game = games.first { it.id == id }
                val paused = game.paused!!
                PersonRow("Con ${game.others.inWords()}", "Se cierra en ${daysText(paused.closesAt - now)}") {
                    MainButton(if (paused.isProposed(now)) "Entrar" else "Proponer seguir", { onResume(game) }, enabled = !isPlaying, color = Ui.Blue)
                }
            }
        }
    }

/** Alguien está esperando para seguir una partida en pausa. */
@Composable
internal fun ResumeDialog(game: LobbyView, onResume: () -> Unit, onDismiss: () -> Unit) =
    GameDialog("${game.paused!!.proposedBy} quiere seguir la partida") {
        Body("La dejaron en pausa. Sigue cuando estén todos.")
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            MainButton("Ahora no", onDismiss, primary = false)
            MainButton("Entrar", onResume)
        }
    }

/** Los demás que la juegan, sin quien mira. */
private val LobbyView.others: List<String>
    get() = seats.filterIndexed { i, _ -> i != you }.map { it.name }
