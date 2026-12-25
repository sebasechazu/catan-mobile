package ovejasyladrillos.app.partida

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
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay
import ovejasyladrillos.app.PixelifySans
import ovejasyladrillos.app.R
import ovejasyladrillos.app.amigos.Pages
import ovejasyladrillos.app.perfil.ProfileFace
import ovejasyladrillos.app.reglamento.RulesButton
import ovejasyladrillos.app.sala.OpenGame
import ovejasyladrillos.app.sala.leftText
import ovejasyladrillos.app.version.Update
import ovejasyladrillos.app.version.UpdateDialog

private const val GAMES_PER_PAGE = 3

/** El id de la partida guardada contra la compu en la lista. */
private const val SAVED = "guardada"

/** La barra de arriba del inicio. Sin [onContinue] o [onTutorial] no muestra esos botones. */
@Composable
internal fun HomeBar(onContinue: (() -> Unit)?, onTutorial: (() -> Unit)?, onSettings: () -> Unit, onProfile: () -> Unit, onFriends: () -> Unit, requests: Int) {
    Row(
        Modifier
            .fillMaxWidth()
            .windowInsetsPadding(WindowInsets.safeDrawing.symmetricHorizontal().only(WindowInsetsSides.Horizontal + WindowInsetsSides.Top))
            .padding(horizontal = 16.dp)
            .height(58.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Image(painterResource(R.drawable.icono_app), null, Modifier.size(52.dp).scale(1.35f))
        Text(
            "Ovejas y Ladrillos",
            Modifier.weight(1f),
            color = Ui.Accent,
            fontFamily = PixelifySans,
            fontWeight = FontWeight.Bold,
            fontSize = 26.sp,
            maxLines = 1,
        )
        if (onContinue != null) MainButton("Seguir la partida", onContinue, color = Ui.Blue)
        if (onTutorial != null) MainButton("Tutorial", onTutorial, primary = false, icon = R.drawable.icono_tutorial)
        Box {
            IconButton(
                R.drawable.icono_jugadores_2,
                if (requests == 0) "Abrir tus amigos" else "Abrir tus amigos: $requests para contestar", withClick(onFriends),
            )
            if (requests > 0) CountBadge(requests, Modifier.align(Alignment.TopEnd).clearAndSetSemantics {})
        }
        RulesButton()
        IconButton(R.drawable.icono_ajustes, "Abrir la configuración", withClick(onSettings))
        ProfileFace(
            ICON_BUTTON,
            Modifier.clip(CircleShape).clickable(onClick = withClick(onProfile)).semantics { contentDescription = "Abrir tu perfil" },
        )
    }
}

/** El inicio cuando hay partidas online abiertas: la lista, y a la derecha cómo empezar otra. */
@Composable
internal fun HomeScreen(
    bar: @Composable () -> Unit,
    /** Las abiertas a una hora dada, en orden. */
    games: (now: Long) -> List<OpenGame>,
    time: () -> Long,
    /** Los rivales de la partida guardada contra la compu, si hay. */
    saved: List<String>?,
    /** Con una en vivo en marcha no se puede reanudar otra. */
    isPlayingLive: Boolean,
    update: Update?,
    onCloseUpdate: () -> Unit,
    /** Si a una hora dada ya no se puede seguir lo empezado sin actualizar. */
    isOver: (now: Long) -> Boolean,
    onOutdated: () -> Unit,
    onOpen: (OpenGame) -> Unit,
    onContinue: () -> Unit,
    onNew: () -> Unit,
    onQuick: () -> Unit,
    onTutorial: () -> Unit,
) {
    var confirming by remember { mutableStateOf(false) }
    var updating by remember { mutableStateOf(false) }
    val now by produceState(time()) {
        while (true) {
            delay(10_000)
            value = time()
        }
    }
    val open = games(now)
    Column(Modifier.fillMaxSize().background(Ui.Bar)) {
        bar()
        Row(
            Modifier
                .weight(1f)
                .fillMaxWidth()
                .hexagons()
                .windowInsetsPadding(WindowInsets.safeDrawing.symmetricHorizontal().only(WindowInsetsSides.Horizontal + WindowInsetsSides.Bottom))
                .padding(horizontal = 16.dp, vertical = 9.dp),
            horizontalArrangement = Arrangement.spacedBy(16.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Label("Partidas abiertas")
                Pages(open.map { it.game.id } + listOfNotNull(SAVED.takeIf { saved != null }), GAMES_PER_PAGE) { id ->
                    val game = open.find { it.game.id == id }
                    if (game != null && game.needsUpdate && isOver(now)) {
                        val left = game.game.turn?.endsAt?.let { "Quedan ${leftText(it - now)}" }
                        GameRow(game.title, game.label, listOfNotNull("Actualizá para seguirla", left).joinToString(" · "), "Actualizar", game.kind, onOutdated)
                    } else if (game != null) {
                        val isBlocked = game.kind == OpenGame.Kind.PAUSED && isPlayingLive
                        GameRow(
                            game.title, game.label, if (isBlocked) "Para seguirla, terminá o pausá la que jugás en vivo" else game.detail, game.action,
                            game.kind, { onOpen(game) }, enabled = !isBlocked,
                        )
                    } else if (saved != null) {
                        GameRow("Con ${saved.inWords()}", "Guardada", "Contra la compu", "Seguir", OpenGame.Kind.WAITING, onContinue)
                    }
                }
            }
            Column(Modifier.width(190.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                if (update != null) MainButton("Actualizar", { updating = true }, Modifier.fillMaxWidth(), color = Ui.Purple, icon = R.drawable.icono_actualizar)
                MainButton("Nueva partida", onNew, Modifier.fillMaxWidth(), color = Ui.Green)
                MainButton("Contra la compu", { if (saved != null) confirming = true else onQuick() }, Modifier.fillMaxWidth(), color = Ui.Blue)
                MainButton("Tutorial", onTutorial, Modifier.fillMaxWidth(), primary = false, icon = R.drawable.icono_tutorial)
            }
        }
    }
    if (confirming) DiscardDialog(onQuick) { confirming = false }
    if (updating && update != null) {
        UpdateDialog(
            update,
            onLater = {
                updating = false
                onCloseUpdate()
            },
            onClose = { updating = false },
        )
    }
}

@Composable
private fun GameRow(title: String, label: String, detail: String, action: String, kind: OpenGame.Kind, onClick: () -> Unit, enabled: Boolean = true) {
    val isMine = kind == OpenGame.Kind.MINE
    val color = when (kind) {
        OpenGame.Kind.MINE -> Ui.Accent
        OpenGame.Kind.LIVE -> Ui.Green
        OpenGame.Kind.PAUSED, OpenGame.Kind.ROOM -> Ui.Blue
        OpenGame.Kind.WAITING, OpenGame.Kind.OVER -> Ui.PanelLight
    }
    Row(
        Modifier.fillMaxWidth().clip(Ui.Shape).background(if (isMine) Color(0xF2332B14) else Ui.Panel)
            .border(if (isMine) 2.dp else 1.dp, if (isMine) Ui.Accent else Ui.Line, Ui.Shape).padding(horizontal = 12.dp, vertical = 6.dp),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                Text(
                    label.uppercase(), Modifier.background(color, RoundedCornerShape(8.dp)).padding(horizontal = 7.dp),
                    color = if (isMine) Ui.Ink else Color.White, fontWeight = FontWeight.Black, fontSize = 11.sp, lineHeight = 18.sp, maxLines = 1,
                )
                Text(title, Modifier.weight(1f), color = Color.White, fontWeight = FontWeight.Black, fontSize = 16.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            Text(detail, color = Ui.Faded, fontSize = 14.sp, lineHeight = 18.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        MainButton(action, onClick, Modifier.width(104.dp), enabled = enabled, color = color)
    }
}
