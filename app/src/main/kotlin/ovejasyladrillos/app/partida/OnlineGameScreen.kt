package ovejasyladrillos.app.partida

import android.content.Context
import android.os.SystemClock
import android.util.Log
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import ovejasyladrillos.app.cuenta.ServerClock
import ovejasyladrillos.app.perfil.News
import ovejasyladrillos.app.sala.PresenceFeed
import ovejasyladrillos.app.sala.away
import ovejasyladrillos.core.ChatRequest
import ovejasyladrillos.core.FinishedGame
import ovejasyladrillos.core.PauseAction
import ovejasyladrillos.core.PauseResult
import ovejasyladrillos.core.PlayRequest
import ovejasyladrillos.core.PlayResult

private const val OPEN_RETRY = 1_500L
private const val LATE = 5_000L
private const val LATE_RETRY = 10_000L
private const val RESUME_RETRY = 3_000L
private const val RECAP_LIMIT = 6_000L

/** Después de este rato afuera, una por turnos se abre de nuevo, con el resumen, en lugar de mostrar cada jugada. */
private const val LONG_BREAK = 60_000L

/** Abre la partida [id] y la va siguiendo. [onMissing] pide que se termine de crear, si se cortó en el medio. */
@Composable
internal fun OnlineGameScreen(
    id: String,
    uid: String,
    feed: GameFeed,
    presence: PresenceFeed?,
    clock: ServerClock,
    send: suspend (PlayRequest) -> PlayResult,
    quit: suspend () -> PlayResult,
    say: suspend (ChatRequest) -> Boolean,
    pause: suspend (PauseAction) -> PauseResult,
    onMissing: suspend () -> Unit,
    /** Quién propone la revancha, o por qué no se pudo. */
    rematchNote: String?,
    onRematch: () -> Unit,
    /** Anota la partida terminada. Escribe en el celular: hay que llamarlo fuera del hilo de la pantalla. */
    onFinish: (FinishedGame) -> Unit,
    news: News?,
    isPaused: Boolean,
    onSettings: () -> Unit,
    /** [isOver] dice si ya no tiene nada que hacer ahí: no va a volver a entrar. */
    onLeave: (isOver: Boolean) -> Unit,
) {
    val scope = rememberCoroutineScope()
    val currentSend by rememberUpdatedState(send)
    val currentSay by rememberUpdatedState(say)
    val currentQuit by rememberUpdatedState(quit)
    val currentPause by rememberUpdatedState(pause)
    var match by remember { mutableStateOf<OnlineMatch?>(null) }
    var failed by remember { mutableStateOf(false) }
    val context = LocalContext.current
    val seen = remember(uid) { SeenGames(context.getSharedPreferences("vistas", Context.MODE_PRIVATE), uid) }

    /** Si no se puede traer, se juega igual. */
    suspend fun recall(match: OnlineMatch) {
        try {
            withTimeoutOrNull(RECAP_LIMIT) { match.recall(loadPast(match.view) { until, count -> feed.past(uid, id, until, count) }) }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.w("Partida", "No se pudo armar el resumen", e)
        }
    }
    LaunchedEffect(match == null) {
        while (match == null) {
            try {
                val table = feed.table(uid, id)
                failed = false
                if (table == null) onMissing() else {
                    val opened = OnlineMatch(id, table, scope, clock::time, { currentQuit() }, { currentPause(it) }) { currentSend(it) }
                    if (table.isByTurns && opened.view.winner == null && !opened.view.isWatching && seen.isNew(id, opened.version)) {
                        recall(opened)
                        if (opened.recap?.isEmpty() == true) opened.closeRecap()
                    }
                    match = opened
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.w("Partida", "No se pudo abrir", e)
                failed = true
            }
            if (match == null) delay(OPEN_RETRY)
        }
    }
    val open = match
    if (open == null) {
        BackHandler { onLeave(false) }
        Column(
            Modifier.fillMaxSize().background(Ui.Bar).hexagons(),
            verticalArrangement = Arrangement.spacedBy(12.dp, Alignment.CenterVertically),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Body(if (failed) "No se pudo conectar. Probando de nuevo…" else "Abriendo la partida…")
            MainButton("Volver al inicio", { onLeave(false) }, primary = false)
        }
        return
    }
    val lifecycle = LocalLifecycleOwner.current
    LaunchedEffect(open, open.view.stateVersion, open.recap) {
        if (open.isByTurns && open.recap == null) if (open.view.winner == null) seen.save(id, open.view.stateVersion) else seen.forget(id)
    }
    if (open.isByTurns) {
        var leftAt by remember(open) { mutableStateOf<Long?>(null) }
        LifecycleEventEffect(Lifecycle.Event.ON_STOP) { leftAt = SystemClock.elapsedRealtime() }
        LifecycleEventEffect(Lifecycle.Event.ON_START) {
            if (leftAt?.let { SystemClock.elapsedRealtime() - it > LONG_BREAK } == true) match = null
        }
    }
    // Al volver a la app sigue desde donde había quedado, sin saltearse nada.
    LaunchedEffect(open) {
        lifecycle.repeatOnLifecycle(Lifecycle.State.STARTED) { feed.changes(uid, id, open.version).collect(open::receive) }
    }
    val chat = remember(open) { GameChat(open.human, scope) { currentSay(it) } }
    LaunchedEffect(chat) {
        lifecycle.repeatOnLifecycle(Lifecycle.State.STARTED) { feed.chat(uid, id).collect(chat::receive) }
    }
    LaunchedEffect(open) {
        lifecycle.repeatOnLifecycle(Lifecycle.State.STARTED) { feed.pause(uid, id).collect(open::receive) }
    }
    // Un plazo que pasó hace rato sin novedades: puede que el servidor lo haya corrido.
    LaunchedEffect(open, open.clock) {
        val ends = listOfNotNull(open.clock.turnEndsAt, open.clock.answerBy).minOrNull() ?: return@LaunchedEffect
        lifecycle.repeatOnLifecycle(Lifecycle.State.STARTED) {
            delay(ends - open.time() + LATE)
            while (true) {
                try {
                    feed.table(uid, id)?.let(open::refresh)
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    Log.w("Partida", "No se pudo mirar el reloj", e)
                }
                delay(LATE_RETRY)
            }
        }
    }
    LaunchedEffect(open, open.view.winner) {
        open.result?.let { withContext(NonCancellable + Dispatchers.IO) { onFinish(it) } }
    }
    // Mira el nombre de la sala: en la vista propia es "Vos".
    val me = open.seats[open.human].name
    val others = remember(open) { open.seats.filter { !it.isBot && it.name != me }.map { it.name } }
    // Por turnos lo normal es que no estén.
    val awayNames = presence.away(id, me, others, clock).takeUnless { open.isByTurns }.orEmpty()
    val away = open.view.players.indices.filterTo(mutableSetOf()) {
        !open.seats[it].isBot && open.seats[it].name in awayNames && !open.view.players[it].isReplaced
    }
    // El último pudo entrar antes de que el servidor viera a los demás conectados: uno solo vuelve a pedirlo.
    val arrived = open.pause?.rest?.arrived.orEmpty()
    val needed = open.view.players.indices.filter { !open.seats[it].isBot && !open.view.players[it].isReplaced }
    val isReady = open.pause?.rest != null && away.isEmpty() && arrived.containsAll(needed) && needed.firstOrNull() == open.human
    LaunchedEffect(open, isReady) {
        while (isReady) {
            delay(RESUME_RETRY)
            open.pause(PauseAction.RESUME, quietly = true)
        }
    }
    CompositionLocalProvider(LocalAway provides away) { GameScreen(
        match = open,
        saved = null,
        isPaused = isPaused,
        onSettings = onSettings,
        onLeave = { onLeave(open.view.winner != null || open.view.isWatching || open.isClosed) },
        news = news,
        onRematch = onRematch,
        rematchNote = rematchNote,
        chat = chat,
        onRecap = if (open.isByTurns && !open.view.isDuel && !open.view.isWatching) ({ scope.launch { recall(open) } }) else null,
    ) }
}
