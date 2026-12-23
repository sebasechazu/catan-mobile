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
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import ovejasyladrillos.app.partida.GameScreen
import ovejasyladrillos.app.partida.LocalSounds
import ovejasyladrillos.app.partida.Match
import ovejasyladrillos.app.partida.NewGameScreen
import ovejasyladrillos.app.partida.SavedMatch
import ovejasyladrillos.app.partida.Sounds

@Composable
fun App() {
    val context = LocalContext.current
    val folder = context.filesDir
    val scope = rememberCoroutineScope()
    val sounds = remember { Sounds(context.applicationContext, scope) }
    DisposableEffect(sounds) { onDispose(sounds::release) }
    val saved = remember { SavedMatch(folder) }
    var pending by remember { mutableStateOf<Match?>(null) }
    var playing by remember { mutableStateOf<Match?>(null) }
    LaunchedEffect(Unit) { pending = withContext(Dispatchers.IO) { saved.load() } }

    val match = playing
    CompositionLocalProvider(LocalSounds provides sounds) {
        if (match == null) {
            NewGameScreen(
                hasSaved = pending != null,
                onContinue = { playing = pending },
                onStart = { config, rivals -> playing = Match.start(config, rivals) },
            )
        } else {
            key(match) {
                GameScreen(
                    match = match,
                    saved = saved,
                    onLeave = {
                        pending = match.takeIf { it.view.winner == null }
                        playing = null
                    },
                    onRematch = { playing = Match.start(match.config, match.rivals) },
                )
            }
        }
    }
}
