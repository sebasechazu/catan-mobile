package ovejasyladrillos.app.sala

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import ovejasyladrillos.app.R
import ovejasyladrillos.app.amigos.Friends
import ovejasyladrillos.app.amigos.Pages
import ovejasyladrillos.app.amigos.PersonRow
import ovejasyladrillos.app.cuenta.ServerClock
import ovejasyladrillos.app.enlace.AppLink
import ovejasyladrillos.app.enlace.share
import ovejasyladrillos.app.partida.Body
import ovejasyladrillos.app.partida.GameDialog
import ovejasyladrillos.app.partida.Label
import ovejasyladrillos.app.partida.MainButton
import ovejasyladrillos.app.partida.ScreenBar
import ovejasyladrillos.app.partida.Ui
import ovejasyladrillos.app.partida.avatarOf
import ovejasyladrillos.app.partida.hexagons
import ovejasyladrillos.app.partida.image
import ovejasyladrillos.app.partida.symmetricHorizontal
import ovejasyladrillos.app.partida.withClick
import ovejasyladrillos.app.tablero.playerPalette
import ovejasyladrillos.core.BoardType
import ovejasyladrillos.core.Bot
import ovejasyladrillos.core.DiceMode
import ovejasyladrillos.core.GameConfig
import ovejasyladrillos.core.LobbyAction
import ovejasyladrillos.core.LobbySeat
import ovejasyladrillos.core.LobbyView

/** Las reglas de una sala, en una línea. */
internal fun GameConfig.describe(): String = listOfNotNull(
    if (boardType == BoardType.BEGINNER) "Tablero de principiantes" else "Tablero al azar",
    if (diceMode == DiceMode.DECK) "Mazo de 36" else "Dados al azar",
    "Ladrón amigable".takeIf { friendlyRobber },
    "Sin ladrón al principio".takeIf { delayedRobber },
).joinToString(" · ")

/** Cuánto tiempo hay por turno. */
internal val LobbyView.pace: String
    get() = if (isByTurns) "Por turnos (24 h)" else "En vivo (5 min)"

/** Redondea para arriba. Nunca pasa de 24 h, aunque el reloj del celular atrase. */
internal fun closingText(left: Long): String {
    val minutes = ((left + 59_999) / 60_000).coerceIn(1, 24 * 60)
    return if (minutes > 60) "Se cierra en ${(minutes + 59) / 60} h" else "Se cierra en $minutes min"
}

private enum class Asking { BOT, COLOR, FRIEND, LEAVE, ALONE }

/** La sala mientras se arma una partida con amigos. Una por turnos se puede dejar abierta y volver al inicio. [onAlone] la cierra y juega contra la compu, con esos rivales. */
@Composable
internal fun LobbyScreen(lobby: LobbyView, lobbies: Lobbies, friends: Friends?, presence: PresenceFeed?, clock: ServerClock, hasSaved: Boolean, onAlone: (rivals: List<String>) -> Unit) {
    val scope = rememberCoroutineScope()
    var asking by remember { mutableStateOf<Asking?>(null) }
    var removing by remember { mutableStateOf<LobbySeat?>(null) }
    fun act(action: LobbyAction) {
        asking = null
        removing = null
        scope.launch { lobbies.act(lobby, action) }
    }
    val back = { if (lobby.isByTurns) lobbies.setAside(lobby) else asking = Asking.LEAVE }
    BackHandler(onBack = back)
    val closing by produceState(closingText(lobby.expiresAt - System.currentTimeMillis()), lobby.expiresAt) {
        while (true) {
            value = closingText(lobby.expiresAt - System.currentTimeMillis())
            delay(30_000)
        }
    }
    val me = lobby.seats[lobby.you!!].name
    val others = remember(lobby.seats) { lobby.seats.filter { !it.isBot && it.name != me }.map { it.name } }
    // Por turnos se empieza aunque falte alguno.
    val away = presence.away(lobby.id, me, others, clock).takeUnless { lobby.isByTurns }.orEmpty()
    val isAlone = lobby.seats.count { !it.isBot } == 1
    LaunchedEffect(Unit) { lobbies.clearProblem() }
    Column(Modifier.fillMaxSize().background(Ui.Bar)) {
        ScreenBar("Sala", if (lobby.isByTurns) "Volver al inicio" else "Salir de la sala", back) {
            Text("${lobby.pace} · ${lobby.config.describe()} · $closing", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 14.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
            if (lobby.isByTurns) MainButton("Salir", { asking = Asking.LEAVE }, primary = false)
        }
        Column(
            Modifier
                .weight(1f)
                .fillMaxWidth()
                .hexagons()
                .windowInsetsPadding(WindowInsets.safeDrawing.symmetricHorizontal().only(WindowInsetsSides.Horizontal + WindowInsetsSides.Bottom))
                .padding(horizontal = 16.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Row(Modifier.weight(1f).fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                for (i in 0 until lobby.playerCount) {
                    val seat = lobby.seats.getOrNull(i)
                    val click: (() -> Unit)? = when {
                        lobbies.isBusy -> null
                        i == lobby.you -> ({ asking = Asking.COLOR })
                        !lobby.isHost -> null
                        seat == null -> ({ asking = Asking.BOT })
                        else -> ({ removing = seat })
                    }
                    SeatCard(lobby, i, seat, isAway = seat != null && !seat.isBot && seat.name in away, click, Modifier.weight(1f).fillMaxHeight())
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
                MainButton("Invitar amigo", { asking = Asking.FRIEND }, enabled = !lobby.isFull && !lobbies.isBusy, color = Ui.Blue)
                val context = LocalContext.current
                if (!lobby.isFull) MainButton("Compartir link", { context.share(AppLink.Room(lobby.id)) }, primary = false)
                Text(
                    lobbies.problem ?: status(lobby, away), Modifier.weight(1f).semantics { liveRegion = LiveRegionMode.Polite },
                    color = if (lobbies.problem == null) Color.White else Ui.Accent, fontSize = 15.sp, lineHeight = 19.sp, maxLines = 2, overflow = TextOverflow.Ellipsis,
                )
                if (isAlone) MainButton("Jugar contra la compu", { asking = Asking.ALONE }, enabled = !lobbies.isBusy, primary = false)
                else if (lobby.isHost) MainButton("Empezar partida", { act(LobbyAction.Start) }, enabled = lobby.canStart && away.isEmpty() && !lobbies.isBusy)
            }
        }
    }

    when (asking) {
        Asking.BOT -> GameDialog("¿Quién se sienta acá?", onDismiss = { asking = null }) {
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                for (name in Bot.NAMES - lobby.seats.filter { it.isBot }.map { it.name }.toSet()) {
                    Face(name, avatarOf(name), Modifier.width(96.dp)) { act(LobbyAction.AddBot(name)) }
                }
            }
        }
        Asking.COLOR -> GameDialog("Tu color", onDismiss = { asking = null }) {
            val taken = lobby.seats.filterIndexed { i, seat -> i != lobby.you && !seat.isBot }.map { it.color }
            for (row in playerPalette.choices.withIndex().chunked(3)) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    for ((i, choice) in row) {
                        val isFree = i !in taken
                        Row(
                            Modifier.width(130.dp).clip(Ui.Shape).background(Ui.PanelLight)
                                .border(2.dp, if (lobby.seats[lobby.you!!].color == i) Ui.Accent else Ui.Line, Ui.Shape)
                                .clickable(enabled = isFree, onClick = withClick { act(LobbyAction.SetColor(i)) })
                                .alpha(if (isFree) 1f else 0.4f).padding(8.dp),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            ColorDot(i)
                            Text(if (isFree) choice.label else "Ocupado", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 15.sp)
                        }
                    }
                }
            }
        }
        Asking.FRIEND -> InviteDialog(lobby, friends, onInvite = { act(LobbyAction.Invite(it)) }, onDismiss = { asking = null })
        Asking.LEAVE -> GameDialog("¿Salir de la sala?", onDismiss = { asking = null }) {
            Body(
                when {
                    isAlone -> "No queda nadie más, así que se cierra."
                    lobby.isHost -> "Pasa a mandar quien entró después de vos."
                    else -> "Tu lugar queda libre."
                },
            )
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                MainButton("Quedarme", { asking = null }, primary = false)
                MainButton("Salir", { act(LobbyAction.Leave) }, color = Ui.Red)
            }
        }
        Asking.ALONE -> GameDialog("¿Jugar contra la compu?", onDismiss = { asking = null }) {
            Body("Se cierra la sala y jugás ahora, con las mismas reglas." + if (hasSaved) " La partida que tenés guardada se pierde." else "")
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                MainButton("Volver", { asking = null }, primary = false)
                MainButton("Jugar", {
                    asking = null
                    val bots = lobby.seats.filter { it.isBot }.map { it.name }
                    onAlone((bots + (Bot.NAMES - bots.toSet())).take(lobby.playerCount - 1))
                })
            }
        }
        null -> Unit
    }
    removing?.let { seat ->
        GameDialog("¿Sacar a ${seat.name}?", onDismiss = { removing = null }) {
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                MainButton("Volver", { removing = null }, primary = false)
                MainButton("Sacar", { act(LobbyAction.Remove(seat.name, seat.isBot)) }, color = Ui.Red)
            }
        }
    }
}

private fun status(lobby: LobbyView, away: Set<String>): String {
    val missing = lobby.playerCount - lobby.seats.size
    return when {
        lobby.invited.isNotEmpty() && missing > 0 -> "Esperando a ${lobby.invited.joinToString()}"
        missing > 0 && lobby.isHost -> "Invitá amigos o tocá un lugar libre para sumar a la compu"
        missing > 0 -> if (missing == 1) "Falta 1 jugador" else "Faltan $missing jugadores"
        !lobby.canStart -> "Hace falta al menos un amigo"
        away.isNotEmpty() -> "Falta que ${away.joinToString(" y ")} ${if (away.size == 1) "abra" else "abran"} la sala"
        lobby.isHost -> "Ya están todos"
        else -> "Ya están todos. Falta que ${lobby.seats[0].name} empiece"
    }
}

@Composable
private fun SeatCard(lobby: LobbyView, index: Int, seat: LobbySeat?, isAway: Boolean, onClick: (() -> Unit)?, modifier: Modifier) {
    Column(
        modifier
            .clip(Ui.Shape)
            .background(Ui.Panel)
            .border(if (seat == null) 1.dp else 2.dp, seat?.let { playerPalette.choices[it.color].color } ?: Ui.Line, Ui.Shape)
            .then(if (onClick == null) Modifier else Modifier.clickable(onClick = withClick(onClick)))
            .padding(8.dp),
        verticalArrangement = Arrangement.spacedBy(5.dp, Alignment.CenterVertically),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        if (seat == null) {
            Image(painterResource(R.drawable.avatar_compu), null, Modifier.size(72.dp).clip(CircleShape).alpha(0.3f))
            Text("Libre", color = Color.White, fontWeight = FontWeight.Black, fontSize = 17.sp)
            Text(if (lobby.isHost) "Sumar a la compu" else "Esperando", color = if (lobby.isHost) Ui.Accent else Ui.Faded, fontSize = 14.sp)
            return@Column
        }
        Image(painterResource(seat.image), null, Modifier.size(72.dp).clip(CircleShape).alpha(if (isAway) 0.35f else 1f))
        Text(seat.name, color = Color.White, fontWeight = FontWeight.Black, fontSize = 17.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
            ColorDot(seat.color)
            Text(playerPalette.choices[seat.color].label, color = Color.White, fontSize = 14.sp)
        }
        Label(
            when {
                seat.isBot -> "Compu"
                isAway -> "Sin conexión"
                index == lobby.you -> "Vos · cambiar color"
                index == 0 -> "Manda en la sala"
                else -> "Amigo"
            },
        )
    }
}

@Composable
private fun ColorDot(color: Int) = Box(
    Modifier.size(18.dp).background(playerPalette.choices[color].color, CircleShape).border(1.5.dp, Color.White, CircleShape),
)

@Composable
private fun Face(name: String, image: Int, modifier: Modifier, onClick: () -> Unit) = Column(
    modifier.clip(Ui.Shape).background(Ui.PanelLight).clickable(onClick = withClick(onClick)).padding(vertical = 6.dp),
    horizontalAlignment = Alignment.CenterHorizontally,
) {
    Image(painterResource(image), null, Modifier.size(52.dp).clip(CircleShape))
    Text(name, color = Color.White, fontWeight = FontWeight.Bold, fontSize = 14.sp)
}

@Composable
private fun InviteDialog(lobby: LobbyView, friends: Friends?, onInvite: (String) -> Unit, onDismiss: () -> Unit) {
    LaunchedEffect(friends) { friends?.load() }
    GameDialog("Invitar a un amigo", onDismiss = onDismiss) {
        val inside = lobby.seats.filter { !it.isBot }.map { it.name } + lobby.invited
        val list = friends?.list?.friends?.minus(inside.toSet())
        Column(Modifier.widthIn(min = 380.dp)) {
            when {
                list == null -> Body(if (friends?.isBusy == true) "Buscando…" else "No se pudo traer la lista de amigos.")
                list.isEmpty() -> Body(if (friends.list?.friends?.isEmpty() == true) "Todavía no tenés amigos agregados." else "Ya invitaste a todos.")
                else -> Pages(list, 3) { name -> PersonRow(name) { MainButton("Invitar", { onInvite(name) }, color = Ui.Blue) } }
            }
        }
    }
}

/** Alguien invitó a jugar. */
@Composable
internal fun InvitationDialog(lobby: LobbyView, lobbies: Lobbies, onAnswer: (LobbyAction) -> Unit, onJoin: () -> Unit) {
    val host = lobby.seats[0]
    GameDialog("${host.name} te invita a jugar") {
        Row(horizontalArrangement = Arrangement.spacedBy(14.dp), verticalAlignment = Alignment.CenterVertically) {
            Image(painterResource(host.image), null, Modifier.size(64.dp).clip(CircleShape))
            Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Body(if (lobby.playerCount == 2) "Duelo en la isla, de a dos" else "Partida de ${lobby.playerCount} jugadores")
                Text(lobby.pace, color = Color.White, fontWeight = FontWeight.Bold, fontSize = 14.sp)
                Text(lobby.config.describe(), color = Ui.Faded, fontSize = 14.sp)
                val problem = lobbies.problem ?: "Ya se llenó. Si alguien sale, vas a poder entrar.".takeIf { lobby.isFull }
                if (problem != null) Text(problem, color = Ui.Accent, fontSize = 14.sp, textAlign = TextAlign.Start)
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            MainButton("No, gracias", { onAnswer(LobbyAction.Leave) }, primary = false, enabled = !lobbies.isBusy)
            MainButton("Entrar", onJoin, enabled = !lobbies.isBusy && !lobby.isFull)
        }
    }
}
