package ovejasyladrillos.app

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
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import ovejasyladrillos.app.ajustes.Settings
import ovejasyladrillos.app.ajustes.SettingsScreen
import ovejasyladrillos.app.partida.GameScreen
import ovejasyladrillos.app.partida.LocalSounds
import ovejasyladrillos.app.partida.Match
import ovejasyladrillos.app.partida.NewGameScreen
import ovejasyladrillos.app.partida.SavedMatch
import ovejasyladrillos.app.partida.Sounds
import ovejasyladrillos.app.perfil.Profile
import ovejasyladrillos.app.perfil.ProfileScreen
import ovejasyladrillos.app.perfil.SavedHistory
import ovejasyladrillos.app.reglamento.LocalOpenRules
import ovejasyladrillos.app.reglamento.RulebookScreen
import ovejasyladrillos.app.tutorial.Lesson
import ovejasyladrillos.app.version.Update

@Composable
fun App(settings: Settings, profile: Profile) {
    val context = LocalContext.current
    val folder = context.filesDir
    val scope = rememberCoroutineScope()
    val sounds = remember { Sounds(context.applicationContext, settings, scope) }
    DisposableEffect(sounds) { onDispose(sounds::release) }
    val saved = remember { SavedMatch(folder) }
    val history = remember { SavedHistory(folder) }
    var pending by remember { mutableStateOf<Match?>(null) }
    var playing by remember { mutableStateOf<Match?>(null) }
    LaunchedEffect(Unit) {
        withContext(Dispatchers.IO) { history.load() }
        pending = withContext(Dispatchers.IO) { saved.load() }
    }

    var update by remember { mutableStateOf<Update?>(null) }
    LaunchedEffect(Unit) {
        update = withContext(Dispatchers.IO) { Update.find(BuildConfig.LATEST_URL, BuildConfig.VERSION_CODE) }
    }

    var rulesOpen by rememberSaveable { mutableStateOf(false) }

    var settingsOpen by rememberSaveable { mutableStateOf(false) }
    var profileOpen by rememberSaveable { mutableStateOf(false) }
    var lesson by remember { mutableStateOf<Lesson?>(null) }

    val match = playing
    val learning = lesson
    CompositionLocalProvider(LocalSounds provides sounds, LocalOpenRules provides { rulesOpen = true }) {
        if (learning != null) {
            // No toca la partida guardada.
            GameScreen(learning.match, saved = null, isPaused = rulesOpen || settingsOpen, onLeave = { lesson = null }, onSettings = { settingsOpen = true }, lesson = learning)
        } else if (profileOpen) {
            ProfileScreen(profile, history.history) { profileOpen = false }
        } else if (match == null) {
            NewGameScreen(
                hasSaved = pending != null,
                onContinue = { playing = pending },
                onTutorial = { lesson = Lesson() },
                onSettings = { settingsOpen = true },
                onProfile = { profileOpen = true },
                update = update,
                onCloseUpdate = { update = null },
                onStart = { config, rivals -> playing = Match.start(config, rivals) },
            )
        } else {
            key(match) {
                GameScreen(
                    match = match,
                    saved = saved,
                    isPaused = rulesOpen || settingsOpen,
                    onSettings = { settingsOpen = true },
                    onLeave = {
                        pending = match.takeIf { it.view.winner == null }
                        playing = null
                    },
                    onFinish = history::add,
                    news = history.news?.takeIf { it.gameId == match.id },
                    onRematch = { playing = Match.start(match.config, match.rivals) },
                )
            }
        }
        // Se abren por encima de todo: la partida queda como estaba.
        if (settingsOpen) SettingsScreen(settings) { settingsOpen = false }
        if (rulesOpen) RulebookScreen { rulesOpen = false }
    }
}
