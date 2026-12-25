package ovejasyladrillos.app

import android.Manifest
import android.os.Build
import android.util.Log
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import ovejasyladrillos.app.ajustes.Settings
import ovejasyladrillos.app.ajustes.SettingsScreen
import ovejasyladrillos.app.amigos.Friends
import ovejasyladrillos.app.amigos.FriendsApi
import ovejasyladrillos.app.amigos.FriendsScreen
import ovejasyladrillos.app.avisos.Devices
import ovejasyladrillos.app.avisos.Watching
import ovejasyladrillos.app.avisos.canNotify
import ovejasyladrillos.app.cuenta.ProgressApi
import ovejasyladrillos.app.cuenta.GoogleButton
import ovejasyladrillos.app.cuenta.LoginScreen
import ovejasyladrillos.app.cuenta.ServerClock
import ovejasyladrillos.app.cuenta.Session
import ovejasyladrillos.app.cuenta.UsernameDialog
import ovejasyladrillos.app.enlace.AppLink
import ovejasyladrillos.app.enlace.LinkDialog
import ovejasyladrillos.app.partida.GameScreen
import ovejasyladrillos.app.partida.HomeBar
import ovejasyladrillos.app.partida.HomeScreen
import ovejasyladrillos.app.partida.LocalSounds
import ovejasyladrillos.app.partida.LocalMatch
import ovejasyladrillos.app.partida.NewGameScreen
import ovejasyladrillos.app.partida.OnlineGameScreen
import ovejasyladrillos.app.partida.PlayApi
import ovejasyladrillos.app.partida.ResumeDialog
import ovejasyladrillos.app.partida.SavedMatch
import ovejasyladrillos.app.partida.ScreenBar
import ovejasyladrillos.app.partida.Sounds
import ovejasyladrillos.app.partida.TwoMatches
import ovejasyladrillos.app.partida.TwoMatchesDialog
import ovejasyladrillos.app.perfil.AccountHistory
import ovejasyladrillos.app.perfil.Profile
import ovejasyladrillos.app.perfil.ProfileScreen
import ovejasyladrillos.app.perfil.SavedHistory
import ovejasyladrillos.app.perfil.newsFrom
import ovejasyladrillos.app.reglamento.LocalOpenRules
import ovejasyladrillos.app.reglamento.RulebookScreen
import ovejasyladrillos.app.sala.FirestoreFeed
import ovejasyladrillos.app.sala.InvitationDialog
import ovejasyladrillos.app.sala.Lobbies
import ovejasyladrillos.app.sala.LobbyApi
import ovejasyladrillos.app.sala.LobbyScreen
import ovejasyladrillos.app.sala.OpenGame
import ovejasyladrillos.app.sala.PresenceFeed
import ovejasyladrillos.app.tutorial.Lesson
import ovejasyladrillos.app.version.OnlineGate
import ovejasyladrillos.app.version.OutdatedDialog
import ovejasyladrillos.app.version.Update
import ovejasyladrillos.core.Bot
import ovejasyladrillos.core.GameConfig
import ovejasyladrillos.core.LobbyAction
import ovejasyladrillos.core.LobbyView
import ovejasyladrillos.core.NewLobby
import ovejasyladrillos.core.PauseAction
import ovejasyladrillos.core.PlayerLook
import ovejasyladrillos.core.PlayerProgress

@Composable
fun App(settings: Settings, profile: Profile, session: Session, progressApi: ProgressApi, friendsApi: FriendsApi, lobbyApi: LobbyApi, playApi: PlayApi, feed: FirestoreFeed?, presence: PresenceFeed?, clock: ServerClock, gate: OnlineGate, devices: Devices, link: AppLink?, onLinkDone: () -> Unit) {
    val context = LocalContext.current
    val folder = context.filesDir
    val scope = rememberCoroutineScope()
    val sounds = remember { Sounds(context.applicationContext, settings, scope) }
    DisposableEffect(sounds) { onDispose(sounds::release) }
    val history = remember { SavedHistory(folder) }
    var pending by remember { mutableStateOf<LocalMatch?>(null) }
    var playing by remember { mutableStateOf<LocalMatch?>(null) }
    LaunchedEffect(Unit) { withContext(Dispatchers.IO) { history.load() } }

    var update by remember { mutableStateOf<Update?>(null) }
    // Sigue acá aunque se cierre el aviso: hace falta para jugar online.
    var newest by remember { mutableStateOf<Update?>(null) }
    LaunchedEffect(Unit) {
        val latest = withContext(Dispatchers.IO) { Update.find(BuildConfig.LATEST_URL, BuildConfig.VERSION_CODE) }
        update = latest
        gate.check(latest)
        newest = latest
    }

    var rulesOpen by rememberSaveable { mutableStateOf(false) }

    var settingsOpen by rememberSaveable { mutableStateOf(false) }
    var profileOpen by rememberSaveable { mutableStateOf(false) }
    var friendsOpen by rememberSaveable { mutableStateOf(false) }
    // Una lista nueva por cada vez que se entra. Se trae al abrir la app o volver a ella, para avisar si hay solicitudes.
    val hasAccount = session.status is Session.Status.Player
    val friends = remember(hasAccount) { if (hasAccount) Friends(friendsApi, session::token) else null }
    LaunchedEffect(friends) { friends?.load() }
    LifecycleEventEffect(Lifecycle.Event.ON_START) { scope.launch { friends?.load() } }
    val lobbies = remember(hasAccount) { if (hasAccount && feed != null) Lobbies(lobbyApi, feed, clock::time, canStart = gate::allows, token = session::token) else null }
    val lifecycle = LocalLifecycleOwner.current
    LaunchedEffect(lobbies) {
        val uid = session.uid
        // Solo mientras la app está a la vista.
        if (lobbies != null && uid != null) lifecycle.repeatOnLifecycle(Lifecycle.State.STARTED) { lobbies.listen(uid) }
    }
    // El progreso de la cuenta. Lo que se jugó sin cuenta pasa a ella al entrar.
    val account = remember(hasAccount) { session.uid?.takeIf { hasAccount }?.let { AccountHistory(folder, it) } }
    // La partida contra la compu de esta cuenta, o la de quien juega sin cuenta.
    val guestSaved = remember { SavedMatch(folder) }
    val saved = remember(account) { session.uid?.takeIf { account != null }?.let { SavedMatch(folder, it) } ?: guestSaved }
    var loaded by remember { mutableStateOf<SavedMatch?>(null) }
    var twoMatches by remember { mutableStateOf<TwoMatches?>(null) }
    LaunchedEffect(saved, playing == null) {
        // Si se entra con una cuenta en medio de una partida, se espera a que salga.
        if (playing != null || loaded === saved) return@LaunchedEffect
        pending = null
        twoMatches = null
        val (match, two) = withContext(Dispatchers.IO) {
            val two = if (saved === guestSaved) null else saved.takeFrom(guestSaved)
            saved.load().takeIf { two == null } to two
        }
        pending = match
        twoMatches = two
        loaded = saved
    }
    // Dónde se guarda la partida abierta: sigue ahí aunque en el medio se entre con una cuenta.
    val playingSaved = remember(playing) { saved }
    val leaveMatch = {
        if (playingSaved === saved) pending = playing?.takeIf { it.view.winner == null }
        playing = null
    }
    val sync: suspend () -> Unit = {
        try {
            val token = session.token()
            withContext(Dispatchers.IO) { account?.sync(history) { progressApi.sync(token, it) } }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.w("Perfil", "No se pudo sincronizar el progreso", e)
        }
    }
    LaunchedEffect(account) { withContext(Dispatchers.IO) { account?.load() } }
    LaunchedEffect(account, account?.unsent, profileOpen) { if (account != null) sync() }
    LifecycleEventEffect(Lifecycle.Event.ON_START) { if (account != null) scope.launch { sync() } }
    val progress = account?.progress(history.history) ?: PlayerProgress(history.history)
    val look = { PlayerLook(profile.color, profile.avatar.name) }
    var lesson by remember { mutableStateOf<Lesson?>(null) }

    // La partida online abierta. Se abre sola cuando empieza la sala en la que se está.
    var onlineId by rememberSaveable { mutableStateOf<String?>(null) }
    LaunchedEffect(lobbies?.started) {
        onlineId = lobbies?.started?.id ?: return@LaunchedEffect
        lobbies.clearStarted()
    }

    /** Abre una partida en pausa y avisa a los demás. Si no llega a avisar, se puede repetir desde adentro. */
    fun resume(game: LobbyView) {
        if (gate.isOver(clock.time())) return gate.ask()
        onlineId = game.id
        scope.launch {
            try {
                val token = session.token()
                withContext(Dispatchers.IO) { playApi.pause(token, game.id, PauseAction.RESUME) }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.w("Partida", "No se pudo proponer seguir", e)
            }
        }
    }

    // Armando otra, con partidas ya abiertas.
    var isCreating by rememberSaveable { mutableStateOf(false) }

    val match = playing
    val learning = lesson
    val lobby = lobbies?.current
    val online = onlineId
    val uid = session.uid
    // También si el plazo se cumple con la partida abierta, o si se llegó por un aviso o un link.
    val isByTurnsOpen = online != null && lobbies?.openGames(clock.time())?.any { it.game.id == online && it.game.isByTurns && it.needsUpdate } == true
    LaunchedEffect(online, isByTurnsOpen, newest) {
        while (isByTurnsOpen) {
            if (gate.isOver(clock.time())) {
                onlineId = null
                gate.ask()
                break
            }
            delay(10_000)
        }
    }
    // Al volver de una sala o de una partida se ve la lista.
    val isAway = lobby != null || online != null || match != null
    LaunchedEffect(isAway) { if (isAway) isCreating = false }
    val watched = if (match != null || learning != null) Watching.ALONE else online
    LaunchedEffect(watched) { Watching.now = Watching.now.copy(game = watched) }
    LaunchedEffect(hasAccount) {
        val account = uid?.takeIf { hasAccount } ?: return@LaunchedEffect
        runCatching { devices.register(account, session.token()) }.onFailure { if (it is CancellationException) throw it }
    }
    // Se pide al entrar a la primera sala o a los amigos, que es cuando se entiende para qué.
    val isWithOthers = hasAccount && (lobby != null || friendsOpen)
    val permission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {}
    LaunchedEffect(isWithOthers) {
        if (Build.VERSION.SDK_INT >= 33 && isWithOthers && !context.canNotify && devices.shouldAsk()) permission.launch(Manifest.permission.POST_NOTIFICATIONS)
    }
    CompositionLocalProvider(LocalSounds provides sounds, LocalOpenRules provides { rulesOpen = true }) {
        if (learning != null) {
            // No toca la partida guardada.
            GameScreen(learning.match, saved = null, isPaused = rulesOpen || settingsOpen, onLeave = { lesson = null }, onSettings = { settingsOpen = true }, lesson = learning)
        } else if (match == null && online != null && lobbies != null && feed != null && uid != null) {
            key(online) {
                OnlineGameScreen(
                    id = online,
                    uid = uid,
                    feed = feed,
                    presence = presence,
                    clock = clock,
                    send = { request -> session.token().let { token -> withContext(Dispatchers.IO) { playApi.play(token, online, request) } } },
                    quit = { session.token().let { token -> withContext(Dispatchers.IO) { playApi.abandon(token, online) } } },
                    say = { request -> session.token().let { token -> withContext(Dispatchers.IO) { playApi.say(token, online, request) } } },
                    pause = { action -> session.token().let { token -> withContext(Dispatchers.IO) { playApi.pause(token, online, action) } } },
                    onMissing = { lobbies.finish(online, LobbyAction.Start) },
                    rematchNote = lobbies.problem ?: lobbies.rematchHost(online)?.let { "$it quiere la revancha" },
                    onRematch = {
                        scope.launch {
                            if (!lobbies.rematch(online)) return@launch
                            onlineId = null
                            lobbies.finish(online, LobbyAction.Leave)
                        }
                    },
                    onFinish = { account?.add(it) },
                    news = remember(progress, online) { progress.newsFrom(online) },
                    isPaused = rulesOpen || settingsOpen,
                    onSettings = { settingsOpen = true },
                    onLeave = { isOver ->
                        onlineId = null
                        if (isOver) scope.launch { lobbies.finish(online, LobbyAction.Leave) }
                    },
                )
            }
        } else if (profileOpen) {
            ProfileScreen(profile, session, progress) { profileOpen = false }
        } else if (match == null && lobby != null) {
            LobbyScreen(lobby, lobbies!!, friends, presence, clock, hasSaved = pending != null || twoMatches != null, onAlone = { rivals ->
                scope.launch { if (lobbies.act(lobby, LobbyAction.Leave)) playing = LocalMatch.start(lobby.config, rivals) }
            })
        } else if (friendsOpen) {
            FriendsScreen(friends, session.problem, signIn = { GoogleButton(session) }) { friendsOpen = false }
        } else if (match == null && (session.status == Session.Status.New || session.status == Session.Status.ChoosingName)) {
            LoginScreen(session, update, onCloseUpdate = { update = null })
        } else if (match == null) {
            val hasOpen = lobbies != null && lobbies.openGames(clock.time()).isNotEmpty()
            // Con partidas en la lista, desde ahí se siguen la guardada y el tutorial.
            val bar: @Composable () -> Unit = {
                HomeBar(
                    onContinue = { playing = pending }.takeIf { pending != null && !hasOpen },
                    onTutorial = { lesson = Lesson() }.takeIf { !hasOpen },
                    onSettings = { settingsOpen = true },
                    onProfile = { profileOpen = true },
                    onFriends = { friendsOpen = true },
                    requests = friends?.list?.received?.size ?: 0,
                )
            }
            if (hasOpen && !isCreating) HomeScreen(
                bar = bar,
                games = lobbies!!::openGames,
                time = clock::time,
                saved = pending?.rivals,
                isPlayingLive = lobbies.playing != null,
                update = update,
                onCloseUpdate = { update = null },
                isOver = gate::isOver,
                onOutdated = gate::ask,
                onOpen = { open ->
                    when (open.kind) {
                        OpenGame.Kind.ROOM -> lobbies.openRoom(open.game.id)
                        OpenGame.Kind.PAUSED -> resume(open.game)
                        else -> onlineId = open.game.id
                    }
                },
                onContinue = { playing = pending },
                onNew = {
                    lobbies.clearProblem()
                    isCreating = true
                },
                onQuick = { playing = LocalMatch.start(GameConfig(), Bot.NAMES) },
                onTutorial = { lesson = Lesson() },
            ) else NewGameScreen(
                bar = {
                    if (hasOpen) {
                        BackHandler { isCreating = false }
                        ScreenBar("Nueva partida", "Volver al inicio", { isCreating = false })
                    } else bar()
                },
                hasSaved = pending != null,
                onProfile = { profileOpen = true },
                onFriends = { friendsOpen = true },
                // Sin cuenta, la pantalla de amigos ofrece entrar.
                onInvite = lobbies?.let { open ->
                    { players, config, isByTurns -> scope.launch { open.create(NewLobby(players, config, look(), isByTurns)) } }
                },
                isPlayingLive = lobbies?.playing != null,
                inviteProblem = lobbies?.problem,
                isInviting = lobbies?.isBusy == true,
                update = update,
                onCloseUpdate = { update = null },
                onStart = { config, rivals -> playing = LocalMatch.start(config, rivals) },
            )
        } else {
            key(match) {
                GameScreen(
                    match = match,
                    saved = playingSaved,
                    isPaused = rulesOpen || settingsOpen,
                    onSettings = { settingsOpen = true },
                    onLeave = leaveMatch,
                    onFinish = { if (account != null) account.add(it) else history.add(it) },
                    news = remember(progress, match) { progress.newsFrom(match.id) },
                    onRematch = { playing = LocalMatch.start(match.config, match.rivals) },
                )
            }
        }
        val two = twoMatches
        val isAtHome = link == null && lobby == null && match == null && learning == null && online == null
        // Contesta también con "atrás", y lo que no se elige se borra: nunca tapada por otra pantalla.
        val isCovered = settingsOpen || rulesOpen || profileOpen || friendsOpen || session.status !is Session.Status.Player
        if (two != null && isAtHome && !isCovered) TwoMatchesDialog(two) { isGuest ->
            twoMatches = null
            pending = if (isGuest) two.guest else two.account
            scope.launch(Dispatchers.IO) { saved.keep(guestSaved, isGuest) }
        }
        // En medio de una partida contra la compu no interrumpe: aparece al salir.
        val invitation = lobbies?.invitation
        if (invitation != null && two == null && isAtHome) {
            InvitationDialog(
                invitation, lobbies,
                onAnswer = { scope.launch { lobbies.act(invitation, it) } },
                onJoin = { scope.launch { lobbies.act(invitation, LobbyAction.Join(look())) } },
            )
        }
        // Con otra partida en marcha no podría entrar.
        val proposal = lobbies?.proposal?.takeIf { lobbies.playing == null }
        if (proposal != null && invitation == null && two == null && isAtHome) {
            ResumeDialog(proposal, onResume = { resume(proposal) }, onDismiss = { lobbies.dismiss(proposal) })
        }
        if (link != null && session.status != Session.Status.ChoosingName) {
            LinkDialog(
                link, lobbies, friends, look,
                signIn = { GoogleButton(session) },
                problem = session.problem,
                onOpen = { room ->
                    // La partida contra la compu queda guardada.
                    if (playing != null) leaveMatch()
                    lesson = null
                    profileOpen = false
                    friendsOpen = false
                    onlineId = room.id.takeIf { room.hasStarted }
                    if (!room.hasStarted) lobbies?.openRoom(room.id)
                    onLinkDone()
                },
                onClose = onLinkDone,
            )
        }
        // Se abren por encima de todo: la partida queda como estaba.
        if (settingsOpen) SettingsScreen(settings, session, hasUnsent = account != null && (account.unsent.isNotEmpty() || history.history.games.isNotEmpty()), onDelete = {
            val old = account
            session.delete().also {
                if (it) withContext(Dispatchers.IO) {
                    old?.delete()
                    if (old != null) saved.delete()
                }
            }
        }, isPlaying = match != null || learning != null || online != null) { settingsOpen = false }
        if (rulesOpen) RulebookScreen { rulesOpen = false }
        // En medio de una partida no interrumpe: espera a que salga.
        if (gate.isAsking && match == null && learning == null) {
            val isOver = gate.isOver(clock.time())
            OutdatedDialog(newest, isOver, lobbies?.openGames(clock.time())?.firstOrNull { it.kind == OpenGame.Kind.MINE }, clock::time, gate::close)
        }
        if (session.status == Session.Status.ChoosingName) {
            UsernameDialog(session, current = null, onClose = { scope.launch { session.signOut() } })
        }
    }
}
