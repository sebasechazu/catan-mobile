package ovejasyladrillos.app.ajustes

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.selection.selectable
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.setValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlin.math.roundToInt
import kotlinx.coroutines.launch
import ovejasyladrillos.app.R
import ovejasyladrillos.app.cuenta.GoogleButton
import ovejasyladrillos.app.cuenta.Session
import ovejasyladrillos.app.partida.Body
import ovejasyladrillos.app.partida.Choice
import ovejasyladrillos.app.partida.GameDialog
import ovejasyladrillos.app.partida.LocalSounds
import ovejasyladrillos.app.partida.MainButton
import ovejasyladrillos.app.partida.PlayerBadge
import ovejasyladrillos.app.partida.ScreenBar
import ovejasyladrillos.app.partida.Section
import ovejasyladrillos.app.partida.Sound
import ovejasyladrillos.app.partida.Ui
import ovejasyladrillos.app.partida.symmetricHorizontal
import ovejasyladrillos.app.partida.hexagons
import ovejasyladrillos.app.partida.withClick
import ovejasyladrillos.app.tablero.PlayerPalette
import ovejasyladrillos.app.tablero.preferredColor

/** Los ajustes. Cada cambio se ve enseguida y queda guardado. */
@Composable
internal fun SettingsScreen(settings: Settings, session: Session, hasUnsent: Boolean, onDelete: suspend () -> Boolean, isPlaying: Boolean, onClose: () -> Unit) {
    val context = LocalContext.current
    val sounds = LocalSounds.current
    val version = remember { context.packageManager.getPackageInfo(context.packageName, 0).versionName.orEmpty() }
    BackHandler(onBack = onClose)
    var isDeleting by remember { mutableStateOf(false) }
    Column(
        Modifier
            .fillMaxSize()
            .background(Ui.Bar)
            // Lo que se toca acá no llega a la partida.
            .clickable(remember { MutableInteractionSource() }, indication = null) {},
    ) {
        ScreenBar("Configuración", "Cerrar la configuración", onClose)
        Row(
            Modifier
                .weight(1f)
                .fillMaxWidth()
                .hexagons()
                .windowInsetsPadding(WindowInsets.safeDrawing.symmetricHorizontal().only(WindowInsetsSides.Horizontal + WindowInsetsSides.Bottom))
                .padding(horizontal = 16.dp, vertical = 12.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Section("Colores de los jugadores") {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        for (palette in PlayerPalette.entries) {
                            PaletteChoice(palette, settings.palette == palette, { settings.palette = palette }, Modifier.weight(1f))
                        }
                    }
                    Note("Cada jugador tiene además su símbolo en las piezas.")
                }
                Section("Tamaño de letra") {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Choice("Normal", !settings.isTextLarge, { settings.isTextLarge = false }, Modifier.weight(1f))
                        Choice("Grande", settings.isTextLarge, { settings.isTextLarge = true }, Modifier.weight(1f))
                    }
                }
                Section("Versión instalada") {
                    Text(version, color = Color.White, fontWeight = FontWeight.Black, fontSize = 16.sp)
                }
            }
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Section("Efectos de sonido") {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Choice("Prendidos", settings.isSoundOn, { sounds?.turn(true) }, Modifier.weight(1f), R.drawable.icono_sonido)
                        Choice("Apagados", !settings.isSoundOn, { sounds?.turn(false) }, Modifier.weight(1f), R.drawable.icono_sin_sonido)
                    }
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        Text("Volumen", color = if (settings.isSoundOn) Color.White else Ui.Faded, fontWeight = FontWeight.Bold, fontSize = 15.sp)
                        Slider(
                            settings.volume.toFloat(),
                            { settings.volume = it.roundToInt() },
                            Modifier.weight(1f).semantics { contentDescription = "Volumen de los efectos" },
                            enabled = settings.isSoundOn,
                            // Al soltarlo se escucha cómo queda.
                            onValueChangeFinished = { sounds?.play(Sound.COLLECT) },
                            valueRange = 1f..Settings.MAX_VOLUME.toFloat(),
                            steps = Settings.MAX_VOLUME - 2,
                            colors = SliderDefaults.colors(
                                thumbColor = Ui.Accent, activeTrackColor = Ui.Accent, activeTickColor = Ui.Ink,
                                inactiveTrackColor = Ui.PanelLight, inactiveTickColor = Ui.Faded,
                            ),
                        )
                    }
                }
                // En medio de una partida no se cambia de cuenta.
                if (!isPlaying) AccountSection(session, hasUnsent, onDelete = { isDeleting = true }, onSignedOut = onClose)
            }
        }
    }
    if (isDeleting) DeleteDialog(session, onDelete, onDone = onClose, onClose = { isDeleting = false })
}

@Composable
private fun DeleteDialog(session: Session, onDelete: suspend () -> Boolean, onDone: () -> Unit, onClose: () -> Unit) {
    val scope = rememberCoroutineScope()
    val close = { if (!session.isBusy) onClose() }
    LaunchedEffect(Unit) { session.clearProblem() }
    GameDialog("¿Eliminar la cuenta?", onDismiss = close, border = Ui.Red) {
        Body(
            if (session.isBusy) "Eliminando…"
            else session.problem ?: "Se borran tu nombre, tus amigos, tu experiencia y tus logros.\nEn las partidas abiertas sigue la compu. No se puede deshacer.",
        )
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            MainButton("Cancelar", close, enabled = !session.isBusy, primary = false)
            MainButton("Eliminar para siempre", { scope.launch { if (onDelete()) onDone() } }, enabled = !session.isBusy, color = Ui.Red)
        }
    }
}

@Composable
private fun AccountSection(session: Session, hasUnsent: Boolean, onDelete: () -> Unit, onSignedOut: () -> Unit) {
    val scope = rememberCoroutineScope()
    val status = session.status
    // Con partidas sin mandar, el primer toque avisa.
    var isWarned by remember { mutableStateOf(false) }
    Section("Cuenta") {
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(
                if (isWarned) "Hay partidas sin mandar. Quedan en este celular y se mandan cuando vuelvas a entrar."
                else (status as? Session.Status.Player)?.username ?: session.problem ?: "Jugás como invitado.",
                Modifier.weight(1f), color = Color.White, fontWeight = FontWeight.Bold, fontSize = 15.sp, lineHeight = 19.sp,
            )
            if (status is Session.Status.Player) {
                MainButton(if (isWarned) "Cerrar igual" else "Cerrar sesión", {
                    if (hasUnsent && !isWarned) isWarned = true else scope.launch {
                        session.signOut()
                        onSignedOut()
                    }
                }, primary = false)
            } else {
                GoogleButton(session)
            }
        }
        if (status is Session.Status.Player) MainButton("Eliminar cuenta", onDelete, primary = false)
    }
}

@Composable
private fun Note(text: String) = Text(text, color = Ui.Faded, fontSize = 13.sp, lineHeight = 17.sp)

@Composable
private fun PaletteChoice(palette: PlayerPalette, selected: Boolean, onClick: () -> Unit, modifier: Modifier) {
    Column(
        modifier
            .clip(Ui.Shape)
            .background(if (selected) Ui.Green else Ui.PanelLight)
            .border(1.5.dp, if (selected) Color(0x40000000) else Ui.Line, Ui.Shape)
            .selectable(selected, onClick = withClick(onClick))
            .padding(horizontal = 10.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(palette.label, color = Color.White, fontWeight = FontWeight.Black, fontSize = 15.sp, lineHeight = 18.sp)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            palette.bySeat(preferredColor, seat = 0).forEachIndexed { player, color -> PlayerBadge(player, 26.dp, color = color) }
        }
    }
}
