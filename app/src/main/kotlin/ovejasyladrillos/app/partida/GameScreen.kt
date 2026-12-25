package ovejasyladrillos.app.partida

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandHorizontally
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.shrinkHorizontally
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBars
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import ovejasyladrillos.app.R
import ovejasyladrillos.app.reglamento.RulesButton
import ovejasyladrillos.app.tutorial.Lesson
import ovejasyladrillos.app.tutorial.LessonArrow
import ovejasyladrillos.app.tutorial.LessonButton
import ovejasyladrillos.app.tutorial.LessonEnd
import ovejasyladrillos.app.tutorial.LessonPanel
import ovejasyladrillos.app.tutorial.LessonPointer
import ovejasyladrillos.app.tutorial.LessonPointers
import ovejasyladrillos.app.tutorial.LessonStep
import ovejasyladrillos.app.tutorial.LocalLessonPointer
import ovejasyladrillos.app.tutorial.pointed
import ovejasyladrillos.app.tablero.BoardAction
import ovejasyladrillos.app.tablero.BoardCameraState
import ovejasyladrillos.app.tablero.BoardTarget
import ovejasyladrillos.app.tablero.center
import ovejasyladrillos.app.tablero.DICE_COLORS
import ovejasyladrillos.app.tablero.InteractiveBoard
import ovejasyladrillos.app.tablero.LIGHT_TIME
import ovejasyladrillos.app.tablero.ROBBER_TIME
import ovejasyladrillos.app.tablero.ROLL_TIME
import ovejasyladrillos.app.tablero.rememberBoardCameraState
import ovejasyladrillos.app.perfil.News
import ovejasyladrillos.app.tablero.humanSeat
import ovejasyladrillos.app.tablero.tableSeats
import ovejasyladrillos.core.DevCard
import ovejasyladrillos.core.FinishedGame
import ovejasyladrillos.core.GameCommand
import ovejasyladrillos.core.GameEvent
import ovejasyladrillos.core.Hex
import ovejasyladrillos.core.NeutralPiece
import ovejasyladrillos.core.PauseAction
import ovejasyladrillos.core.Phase
import ovejasyladrillos.core.PlayerGameView
import ovejasyladrillos.core.Resource
import ovejasyladrillos.core.ResourceCounts
import ovejasyladrillos.core.Rules

/** Lo que espera la compu antes de cada jugada, para que se pueda seguir lo que hace. */
private const val MOVE_PAUSE = 1_000L
private const val ANSWER_PAUSE = 500L
private const val BUBBLE_MIN = 1_800L
private const val BUBBLE_REST = 1_000L
/** Lo que queda en la esquina lo que dijo una persona: puede ser más largo que lo de la compu. */
private const val SPOKEN_TIME = 5_000L
/** El robo: cuánto se muestra la carta antes de volar y cuánto más queda el aviso. */
private const val SHOW_CARD = 450L
private const val NOTICE_TIME = 1_500L
private const val MISSED_TIME = 2_500L
private const val NOTE_TIME = 4_000L
/** Lo que tarda en apoyarse el camino que da la Gran Ruta. */
private const val AWARD_WAIT = 600L
private const val SHOWN_LOG = 30
/** Que se vea la jugada que ganó antes de abrir el final. */
private const val END_PAUSE = 1_200L
/** Desde cuándo se avisa que la jugada todavía está en camino. */
private const val SLOW_TIME = 1_500L

/** Las ventanas que abre la persona. Las que abre el juego (descarte, ofertas, final) salen del estado. */
private sealed interface Panel {
    data object Trade : Panel
    data object Cards : Panel
    data object Tokens : Panel
    data object Leave : Panel
    data object Abandon : Panel
    data object Pause : Panel
    data class Card(val card: DevCard) : Panel
    data class Victim(val target: BoardTarget, val victims: List<Int>) : Panel
}

/** Qué botones van en la barra de abajo. */
private data class BarState(val building: Boolean, val chosen: BoardTarget?) {
    /** Solo se animan cuando cambia esto, y no al elegir otro lugar. */
    val kind: Int get() = if (chosen != null) 2 else if (building) 1 else 0
}

/** La partida. Con [lesson] es la del tutorial, que no se guarda y solo deja hacer lo que pide cada paso. */
@Composable
fun GameScreen(
    match: Match,
    saved: SavedMatch?,
    isPaused: Boolean,
    onLeave: () -> Unit,
    onSettings: () -> Unit = {},
    /** Falta si no se puede pedir otra. */
    onRematch: () -> Unit = {},
    rematchNote: String? = null,
    onFinish: (FinishedGame) -> Unit = {},
    news: News? = null,
    lesson: Lesson? = null,
    /** Contra la compu no hay. */
    chat: GameChat? = null,
    /** Vuelve a mostrar lo que pasó desde el último turno. Falta si no es por turnos. */
    onRecap: (() -> Unit)? = null,
) {
    // Antes de dibujar nada: los colores se reparten según dónde se sienta la persona.
    remember(match) {
        humanSeat = match.human
    }
    val view = match.view
    val me = view.player
    val isWatching = view.isWatching
    val replaced = view.players.map { it.isReplaced }
    // A quien reemplazó la compu se lo ve con cara de robot.
    remember(match, replaced) {
        tableSeats = (match as? OnlineMatch)?.seats?.mapIndexed { i, seat -> if (replaced[i]) seat.copy(isBot = true) else seat }
    }
    val names = view.players.map { it.id }
    var building by remember { mutableStateOf(false) }
    var cardsOpen by rememberSaveable { mutableStateOf(false) }
    var logOpen by rememberSaveable { mutableStateOf(false) }
    // El panel de la derecha: con otras personas muestra el chat o las jugadas.
    var showsChat by rememberSaveable { mutableStateOf(chat != null) }
    val draft = rememberTextFieldState()
    var chosen by remember { mutableStateOf<BoardTarget?>(null) }
    // De quién es la pieza neutral que se está por poner, cuando puede ser de los dos.
    var neutral by remember { mutableStateOf<Int?>(null) }
    var panel by remember { mutableStateOf<Panel?>(null) }
    var detail by remember { mutableStateOf<Int?>(null) }
    val cameraState = rememberBoardCameraState()
    val sounds = LocalSounds.current
    val paused by rememberUpdatedState(isPaused)

    fun play(command: GameCommand) {
        if (match.isBusy || lesson != null && !lesson.allows(command)) return
        // La pantalla solo ofrece jugadas válidas; un rechazo es un toque que llegó tarde.
        if (match.play(command) == null) {
            sounds?.play(match.lastSounds)
            lesson?.played(command)
        }
        building = false
        chosen = null
        panel = null
    }

    // El robo: camina el ladrón, vuela la carta y queda un rato el aviso.
    var arrived by remember { mutableStateOf(match.theft?.id) }
    var flying by remember { mutableStateOf<Theft?>(null) }
    var theftNotice by remember { mutableStateOf<PlaceNotice?>(null) }
    val flight = remember { Animatable(0f) }
    LaunchedEffect(match) {
        snapshotFlow { match.theft }.filterNotNull().filter { it.id != arrived }.collect { theft ->
            delay(ROBBER_TIME.toLong())
            flight.snapTo(0f)
            flying = theft
            theftNotice = theft.notice()
            // Quien participó llega a ver qué carta es.
            if (theft.resource != null) delay(SHOW_CARD)
            flight.animateTo(1f, tween(listOf(theft.card).flightTime(), easing = LinearEasing))
            arrived = theft.id
            flying = null
            withTimeoutOrNull(NOTICE_TIME) { snapshotFlow { match.theft }.first { it?.id != arrived } }
            theftNotice = null
        }
    }

    // Lo demás que se mueve en la mesa: los dados, lo que se cobra y las cartas que van y vienen.
    var movesDone by remember { mutableStateOf(match.moves?.id) }
    var step by remember { mutableStateOf<TableStep?>(null) }
    // De qué jugada son los pasos que ya se vieron, y cuántos: cada ficha suma sus cartas cuando le llegan.
    var stepsDone by remember { mutableStateOf(0 to 0) }
    var cardNotice by remember { mutableStateOf<PlaceNotice?>(null) }
    // Cada paso tiene el suyo: así el que termina no se ve de nuevo en el principio.
    var stepProgress by remember { mutableStateOf(Animatable(0f)) }
    var rolled by remember { mutableStateOf(match.moves?.id) }
    var lit by remember { mutableStateOf(emptyList<Hex>()) }
    val pending = match.moves?.takeIf { it.id != movesDone }
    val arriving = pending?.let { if (it.id == stepsDone.first) it.after(stepsDone.second) else it }
    // Mientras ruedan los dados no se adelanta nada de lo que salió.
    val isRolling = pending != null && pending.id != rolled && pending.steps.any { it is TableStep.Roll }
    LaunchedEffect(match) {
        snapshotFlow { match.moves }.filterNotNull().filter { it.id != movesDone }.collect { moves ->
            for ((i, next) in moves.steps.withIndex()) {
                val progress = Animatable(0f)
                stepProgress = progress
                step = next
                val time = when (next) {
                    is TableStep.Roll -> ROLL_TIME
                    is TableStep.Light -> {
                        lit = next.hexes
                        LIGHT_TIME
                    }
                    is TableStep.Fly -> next.cards.flightTime()
                    is TableStep.Show -> {
                        val text = GameEvent.DevCardPlayed(next.player, next.card).describe(names, match.self, next.player)
                        cardNotice = text?.let { PlaceNotice(emptyList(), it.text) }
                        SHOW_TIME
                    }
                    is TableStep.Tell -> {
                        cardNotice = PlaceNotice(listOf(next.image), next.text)
                        NOTICE_TIME.toInt()
                    }
                }
                progress.animateTo(1f, tween(time, easing = LinearEasing))
                stepsDone = moves.id to i + 1
                // Si se repitió un número hay otra tirada más adelante.
                if (next === moves.steps.lastOrNull { it is TableStep.Roll }) rolled = moves.id
            }
            step = null
            lit = emptyList()
            cardNotice = null
            movesDone = moves.id
        }
    }

    // La Gran Ruta y el Gran Ejército: cuando ya se vio la jugada, brilla la ficha y queda un rato el aviso.
    var award by remember { mutableStateOf<Award?>(null) }
    LaunchedEffect(match) {
        // Un premio de antes de abrir la pantalla ya se festejó.
        val old = match.award?.id
        snapshotFlow { match.award }.filterNotNull().filter { it.id != old }.collect { taken ->
            delay(AWARD_WAIT)
            snapshotFlow { match.moves?.id == movesDone }.first { it }
            award = taken
            delay(NOTICE_TIME)
            award = null
        }
    }

    LaunchedEffect(view.stateVersion) {
        if (saved == null || match !is LocalMatch) return@LaunchedEffect
        val json = if (view.winner == null) match.toJson() else null
        withContext(NonCancellable + Dispatchers.IO) {
            if (json != null) {
                saved.save(json)
            } else {
                // Primero se anota: si se corta en el medio, no se pierde.
                match.result?.let(onFinish)
                saved.delete()
            }
        }
    }
    LaunchedEffect(view.stateVersion) {
        if (match !is LocalMatch) return@LaunchedEffect
        val command = withContext(Dispatchers.Default) { match.nextCommand() } ?: return@LaunchedEffect
        delay(if (view.tradeOffer != null) ANSWER_PAUSE else MOVE_PAUSE)
        // Que se vea el robo entero, y que lleguen todas las cartas, antes de seguir. En pausa la compu espera.
        snapshotFlow { !paused && lesson?.isReading != true && match.theft?.id == arrived && match.moves?.id == movesDone }.first { it }
        check(match.play(command) == null) { "La compu hizo una jugada inválida: $command" }
        sounds?.play(match.lastSounds)
        lesson?.played(command)
    }

    // Lo que llega del servidor se muestra de a una jugada, igual que las de la compu.
    if (match is OnlineMatch) LaunchedEffect(match) {
        var wasMine = match.view.activePlayer == me
        while (true) {
            val next = snapshotFlow { match.next }.filterNotNull().first()
            snapshotFlow { match.theft?.id == arrived && match.moves?.id == movesDone }.first { it }
            if (next.active != me) delay(if (match.view.tradeOffer != null) ANSWER_PAUSE else MOVE_PAUSE)
            match.showNext()
            sounds?.play(match.lastSounds)
            val isMine = match.view.activePlayer == me
            // Se le terminó el tiempo con algo abierto: ya no lo puede usar.
            if (wasMine && !isMine || next.events.any { it.event == GameEvent.TurnExpired(me) }) {
                building = false
                chosen = null
                if (panel != Panel.Leave) panel = null
            }
            wasMine = isMine
        }
    }
    var isSlow by remember { mutableStateOf(false) }
    LaunchedEffect(match.isBusy) {
        isSlow = false
        if (match.isBusy) delay(SLOW_TIME)
        isSlow = match.isBusy
    }

    // El texto del tutorial cambia recién cuando ya se vio la jugada.
    var shownStep by remember { mutableStateOf(lesson?.step) }
    val settled = match.theft?.id == arrived && pending == null
    LaunchedEffect(lesson?.step, settled) { if (settled) shownStep = lesson?.step }
    BackHandler {
        when {
            lesson != null && lesson.step == null -> onLeave()
            panel != null -> panel = null
            detail != null -> detail = null
            cardsOpen || logOpen -> { cardsOpen = false; logOpen = false }
            building || chosen != null -> { building = false; chosen = null }
            else -> panel = Panel.Leave
        }
    }

    var showEnd by remember { mutableStateOf(false) }
    LaunchedEffect(view.winner) {
        if (view.winner == null) return@LaunchedEffect
        delay(END_PAUSE)
        showEnd = true
    }

    // El globito dura un rato, sin frenar la partida.
    var bubble by remember { mutableStateOf<Said?>(null) }
    LaunchedEffect(match) {
        snapshotFlow { match.said }.filterNotNull().collect { said ->
            bubble = said
            delay(BUBBLE_MIN)
            // Si ya hay otra frase, le deja el lugar.
            withTimeoutOrNull(BUBBLE_REST) { snapshotFlow { match.said }.first { it != said } }
            bubble = null
        }
    }

    // Lo que dice una persona se ve en su esquina, salvo que ya se esté leyendo en el chat.
    var spoken by remember { mutableStateOf<Said?>(null) }
    val isChatOpen by rememberUpdatedState(chat != null && logOpen && showsChat)
    LaunchedEffect(chat) {
        val old = chat?.heard
        snapshotFlow { chat?.heard }.filterNotNull().filter { it != old }.collectLatest { message ->
            if (isChatOpen) return@collectLatest
            spoken = Said(0, message.seat, message.text)
            delay(SPOKEN_TIME)
            spoken = null
        }
    }
    LaunchedEffect(isChatOpen) { if (isChatOpen) spoken = null }

    val online = match as? OnlineMatch
    val vote = online?.pause?.vote
    val rest = online?.pause?.rest
    LaunchedEffect(online?.note) {
        if (online?.note == null) return@LaunchedEffect
        delay(NOTE_TIME)
        online.clearNote()
    }

    val asked = lesson?.step as? LessonStep.Do
    val pointer = remember { LessonPointer() }
    // En el tutorial, tocar el tablero donde no va: un aviso corto, y otra vez a la flecha.
    var missed by remember { mutableIntStateOf(0) }
    var missedNotice by remember { mutableStateOf<PlaceNotice?>(null) }
    LaunchedEffect(missed, asked) {
        missedNotice = null
        if (missed == 0 || asked == null) return@LaunchedEffect
        missedNotice = PlaceNotice(emptyList(), "Ahí no: tocá donde señala la flecha")
        delay(MISSED_TIME)
        missedNotice = null
        missed = 0
    }
    val spots = remember(view, building, isRolling, asked, match.isBusy) {
        if (isRolling || match.isBusy || isWatching) emptyList() else view.spots(building).filter { lesson == null || it == asked?.target }
    }
    val pieces = remember(view.buildings, view.roads, view.robber) { view.pieces() }
    val neutralOptions = remember(view, chosen) { chosen?.let(view::neutralsAt).orEmpty() }
    val pieceOwner = neutral?.takeIf { it in neutralOptions } ?: neutralOptions.firstOrNull()
    val preview = remember(pieces, chosen, pieceOwner) { chosen?.let { view.piecesWith(it, pieceOwner ?: me) } }
    val notice = remember(view, spots, chosen) { view.placeNotice(spots, chosen) }

    CompositionLocalProvider(LocalLessonPointer provides pointer.takeIf { lesson != null }) { Box(Modifier.fillMaxSize().background(Ui.Bar)) {
        Column(Modifier.fillMaxSize()) {
            val text = when {
                match.problem != null -> match.problem!!
                isSlow -> "Enviando la jugada…"
                isRolling -> "Tirando los dados"
                shownStep is LessonStep.Read -> "Leé y tocá “Seguir”"
                else -> prompt(view, names, building, chosen)
            }
            TopBar(match, text, isRolling, cameraState, onSettings, onPause = if (online == null || online.isByTurns || isWatching || view.winner != null) null else ({ panel = Panel.Pause }), onRecap = onRecap.takeIf { view.winner == null }) { panel = Panel.Leave }
            Box(Modifier.weight(1f).fillMaxWidth().clipToBounds()) {
                InteractiveBoard(
                    board = view.board,
                    pieces = pieces,
                    preview = preview,
                    spots = spots,
                    chosen = chosen,
                    cameraState = cameraState,
                    onChoose = {
                        if (it == null && chosen == null && asked != null && settled) missed++
                        chosen = it
                    },
                    modifier = Modifier.fillMaxSize(),
                    action = remember(step, lit) {
                        val progress = stepProgress
                        val roll = (step as? TableStep.Roll)?.roll
                        val isLight = step is TableStep.Light
                        if (roll == null && lit.isEmpty()) null
                        else BoardAction(roll, lit) { if (roll != null || isLight) progress.value else 1f }
                    },
                    isGuided = lesson != null,
                )
                if (lesson != null) {
                    val place = asked?.target
                    LaunchedEffect(place) {
                        // De cerca se ve bien de dónde a dónde va el ladrón. Lo demás podría haber quedado fuera de la pantalla.
                        if (place is BoardTarget.OnHex) cameraState.moveTo(cameraState.camera.zoomedAt((view.robber.center + place.center) * 0.5f))
                        else if (cameraState.camera.isClose) cameraState.showAll()
                    }
                    if (chosen == null && settled) spots.singleOrNull()?.let { spot ->
                        LessonArrow(spot, view.robber.takeIf { spot is BoardTarget.OnHex }, { cameraState.camera }) { chosen = spot }
                    }
                }
                val sign = missedNotice ?: online?.note?.let { PlaceNotice(emptyList(), it) } ?: award?.notice() ?: notice ?: theftNotice ?: cardNotice
                // Comparten el lugar para no tapar el tablero.
                if (view.isDuel) TokenBar(view, names, visible = sign == null, Modifier.align(Alignment.TopCenter))
                PlaceSign(sign, Modifier.align(Alignment.TopCenter))
                val insets = Modifier.windowInsetsPadding(WindowInsets.safeDrawing.symmetricHorizontal().only(WindowInsetsSides.Horizontal))
                if (lesson != null) shownStep?.let { LessonPanel(lesson, it, Modifier.align(Alignment.BottomEnd).then(insets)) }
                Seats(view, spoken ?: bubble.takeIf { lesson == null }, match.theft?.takeIf { it.id != arrived }, arriving, award, detail, { detail = it }, insets)
                flying?.let { theft -> FlyingCards(remember(theft) { listOf(theft.card) }, view, { cameraState.camera }, { flight.value }, insets) }
                val progress = stepProgress
                when (val current = step) {
                    is TableStep.Fly -> FlyingCards(current.cards, view, { cameraState.camera }, { progress.value }, insets)
                    is TableStep.Show -> ShownCard(current, view, { progress.value }, insets)
                    // Eso pasa en el tablero mismo o en el aviso de arriba.
                    is TableStep.Roll, is TableStep.Light, is TableStep.Tell, null -> Unit
                }
            }
            // Los botones que se van bajan y los nuevos suben.
            AnimatedContent(
                BarState(building, chosen),
                Modifier
                    .fillMaxWidth()
                    // Sin el teclado del chat, que se abre por encima.
                    .windowInsetsPadding(WindowInsets.systemBars.union(WindowInsets.displayCutout).symmetricHorizontal().only(WindowInsetsSides.Horizontal + WindowInsetsSides.Bottom))
                    .height(58.dp)
                    .clipToBounds(),
                transitionSpec = {
                    (slideInVertically(tween(220, delayMillis = 60)) { it } + fadeIn(tween(220, delayMillis = 60)))
                        .togetherWith(slideOutVertically(tween(160)) { it } + fadeOut(tween(160)))
                },
                label = "botones",
                contentKey = { it.kind },
            ) { shown ->
                // Mientras se van no hacen nada, aunque los toquen.
                val isCurrent = shown.kind == BarState(building, chosen).kind
                fun ifCurrent(action: () -> Unit): () -> Unit = { if (isCurrent) action() }
                Row(
                    Modifier.fillMaxSize().padding(horizontal = 12.dp),
                    horizontalArrangement = Arrangement.spacedBy(if (view.isDuel) 7.dp else 10.dp, Alignment.CenterHorizontally),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    val target = shown.chosen
                    when {
                        isWatching -> WatchingBar { panel = Panel.Leave }
                        target != null -> {
                            // Al confirmar, el lugar ya pasa a ofrecer otra cosa: que no cambie mientras se va.
                            val piece = remember(target) { view.pieceAt(target) }
                            if (shown.building) piece?.let { BuildCost(it, whyNot = null) }
                            // Lo mismo con de quién puede ser.
                            val owners = remember(target) { neutralOptions }
                            if (owners.size > 1) {
                                for (owner in owners) NeutralChoice(owner, owner == pieceOwner, ifCurrent { neutral = owner })
                            }
                            MainButton("Cancelar", ifCurrent { chosen = null }, primary = false)
                            MainButton(if (target is BoardTarget.OnHex) "Mover acá" else "Poner acá", ifCurrent {
                                val victims = view.victimsAt(target)
                                if (victims.size > 1) panel = Panel.Victim(target, victims)
                                else play(view.commandAt(target, victims.singleOrNull(), pieceOwner))
                            }, Modifier.next(lesson != null && isCurrent && panel == null))
                        }
                        shown.building -> {
                            for (piece in Piece.entries) BuildCost(piece, view.whyNot(piece))
                            MainButton("Cancelar", ifCurrent { building = false }, primary = false)
                        }
                        else -> Actions(match, isRolling || match.isBusy, { play(it) }, ifCurrent { building = true }, { panel = it }, lesson, isPointed = settled && panel == null)
                    }
                }
            }
        }
        // Los paneles ocupan todo el alto y se abren por encima, sin mover lo de abajo.
        // El detalle de un jugador ocupa el lugar de las pestañas.
        val showTabs = detail == null
        if (!isWatching) SidePanel(cardsOpen, showTabs, atStart = true, name = "tus cartas", { cardsOpen = !cardsOpen }, isPointed = (shownStep as? LessonStep.Read)?.showsCards == true && !cardsOpen && panel == null) {
            MyCards(view, view.shownHand(arriving)) { if (lesson == null) panel = Panel.Cards }
        }
        // En el tutorial ese lado es de la explicación.
        if (lesson == null) SidePanel(logOpen, showTabs, atStart = false, name = if (chat != null) "el chat" else "las jugadas", { logOpen = !logOpen }, unread = chat?.unread ?: 0) {
            if (chat == null) Label("Jugadas")
            else if (!isTyping()) Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                PanelTab("Chat", showsChat, Modifier.weight(1f)) { showsChat = true }
                PanelTab("Jugadas", !showsChat, Modifier.weight(1f)) { showsChat = false }
            }
            if (chat != null && showsChat) ChatPanel(chat, names, draft)
            else EventLog(match.log, Modifier.weight(1f))
        }

        val offer = view.tradeOffer
        val discard = (view.phase as? Phase.Discard)?.pending?.get(me)?.takeIf { !isRolling && !match.isBusy && !isWatching }
        when {
            lesson != null && lesson.step == null -> LessonEnd(onLeave)
            view.winner != null -> if (showEnd) GameOverDialog(match, names, news, onLeave, onRematch, rematchNote)
            match is OnlineMatch && match.isClosed -> GameDialog("La partida se cerró") {
                Body(if (match.pause?.hasLapsed == true) "Estuvo en pausa demasiado tiempo. No suma para nadie." else "No queda nadie jugando.")
                MainButton("Volver al inicio", onLeave)
            }
            online != null && rest != null -> BreakDialog(online, rest, names, onLeave)
            online != null && vote != null -> VoteDialog(online, vote, names)
            // Antes que lo que haya que contestar: explica por qué.
            online?.recap != null -> RecapDialog(
                online.recap.orEmpty(), names,
                action = when {
                    discard != null -> "Elegir qué descartar"
                    offer != null && view.activePlayer != me && offer.threads[me]?.waitingForActive == false -> "Ver la oferta"
                    view.activePlayer == me -> "¡A jugar!"
                    else -> "Entendido"
                },
                onClose = online::closeRecap,
            )
            discard != null -> DiscardDialog(match, names, discard, ::play)
            // Primero se ve llegar lo que se sacó.
            view.phase == Phase.ForcedTrade && view.activePlayer == me && !isWatching -> if (pending == null) GiveCardsDialog(match, names, ::play)
            offer != null && view.activePlayer != me -> offer.threads[me]?.let { thread ->
                if (!thread.waitingForActive && view.hand.covers(thread.terms.activeGets)) AnswerDialog(view, names, offer.id, me, thread, match.said, clock = { AnswerClock(match) }, play = ::play)
            }
            offer != null -> OwnOfferDialog(view, names, offer, ::play)
            else -> when (val open = panel) {
                null -> Unit
                Panel.Cards -> CardsDialog(view, { panel = null }, { panel = Panel.Card(it) }, ::play)
                Panel.Tokens -> TokensDialog(view, names, view.isMyTurn && !isRolling, { panel = null }, ::play)
                Panel.Trade ->
                    if (lesson == null) TradeDialog(view, names, { panel = null }, ::play)
                    else TradeDialog(view, names, { panel = null }, ::play, asked?.offer, lesson::allows)
                is Panel.Card -> CardDialog(view, open.card, { panel = Panel.Cards }, ::play)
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
                Panel.Leave -> if (isWatching) GameDialog("¿Dejar de mirar?", onDismiss = { panel = null }) {
                    Body("Si salís, no vas a poder volver a esta partida.")
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        MainButton("Seguir mirando", { panel = null })
                        MainButton("Salir", onLeave, primary = false)
                    }
                } else GameDialog(if (lesson == null) "¿Salir de la partida?" else "¿Salir del tutorial?", onDismiss = { panel = null }) {
                    Body(if (match is OnlineMatch) "Podés volver, pero el reloj sigue: si se te vencen ${Rules.MAX_MISSED_TURNS} turnos seguidos, sigue la compu." else if (lesson == null) "Queda guardada y la podés seguir después." else "Lo podés empezar de nuevo cuando quieras.")
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        MainButton(if (lesson == null) "Seguir jugando" else "Seguir", { panel = null })
                        MainButton("Salir", onLeave, primary = false)
                        if (match is OnlineMatch) MainButton("Abandonar", { panel = Panel.Abandon }, color = Ui.Red)
                    }
                }
                Panel.Pause -> AskPauseDialog(
                    onAsk = {
                        panel = null
                        online?.pause(PauseAction.ASK)
                    },
                    onDismiss = { panel = null },
                )
                Panel.Abandon -> GameDialog("¿Abandonar la partida?", onDismiss = { panel = null }, border = Ui.Red) {
                    Body("La compu juega en tu lugar hasta el final, y no podés volver a jugarla.")
                    Body("Podés quedarte mirando, sin ver las cartas de nadie.")
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        MainButton("Seguir jugando", { panel = null })
                        MainButton("Abandonar", {
                            panel = null
                            building = false
                            chosen = null
                            (match as OnlineMatch).abandon()
                        }, color = Ui.Red)
                    }
                }
            }
        }
        if (lesson != null) LessonPointers(pointer)
    } }
}

/** Qué se espera ahora, en una línea. */
private fun prompt(view: PlayerGameView, names: List<String>, building: Boolean, chosen: BoardTarget?): String {
    val phase = view.phase
    val active = names[view.activePlayer]
    if (phase is Phase.Discard) return "Salió un 7: descartando"
    if (view.activePlayer != view.player || view.isWatching) {
        return when (phase) {
            is Phase.SetupSettlement, is Phase.SetupRoad -> "$active está eligiendo dónde empezar"
            Phase.MoveRobber -> "$active mueve al ladrón"
            else -> "Juega $active"
        }
    }
    if (chosen != null) return if (chosen is BoardTarget.OnHex) "Tocá “Mover acá” para confirmar" else "Tocá “Poner acá” para confirmar"
    return when (phase) {
        is Phase.SetupSettlement ->
            if (phase.step < names.size) "Tocá dónde va tu primer poblado" else "Tocá dónde va tu segundo poblado"
        is Phase.SetupRoad -> "Tocá dónde va el camino"
        is Phase.RoadBuilding -> if (phase.remaining == 1) "Poné un camino gratis" else "Poné ${phase.remaining} caminos gratis"
        Phase.MoveRobber -> "Tocá a dónde va el ladrón"
        is Phase.PlaceNeutral ->
            if (phase.piece == NeutralPiece.ROAD) "Tocá dónde va el camino de un neutral" else "Tocá dónde va el poblado de un neutral"
        Phase.ForcedTrade -> "Elegí 2 cartas para darle a ${names[1 - view.player]}"
        else -> when {
            building -> if (Piece.entries.any { view.whyNot(it) == null }) "Tocá dónde construir" else "Todavía no podés construir"
            view.hasRolled -> "Es tu turno"
            view.firstRoll != null -> "Sacaste ${view.firstRoll}: tirá los dados otra vez"
            view.isDuel -> "Es tu turno: tirá los dados, van dos tiradas"
            else -> "Es tu turno: tirá los dados"
        }
    }
}

/** Quién juega, qué se espera y los botones que no son jugadas. */
@Composable
private fun TopBar(match: Match, text: String, isRolling: Boolean, cameraState: BoardCameraState, onSettings: () -> Unit, onPause: (() -> Unit)?, onRecap: (() -> Unit)?, onLeave: () -> Unit) {
    val view = match.view
    Row(
        Modifier
            .fillMaxWidth()
            .windowInsetsPadding(WindowInsets.safeDrawing.symmetricHorizontal().only(WindowInsetsSides.Horizontal + WindowInsetsSides.Top))
            .padding(horizontal = 10.dp)
            .height(50.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        IconButton(R.drawable.icono_izquierda, "Salir de la partida", onLeave)
        Row(
            Modifier.height(38.dp).border(1.dp, Ui.Accent.copy(alpha = 0.5f), Ui.Shape).padding(horizontal = 10.dp),
            horizontalArrangement = Arrangement.spacedBy(7.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Label("Turno")
            PlayerBadge(view.activePlayer, 20.dp)
            Text(view.players[view.activePlayer].id, color = Color.White, fontWeight = FontWeight.Black, fontSize = 14.sp)
            TurnClock(match)
        }
        Text(
            text,
            Modifier.weight(1f).semantics { liveRegion = LiveRegionMode.Polite },
            color = Color.White, fontWeight = FontWeight.Bold, fontSize = 15.sp, maxLines = 1, overflow = TextOverflow.Ellipsis,
        )
        // Los que están rodando se ven recién al llegar.
        val rolls = if (isRolling) match.rolls.dropLast(1) else match.rolls
        AnimatedVisibility(
            rolls.isNotEmpty(),
            enter = fadeIn(tween(120)) + scaleIn(spring(Spring.DampingRatioMediumBouncy, Spring.StiffnessMedium), initialScale = 0.5f),
            exit = ExitTransition.None,
        ) {
            Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                for (roll in rolls) {
                    Row(horizontalArrangement = Arrangement.spacedBy(if (view.isDuel) 4.dp else 8.dp)) {
                        Die(roll.first, 28.dp, DICE_COLORS[0])
                        Die(roll.second, 28.dp, DICE_COLORS[1])
                    }
                }
            }
        }
        if (cameraState.camera.isClose) IconButton(R.drawable.icono_alejar, "Alejar y ver todo", cameraState::showAll)
        else IconButton(R.drawable.icono_zoom, "Acercar", cameraState::zoomIn)
        if (onPause != null) IconButton(R.drawable.icono_pausa, "Pedir una pausa", onPause)
        if (onRecap != null) IconButton(R.drawable.icono_resumen, "Resumen desde tu último turno", onRecap)
        RulesButton()
        IconButton(R.drawable.icono_ajustes, "Configuración", onSettings)
        SoundButton()
    }
}

/** En lugar de los botones, para quien ya no juega. */
@Composable
private fun RowScope.WatchingBar(onLeave: () -> Unit) {
    Body("Estás mirando: la compu juega en tu lugar")
    MainButton("Dejar de mirar", onLeave, primary = false)
}

private val PlayerGameView.isMyTurn: Boolean
    get() = activePlayer == player && phase == Phase.Turn && tradeOffer == null

/** Las jugadas del turno. Las que ahora no se pueden hacer quedan apagadas. */
@Composable
private fun RowScope.Actions(
    match: Match,
    isRolling: Boolean,
    play: (GameCommand) -> Unit,
    onBuild: () -> Unit,
    open: (Panel) -> Unit,
    lesson: Lesson?,
    isPointed: Boolean,
) {
    val view = match.view
    val me = view.player
    val myTurn = view.isMyTurn
    val canAct = myTurn && view.hasRolled && !isRolling
    val canBuild = canAct && Piece.entries.any { view.whyNot(it) == null }
    val size = Modifier.weight(1f).widthIn(max = 142.dp)
    // En el tutorial anda solo el botón que pide el paso, y brilla.
    val asked = (lesson?.step as? LessonStep.Do)?.button
    fun isOn(button: LessonButton) = lesson == null || button == asked
    @Composable
    fun sizeOf(button: LessonButton, enabled: Boolean) = if (enabled && button == asked) size.glowing("Es lo que sigue").pointed(isPointed) else size
    val canRoll = myTurn && !view.hasRolled && !isRolling && isOn(LessonButton.ROLL)
    // De a dos hay un botón más: lo que salió se ve solo en los dados de arriba.
    val roll = match.rolls.lastOrNull()?.takeIf { view.hasRolled && !isRolling && !view.isDuel }?.sum?.toString()
    MainButton("Tirar", { play(GameCommand.RollDice(me)) }, sizeOf(LessonButton.ROLL, canRoll), canRoll, icon = R.drawable.icono_dados, badge = roll)
    val buildSize = if (canBuild && isOn(LessonButton.BUILD)) size.glowing("Te alcanza para construir").pointed(isPointed && asked == LessonButton.BUILD) else size
    MainButton("Construir", onBuild, buildSize, canAct && isOn(LessonButton.BUILD), color = Ui.Green, icon = R.drawable.icono_construir)
    MainButton("Comerciar", { open(Panel.Trade) }, sizeOf(LessonButton.TRADE, canAct), canAct && isOn(LessonButton.TRADE), color = Ui.Blue, icon = R.drawable.icono_comerciar)
    val cards = view.devCards.size + view.newDevCards.size
    // El nombre más largo, y con número.
    val wide = Modifier.weight(1.3f).widthIn(max = 170.dp)
    MainButton("Desarrollo", { open(Panel.Cards) }, wide, lesson == null, color = Ui.Purple, icon = R.drawable.icono_desarrollo, badge = "$cards".takeIf { cards > 0 })
    if (view.isDuel) {
        val tokens = view.players[me].tokens
        MainButton("Fichas", { open(Panel.Tokens) }, size, color = Ui.Orange, icon = R.drawable.icono_fichas, badge = "$tokens")
    }
    MainButton("Terminar", { play(GameCommand.EndTurn(me)) }, sizeOf(LessonButton.END, canAct), canAct && isOn(LessonButton.END), color = Ui.Red, icon = R.drawable.icono_terminar)
}

/** Las fichas de comercio de cada uno y las que quedan. Se corre mientras hay un cartelito. No recibe toques. */
@Composable
private fun TokenBar(view: PlayerGameView, names: List<String>, visible: Boolean, modifier: Modifier) {
    AnimatedVisibility(visible, modifier, enter = fadeIn(tween(220, delayMillis = 120)), exit = fadeOut(tween(120))) {
        Row(
            Modifier
                .padding(top = 6.dp)
                .background(Ui.Panel, Ui.Shape)
                .border(1.dp, Ui.Line, Ui.Shape)
                .padding(horizontal = 12.dp, vertical = 5.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(R.drawable.icono_fichas, 16.dp, Ui.Accent, "Fichas de comercio")
            for ((player, _) in corners(view.players.size, view.player)) TokenCount(names[player], view.players[player].tokens)
            TokenCount("Quedan", Rules.TOKENS - view.players.sumOf { it.tokens }, Ui.Faded)
        }
    }
}

@Composable
private fun TokenCount(label: String, count: Int, color: Color = Color.White) {
    Row(horizontalArrangement = Arrangement.spacedBy(5.dp)) {
        Text(label, color = color, fontSize = 13.sp, lineHeight = 17.sp, maxLines = 1)
        Text("$count", color = color, fontWeight = FontWeight.Black, fontSize = 13.sp, lineHeight = 17.sp)
    }
}

/** Para elegir de cuál de los dos neutrales es la pieza, por su color y su símbolo. */
@Composable
private fun NeutralChoice(owner: Int, selected: Boolean, onClick: () -> Unit) {
    Row(
        Modifier
            .height(46.dp)
            .clip(Ui.Shape)
            .background(Ui.PanelLight)
            .border(if (selected) 3.dp else 1.dp, if (selected) Ui.Accent else Ui.Line, Ui.Shape)
            .selectable(selected, onClick = withClick(onClick))
            .padding(horizontal = 12.dp),
        horizontalArrangement = Arrangement.spacedBy(7.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        PlayerBadge(owner, 22.dp)
        Text("Neutral", color = Color.White, fontWeight = FontWeight.Black, fontSize = 15.sp)
    }
}

/** El cartelito de arriba: qué pieza toca colocar, el último robo, la carta que se jugó o un premio. No recibe toques. */
@Composable
private fun PlaceSign(notice: PlaceNotice?, modifier: Modifier) {
    // Mientras se va, sigue mostrando lo último.
    var last by remember { mutableStateOf(notice) }
    if (notice != null) last = notice
    AnimatedVisibility(
        notice != null,
        modifier,
        enter = slideInVertically(tween(220)) { -it } + fadeIn(tween(220)),
        exit = slideOutVertically(tween(180)) { -it } + fadeOut(tween(180)),
    ) {
        val shown = last ?: return@AnimatedVisibility
        Row(
            Modifier
                .padding(top = 6.dp)
                .background(Ui.Panel, Ui.Shape)
                .border(1.dp, Ui.Accent, Ui.Shape)
                .padding(start = 8.dp, end = 12.dp, top = 3.dp, bottom = 3.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            for (image in shown.images) Image(painterResource(image), null, Modifier.size(32.dp))
            Text(
                shown.text, Modifier.semantics { liveRegion = LiveRegionMode.Polite },
                color = Color.White, fontWeight = FontWeight.Black, fontSize = 14.sp, maxLines = 1,
            )
        }
    }
}

/** Lo que cuesta [piece], y por qué no se puede si no se puede. */
@Composable
private fun BuildCost(piece: Piece, whyNot: String?) {
    Row(
        Modifier.height(48.dp).background(Ui.PanelLight, Ui.Shape).alpha(if (whyNot == null) 1f else 0.6f).padding(horizontal = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Image(painterResource(piece.image), null, Modifier.size(34.dp))
        Column {
            Text(
                if (whyNot == null) piece.label else "${piece.label}: ${whyNot.lowercase()}",
                color = Color.White, fontWeight = FontWeight.Bold, fontSize = 12.sp, lineHeight = 15.sp, maxLines = 1,
            )
            CardsRow(piece.cost, 18.dp)
        }
    }
}

/** Un panel al costado, con la pestaña que lo muestra y lo esconde pegada al borde. */
@Composable
private fun BoxScope.SidePanel(
    open: Boolean,
    showTab: Boolean,
    atStart: Boolean,
    name: String,
    onToggle: () -> Unit,
    isPointed: Boolean = false,
    unread: Int = 0,
    content: @Composable ColumnScope.() -> Unit,
) {
    Row(
        Modifier.align(if (atStart) Alignment.CenterStart else Alignment.CenterEnd).fillMaxHeight(),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (!atStart) SlidingTab(open || showTab, open, atStart, name, onToggle, unread = unread)
        AnimatedVisibility(
            open,
            enter = expandHorizontally(expandFrom = if (atStart) Alignment.End else Alignment.Start),
            exit = shrinkHorizontally(shrinkTowards = if (atStart) Alignment.End else Alignment.Start),
        ) { Drawer(if (atStart) WindowInsetsSides.Start else WindowInsetsSides.End, content) }
        if (atStart) SlidingTab(open || showTab, open, atStart, name, onToggle, Modifier.pointed(isPointed, fromSide = true))
    }
}

@Composable
private fun Drawer(side: WindowInsetsSides, content: @Composable ColumnScope.() -> Unit) {
    Column(
        Modifier
            .fillMaxHeight()
            .background(Ui.Panel)
            // Lo que se toca en el panel no llega a lo que tapa.
            .clickable(remember { MutableInteractionSource() }, indication = null) {}
            .windowInsetsPadding(WindowInsets.safeDrawing.symmetricHorizontal().only(side + WindowInsetsSides.Vertical))
            .width(256.dp)
            .padding(horizontal = 10.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(7.dp),
        content = content,
    )
}

/** La pestaña, que entra y sale deslizándose por el borde de la pantalla. */
@Composable
private fun SlidingTab(visible: Boolean, open: Boolean, atStart: Boolean, name: String, onToggle: () -> Unit, modifier: Modifier = Modifier, unread: Int = 0) {
    val side = if (atStart) -1 else 1
    AnimatedVisibility(
        visible,
        enter = slideInHorizontally(tween(220)) { it * side } + fadeIn(tween(220)),
        exit = slideOutHorizontally(tween(180)) { it * side } + fadeOut(tween(180)),
    ) { DrawerTab(open, atStart, name, onToggle, modifier, unread) }
}

/** La pestaña que muestra y esconde un panel. */
@Composable
private fun DrawerTab(open: Boolean, atStart: Boolean, name: String, onToggle: () -> Unit, modifier: Modifier, unread: Int) {
    // Con el panel escondido, que no quede debajo de la cámara del celular.
    val insets = WindowInsets.safeDrawing.symmetricHorizontal().only(if (atStart) WindowInsetsSides.Start else WindowInsetsSides.End)
    Box(
        modifier
            .clip(
                if (atStart) RoundedCornerShape(topEnd = 12.dp, bottomEnd = 12.dp)
                else RoundedCornerShape(topStart = 12.dp, bottomStart = 12.dp),
            )
            .background(Ui.Panel)
            .clickable(onClick = withClick(onToggle))
            .then(if (open) Modifier else Modifier.windowInsetsPadding(insets))
            .size(32.dp, 72.dp),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            if (open == atStart) R.drawable.icono_izquierda else R.drawable.icono_derecha,
            20.dp, Ui.Accent, if (open) "Esconder $name" else "Mostrar $name",
        )
        if (unread > 0 && !open) {
            val label = if (unread == 1) "1 mensaje sin leer" else "$unread mensajes sin leer"
            CountBadge(unread, Modifier.align(Alignment.TopCenter).padding(top = 3.dp).clearAndSetSemantics { contentDescription = label })
        }
    }
}

/** Qué se ve en un panel que muestra más de una cosa. */
@Composable
private fun PanelTab(text: String, selected: Boolean, modifier: Modifier, onClick: () -> Unit) {
    Box(
        modifier
            .height(30.dp)
            .clip(Ui.Shape)
            .background(if (selected) Ui.Accent else Ui.PanelLight)
            .selectable(selected, onClick = withClick(onClick)),
        contentAlignment = Alignment.Center,
    ) { Text(text, color = if (selected) Ui.Ink else Color.White, fontWeight = FontWeight.Black, fontSize = 13.sp, maxLines = 1) }
}

@Composable
private fun ColumnScope.MyCards(view: PlayerGameView, hand: ResourceCounts, onDevCards: () -> Unit) {
    val devCards = view.devCards.size + view.newDevCards.size
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
        Label("Mis cartas")
        Text("${hand.total}", color = Ui.Accent, fontWeight = FontWeight.Black, fontSize = 13.sp, lineHeight = 15.sp)
    }
    for (row in Resource.entries.chunked(2)) {
        Row(Modifier.weight(1f), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            for (resource in row) {
                val count = hand[resource]
                HandCard(count, "$count ${resource.label}", resource.color) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Image(painterResource(resource.image), null, Modifier.weight(1f, fill = false).size(62.dp))
                        Text(
                            resource.label.replaceFirstChar(Char::uppercase),
                            color = Color.White, fontWeight = FontWeight.Bold, fontSize = 14.sp, lineHeight = 17.sp,
                        )
                    }
                }
            }
            if (row.size < 2) {
                HandCard(devCards, "$devCards cartas de desarrollo", Color(0xFF3B0764), onDevCards) {
                    Image(
                        painterResource(R.drawable.carta_desarrollo_dorso), null,
                        Modifier.fillMaxSize(), contentScale = ContentScale.Crop,
                    )
                }
            }
        }
    }
}

@Composable
private fun RowScope.HandCard(
    count: Int,
    description: String,
    color: Color,
    onClick: (() -> Unit)? = null,
    content: @Composable () -> Unit,
) {
    val shape = RoundedCornerShape(10.dp)
    Box(Modifier.weight(1f).fillMaxHeight().liftOnPress().alpha(if (count == 0) 0.45f else 1f)) {
        Box(
            Modifier
                .fillMaxSize()
                .padding(top = 4.dp, end = 4.dp)
                .clip(shape)
                .background(color)
                .border(1.5.dp, Color(0xE6FEF3C7), shape)
                .then(if (onClick != null) Modifier.clickable(onClick = withClick(onClick)) else Modifier)
                .clearAndSetSemantics { contentDescription = description },
            contentAlignment = Alignment.Center,
        ) { content() }
        CountBadge(count, Modifier.align(Alignment.TopEnd).clearAndSetSemantics {})
    }
}

/** Las últimas jugadas que entran, con la más nueva abajo. */
@Composable
private fun EventLog(log: List<LogLine>, modifier: Modifier) {
    Box(modifier.fillMaxWidth().clipToBounds()) {
        if (log.isEmpty()) Body("Acá vas viendo lo que hace cada uno.", Ui.Faded)
        Column(
            Modifier.wrapContentHeight(Alignment.Bottom, unbounded = true).fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            for (line in log.takeLast(SHOWN_LOG)) {
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    if (line.player != null) PlayerBadge(line.player, 14.dp, Modifier.padding(top = 2.dp))
                    Text(line.text, color = Color.White, fontSize = 13.sp, lineHeight = 17.sp)
                }
            }
        }
    }
}
