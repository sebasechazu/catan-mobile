package ovejasyladrillos.app.partida

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import ovejasyladrillos.app.R
import ovejasyladrillos.app.tablero.BoardTarget
import ovejasyladrillos.app.tablero.InteractiveBoard
import ovejasyladrillos.app.tablero.PLAYER_COLORS
import ovejasyladrillos.app.tablero.rememberBoardCameraState
import ovejasyladrillos.core.DevCard
import ovejasyladrillos.core.GameCommand
import ovejasyladrillos.core.Phase
import ovejasyladrillos.core.PlayerGameView
import ovejasyladrillos.core.Resource
import ovejasyladrillos.core.Rules
import ovejasyladrillos.core.longestRoad

/** Las ventanas que abre la persona. Las que abre el juego (descarte, ofertas, final) salen del estado. */
private sealed interface Panel {
    data object Build : Panel
    data object Trade : Panel
    data object Leave : Panel
    data class Card(val card: DevCard) : Panel
    data class Victim(val target: BoardTarget, val victims: List<Int>) : Panel
}

@Composable
fun GameScreen(match: Match, saved: SavedMatch, onLeave: () -> Unit, onRematch: () -> Unit) {
    val view = match.view
    val me = view.player
    val names = view.players.map { it.id }
    var piece by remember { mutableStateOf<Piece?>(null) }
    var chosen by remember { mutableStateOf<BoardTarget?>(null) }
    var panel by remember { mutableStateOf<Panel?>(null) }
    val cameraState = rememberBoardCameraState()
    val sounds = LocalSounds.current

    fun play(command: GameCommand) {
        // La pantalla solo ofrece jugadas válidas; un rechazo es un toque que llegó tarde.
        if (match.play(command) == null) sounds?.play(match.lastSounds)
        piece = null
        chosen = null
        panel = null
    }

    LaunchedEffect(view.stateVersion) {
        val json = if (view.winner == null) match.toJson() else null
        withContext(NonCancellable + Dispatchers.IO) { if (json == null) saved.delete() else saved.save(json) }
    }
    LaunchedEffect(view.stateVersion) {
        val command = withContext(Dispatchers.Default) { match.nextCommand() } ?: return@LaunchedEffect
        delay(if (view.tradeOffer != null) ANSWER_PAUSE else MOVE_PAUSE)
        check(match.play(command) == null) { "La compu hizo una jugada inválida: $command" }
        sounds?.play(match.lastSounds)
    }
    BackHandler { if (panel != null) panel = null else if (piece != null) { piece = null; chosen = null } else panel = Panel.Leave }

    val spots = remember(view, piece) { view.spots(piece) }
    val pieces = remember(view.buildings, view.roads, view.robber, chosen) { view.piecesWith(chosen) }

    Box(Modifier.fillMaxSize().background(Ui.Sea)) {
        Column(Modifier.fillMaxSize()) {
            Box(Modifier.weight(1f).fillMaxWidth()) {
                InteractiveBoard(
                    board = view.board,
                    pieces = pieces,
                    spots = spots,
                    chosen = chosen,
                    cameraState = cameraState,
                    onChoose = { chosen = it },
                    modifier = Modifier.fillMaxSize(),
                )
                Box(Modifier.fillMaxSize().safeDrawingPadding().padding(6.dp)) {
                    Players(view, names, Modifier.align(Alignment.TopStart))
                    Column(
                        Modifier.align(Alignment.TopCenter),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) { Prompt(match, prompt(view, names, piece)) }
                    Column(
                        Modifier.align(Alignment.TopEnd),
                        horizontalAlignment = Alignment.End,
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            if (cameraState.camera.isClose) MainButton("Ver todo", cameraState::showAll, primary = false)
                            SoundButton()
                            MainButton("Salir", { panel = Panel.Leave }, primary = false)
                        }
                        EventLog(match.log)
                    }
                }
            }
            Row(
                Modifier.fillMaxWidth().background(Ui.Panel).padding(horizontal = 30.dp, vertical = 5.dp).height(62.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Hand(view, Modifier.weight(1f)) { panel = Panel.Card(it) }
                val target = chosen
                when {
                    target != null -> {
                        MainButton("Cancelar", { chosen = null }, primary = false)
                        MainButton(if (target is BoardTarget.OnHex) "Mover acá" else "Poner acá", {
                            val victims = view.victimsAt(target)
                            if (victims.size > 1) panel = Panel.Victim(target, victims)
                            else play(view.commandAt(target, victims.singleOrNull()))
                        })
                    }
                    piece != null -> MainButton("Cancelar", { piece = null }, primary = false)
                    view.activePlayer == me && view.phase == Phase.Turn && view.tradeOffer == null ->
                        if (!view.hasRolled) {
                            MainButton("Tirar los dados", { play(GameCommand.RollDice(me)) })
                        } else {
                            MainButton("Construir", { panel = Panel.Build }, primary = false)
                            MainButton("Comerciar", { panel = Panel.Trade }, primary = false)
                            MainButton("Terminar turno", { play(GameCommand.EndTurn(me)) })
                        }
                }
            }
        }

        val offer = view.tradeOffer
        val discard = (view.phase as? Phase.Discard)?.pending?.get(me)
        when {
            view.winner != null -> GameOverDialog(match, names, onLeave, onRematch)
            discard != null -> DiscardDialog(view, discard, ::play)
            offer != null && view.activePlayer != me -> offer.threads[me]?.let { thread ->
                if (!thread.waitingForActive && view.hand.covers(thread.terms.activeGets)) AnswerDialog(view, names, offer.id, me, thread, ::play)
            }
            offer != null -> OwnOfferDialog(view, names, offer, ::play)
            else -> when (val open = panel) {
                null -> Unit
                Panel.Build -> BuildDialog(view, { panel = null }, { piece = it; panel = null }, ::play)
                Panel.Trade -> TradeDialog(view, names, { panel = null }, ::play)
                is Panel.Card -> CardDialog(view, open.card, { panel = null }, ::play)
                is Panel.Victim -> GameDialog("¿A quién le robás?", onDismiss = { panel = null }) {
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        for (victim in open.victims) {
                            val size = view.players[victim].handSize
                            MainButton("${names[victim]} ($size ${if (size == 1) "carta" else "cartas"})", {
                                play(view.commandAt(open.target, victim))
                            })
                        }
                    }
                }
                Panel.Leave -> GameDialog("¿Salir de la partida?", onDismiss = { panel = null }) {
                    Body("Queda guardada y la podés seguir después.")
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        MainButton("Seguir jugando", { panel = null })
                        MainButton("Salir", onLeave, primary = false)
                    }
                }
            }
        }
    }
}

/** Qué se espera ahora, en una línea. */
private fun prompt(view: PlayerGameView, names: List<String>, piece: Piece?): String {
    val phase = view.phase
    val active = names[view.activePlayer]
    if (phase is Phase.Discard) return "Salió un 7: descartando"
    if (view.activePlayer != view.player) {
        return when (phase) {
            is Phase.SetupSettlement, is Phase.SetupRoad -> "$active está eligiendo dónde empezar"
            Phase.MoveRobber -> "$active mueve al ladrón"
            else -> "Juega $active"
        }
    }
    return when (phase) {
        is Phase.SetupSettlement ->
            if (phase.step < names.size) "Tocá dónde va tu primer poblado" else "Tocá dónde va tu segundo poblado"
        is Phase.SetupRoad -> "Tocá dónde va el camino"
        is Phase.RoadBuilding -> if (phase.remaining == 1) "Poné un camino gratis" else "Poné ${phase.remaining} caminos gratis"
        Phase.MoveRobber -> "Tocá a dónde va el ladrón"
        else -> when {
            piece != null -> "Tocá dónde va: ${piece.label.lowercase()}"
            view.hasRolled -> "Es tu turno"
            else -> "Es tu turno: tirá los dados"
        }
    }
}

@Composable
private fun Prompt(match: Match, text: String) {
    Row(
        Modifier.background(Ui.Panel, Ui.Shape).padding(horizontal = 14.dp, vertical = 7.dp),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        PlayerBadge(match.view.activePlayer, 20.dp)
        Text(
            text,
            Modifier.semantics { liveRegion = LiveRegionMode.Polite },
            color = Color.White,
            fontWeight = FontWeight.Bold,
            fontSize = 16.sp,
        )
        // Los dados del turno anterior no dicen nada en este.
        if (match.view.hasRolled) match.lastRoll?.let {
            Die(it.first, 28.dp, Color.White)
            Die(it.second, 28.dp, Color(0xFFD9382E))
        }
    }
}

@Composable
private fun Players(view: PlayerGameView, names: List<String>, modifier: Modifier) {
    Column(modifier.width(192.dp), verticalArrangement = Arrangement.spacedBy(5.dp)) {
        view.players.forEachIndexed { i, player ->
            val isMe = i == view.player
            val shape = RoundedCornerShape(12.dp)
            Row(
                Modifier
                    .fillMaxWidth()
                    .background(Ui.Panel, shape)
                    .then(if (i == view.activePlayer) Modifier.border(2.dp, Ui.Accent, shape) else Modifier)
                    .padding(5.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box {
                    Image(
                        painterResource(if (isMe) R.drawable.avatar_oveja else R.drawable.avatar_compu),
                        null,
                        Modifier.size(42.dp).clip(CircleShape).border(3.dp, PLAYER_COLORS[i], CircleShape),
                    )
                    PlayerBadge(i, 18.dp, Modifier.align(Alignment.BottomEnd))
                }
                Column(Modifier.weight(1f)) {
                    Text(names[i], color = Color.White, fontWeight = FontWeight.Bold, fontSize = 15.sp, maxLines = 1)
                    Text(
                        "Cartas ${player.handSize} · Des. ${player.devCardCount}",
                        color = Ui.Faded, fontSize = 12.sp, lineHeight = 14.sp, maxLines = 1,
                    )
                    Row {
                        Text(
                            "Cab. ${player.playedKnights}",
                            color = if (view.largestArmyHolder == i) Ui.Accent else Ui.Faded,
                            fontSize = 12.sp, lineHeight = 14.sp,
                        )
                        Text(
                            " · Ruta ${remember(view.roads, view.buildings) { view.longestRoad(i) }}",
                            color = if (view.longestRoadHolder == i) Ui.Accent else Ui.Faded,
                            fontSize = 12.sp, lineHeight = 14.sp,
                        )
                    }
                }
                Text(
                    "${if (isMe) view.totalPoints else view.visiblePoints(i)}",
                    color = Ui.Accent, fontWeight = FontWeight.Black, fontSize = 22.sp,
                )
            }
        }
    }
}

@Composable
private fun EventLog(log: List<LogLine>) {
    var open by remember { mutableStateOf(true) }
    val scroll = rememberScrollState()
    LaunchedEffect(log.lastOrNull(), log.size, open) { scroll.animateScrollTo(scroll.maxValue) }
    Column(
        Modifier.width(if (open) 200.dp else 90.dp).background(Ui.Panel, Ui.Shape).padding(8.dp),
        verticalArrangement = Arrangement.spacedBy(3.dp),
    ) {
        Text(
            if (open) "Ocultar" else "Ver jugadas",
            Modifier.fillMaxWidth().clickable { open = !open },
            color = Ui.Faded, fontSize = 12.sp, fontWeight = FontWeight.Bold,
        )
        if (open) {
            Column(Modifier.heightIn(max = 170.dp).verticalScroll(scroll), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                for (line in log.takeLast(SHOWN_LOG)) {
                    Row(horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                        if (line.player != null) PlayerBadge(line.player, 13.dp, Modifier.padding(top = 2.dp))
                        Text(line.text, color = Color.White, fontSize = 13.sp, lineHeight = 16.sp)
                    }
                }
            }
        }
    }
}

@Composable
private fun Hand(view: PlayerGameView, modifier: Modifier, onCard: (DevCard) -> Unit) {
    Row(
        modifier.horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(5.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        for (resource in Resource.entries) ResourceCard(resource, view.hand[resource])
        val cards = (view.devCards + view.newDevCards).groupingBy { it }.eachCount()
        for ((card, count) in cards) {
            Box(Modifier.clip(RoundedCornerShape(6.dp)).clickable { onCard(card) }) {
                Image(painterResource(card.image), card.label, Modifier.height(60.dp))
                if (count > 1) {
                    Text(
                        "$count",
                        Modifier.align(Alignment.BottomEnd).background(Ui.Ink, RoundedCornerShape(6.dp)).padding(horizontal = 5.dp),
                        color = Color.White, fontWeight = FontWeight.Bold, fontSize = 14.sp, overflow = TextOverflow.Clip,
                    )
                }
            }
        }
        if (view.hand.total > Rules.HAND_LIMIT) {
            Text("Con un 7\nperdés la mitad", color = Ui.Accent, fontSize = 12.sp, lineHeight = 14.sp)
        }
    }
}

/** Lo que espera la compu antes de cada jugada, para que se pueda seguir lo que hace. */
private const val MOVE_PAUSE = 1_000L
private const val ANSWER_PAUSE = 500L
private const val SHOWN_LOG = 30
