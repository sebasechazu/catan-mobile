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
import ovejasyladrillos.core.GameBreak
import ovejasyladrillos.core.LobbyView
import ovejasyladrillos.core.PauseAction
import ovejasyladrillos.core.PauseVote

private const val DAY = 24 * 60 * 60_000L

/** Cuánto falta para que se cierre una partida en pausa. Redondea para arriba. */
internal fun daysText(left: Long): String = ((left + DAY - 1) / DAY).coerceAtLeast(1).let { if (it == 1L) "1 día" else "$it días" }

/** Cuánto falta para poder seguir sin alguien. Redondea para arriba. */
internal fun waitText(left: Long): String = if (left > 2 * DAY) daysText(left) else clockText(left)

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
    var isSkipping by remember { mutableStateOf(false) }
    if (isAbandoning && !view.isWatching) return GameDialog("¿Abandonar la partida?", onDismiss = { isAbandoning = false }, border = Ui.Red) {
        Body("La compu juega en tu lugar hasta el final, y ya no te esperan para seguir.")
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            MainButton("Volver", { isAbandoning = false }, primary = false)
            MainButton("Abandonar", match::abandon, enabled = !match.isBusy, color = Ui.Red)
        }
        match.problem?.let { Body(it, Ui.Accent) }
    }
    val needed = view.players.indices.filter { !match.seats[it].isBot && !view.players[it].isReplaced }
    val present = needed.filter { it in rest.arrived && it !in away }
    val absent = needed - present.toSet()
    val missing = absent.map { names[it] }
    val isWaiting = me in rest.arrived && !view.isWatching
    // Con la app abierta en la partida alcanza para que lo esperen.
    val skippableAt = absent.map { rest.skippableAt(it) }.takeIf { isWaiting && absent.isNotEmpty() && away.containsAll(absent) && null !in it }?.maxOf { it!! }
    val canSkip = skippableAt != null && timeLeft(match, skippableAt) <= 0
    val skip = rest.skip?.takeIf { it.missing == absent.toSet() }
    if (isSkipping && canSkip) return GameDialog("¿Seguir sin ${missing.inWords()}?", onDismiss = { isSkipping = false }) {
        Body(if (missing.size == 1) "La compu juega en su lugar hasta el final, y no suma puntos." else "La compu juega en sus lugares hasta el final, y no suman puntos.")
        if (present.size > 1) Body("Tienen que aceptar todos los que están.")
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            MainButton("Esperar", { isSkipping = false }, primary = false)
            MainButton("Seguir", { isSkipping = false; match.pause(PauseAction.SKIP) }, enabled = !match.isAnswering)
        }
    }
    GameDialog("Partida en pausa") {
        Row(horizontalArrangement = Arrangement.spacedBy(14.dp)) {
            for (seat in needed) Column(Modifier.widthIn(min = 84.dp, max = 130.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                val isHere = seat in present
                Image(painterResource(match.seats[seat].image), null, Modifier.size(56.dp).clip(CircleShape).alpha(if (isHere || rest.arrived.isEmpty()) 1f else 0.35f))
                Text(names[seat], color = Color.White, fontWeight = FontWeight.Black, fontSize = 15.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                if (rest.arrived.isNotEmpty()) Text(if (isHere) "Llegó" else "Falta", color = if (isHere) Ui.Accent else Ui.Faded, fontWeight = FontWeight.Bold, fontSize = 14.sp)
            }
        }
        Body(
            when {
                view.isWatching -> "La compu juega en tu lugar."
                rest.arrived.isEmpty() -> "Quedó guardada. Para seguirla tienen que volver todos."
                !isWaiting -> "${rest.arrived.map { names[it] }.inWords()} ${if (rest.arrived.size == 1) "quiere" else "quieren"} seguir. Falta que entres vos."
                missing.isEmpty() -> "Ya están todos. Empezando…"
                else -> if (missing.size == 1) "Falta ${missing[0]}. Ya le mandamos un aviso." else "Faltan ${missing.inWords()}. Ya les mandamos un aviso."
            },
        )
        if (isWaiting && absent.isNotEmpty()) {
            val without = "sin ${missing.inWords()}"
            val pending = skip?.let { vote -> present.filter { it !in vote.yes }.map { names[it] } }.orEmpty()
            when {
                skip != null && me in skip.yes && pending.isNotEmpty() -> Body("Para seguir $without falta que ${if (pending.size == 1) "acepte" else "acepten"} ${pending.inWords()}.", Ui.Accent)
                skip != null && canSkip -> Body("${skip.yes.map { names[it] }.inWords()} ${if (skip.yes.size == 1) "quiere" else "quieren"} seguir $without.", Ui.Accent)
                canSkip -> Unit
                skippableAt != null -> Text("Se puede seguir $without en ${waitText(timeLeft(match, skippableAt))}.", color = Ui.Faded, fontSize = 14.sp)
                else -> Text("Si alguien no vuelve, se puede seguir sin esa persona a los 7 días de pausa, avisándole 2 días antes.", color = Ui.Faded, fontSize = 14.sp)
            }
        }
        Text("Si no la siguen, se cierra sola en ${daysText(rest.closesAt - match.time())}.", color = Ui.Faded, fontSize = 14.sp)
        match.note?.let { Body(it, Ui.Accent) }
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            if (!view.isWatching) MainButton("Abandonar", { isAbandoning = true }, color = Ui.Red)
            MainButton("Volver al inicio", onLeave, primary = isWaiting || view.isWatching || rest.arrived.isEmpty())
            if (canSkip && skip?.yes?.contains(me) != true) MainButton("Seguir sin los que faltan", { isSkipping = true }, primary = false, enabled = !match.isAnswering)
            if (!isWaiting && !view.isWatching) MainButton(
                if (rest.arrived.isEmpty()) "Proponer seguir" else "Entrar", { match.pause(PauseAction.RESUME) },
                enabled = !match.isAnswering, primary = rest.arrived.isNotEmpty(),
            )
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
