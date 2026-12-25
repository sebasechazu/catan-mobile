package ovejasyladrillos.app.amigos

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.launch
import ovejasyladrillos.app.R
import ovejasyladrillos.app.cuenta.NameField
import ovejasyladrillos.app.enlace.AppLink
import ovejasyladrillos.app.enlace.share
import ovejasyladrillos.app.partida.Body
import ovejasyladrillos.app.partida.GameDialog
import ovejasyladrillos.app.partida.IconButton
import ovejasyladrillos.app.partida.MainButton
import ovejasyladrillos.app.partida.ScreenBar
import ovejasyladrillos.app.partida.Section
import ovejasyladrillos.app.partida.Ui
import ovejasyladrillos.app.partida.hexagons
import ovejasyladrillos.app.partida.symmetricHorizontal
import ovejasyladrillos.core.FriendList
import ovejasyladrillos.core.Username

/** Los amigos, las solicitudes y dónde agregar a alguien. Sin [friends] se juega como invitado: [signIn] ofrece entrar y [problem] es lo que falló. */
@Composable
internal fun FriendsScreen(friends: Friends?, problem: String?, signIn: @Composable () -> Unit, onClose: () -> Unit) {
    val scope = rememberCoroutineScope()
    // Lo que se está por eliminar o retirar.
    var removing by remember { mutableStateOf<String?>(null) }
    var rankingOpen by rememberSaveable { mutableStateOf(false) }
    if (friends != null && rankingOpen) {
        RankingScreen(friends) { rankingOpen = false }
        return
    }
    BackHandler(onBack = onClose)
    LaunchedEffect(friends) { friends?.load() }
    Column(Modifier.fillMaxSize().background(Ui.Bar)) {
        ScreenBar("Amigos", "Cerrar los amigos", onClose) {
            if (friends != null) {
                val context = LocalContext.current
                MainButton("Ranking", { rankingOpen = true }, icon = R.drawable.icono_ranking, primary = false)
                MainButton("Compartir mi link", { scope.launch { friends.createLink()?.let { context.share(AppLink.Friend(it)) } } }, enabled = !friends.isBusy, color = Ui.Blue)
                IconButton(R.drawable.icono_refrescar, "Actualizar la lista") { scope.launch { friends.load() } }
            }
        }
        Row(
            Modifier
                .weight(1f)
                .fillMaxWidth()
                .hexagons()
                .windowInsetsPadding(WindowInsets.safeDrawing.symmetricHorizontal().only(WindowInsetsSides.Horizontal + WindowInsetsSides.Bottom))
                .padding(horizontal = 16.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            if (friends == null) {
                Section("Jugás como invitado") {
                    Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
                        Text(problem ?: "Para tener amigos hace falta una cuenta.", Modifier.weight(1f), color = Color.White, fontSize = 16.sp)
                        signIn()
                    }
                }
                return@Row
            }
            val list = friends.list
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Section("Agregar por nombre de usuario") { AddFriend(friends) }
                if (list != null && list.received.size + list.sent.size > 0) {
                    Requests(list, friends.isBusy, onAccept = { scope.launch { friends.accept(it) } }, onRemove = { name ->
                        // Rechazar no pide confirmar: si fue sin querer, se vuelven a agregar.
                        scope.launch { friends.remove(name) }
                    })
                }
            }
            Column(Modifier.weight(1f)) {
                Section(if (list == null) "Tus amigos" else "Tus amigos: ${list.friends.size}") {
                    when {
                        list == null -> Text(if (friends.isBusy) "Buscando…" else "No se pudo traer la lista.", color = Ui.Faded, fontSize = 15.sp)
                        list.friends.isEmpty() -> Text("Todavía no agregaste a nadie.", color = Ui.Faded, fontSize = 15.sp)
                        else -> Pages(list.friends, FRIENDS_PER_PAGE) { name ->
                            PersonRow(name) {
                                IconButton(R.drawable.icono_cerrar, "Eliminar a $name") { if (!friends.isBusy) removing = name }
                            }
                        }
                    }
                }
            }
        }
    }
    removing?.let { name ->
        GameDialog("¿Eliminar a $name?", onDismiss = { removing = null }) {
            Body("Deja de estar en tu lista y vos en la suya. No le llega ningún aviso.")
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                MainButton("Volver", { removing = null }, primary = false)
                MainButton("Eliminar", {
                    removing = null
                    scope.launch { friends?.remove(name) }
                }, color = Ui.Red)
            }
        }
    }
}

@Composable
private fun AddFriend(friends: Friends) {
    val scope = rememberCoroutineScope()
    val focus = LocalFocusManager.current
    var field by remember { mutableStateOf(TextFieldValue()) }
    val canAsk = Username.isValid(field.text) && !friends.isBusy
    val ask = {
        if (canAsk) {
            focus.clearFocus()
            scope.launch { if (friends.ask(field.text)) field = TextFieldValue() }
        }
    }
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
        NameField(
            field,
            {
                if (it.text != field.text) friends.clearMessage()
                field = it
            },
            onDone = ask, Modifier.weight(1f), hint = "Nombre de tu amigo",
        )
        MainButton("Agregar", ask, Modifier.height(42.dp), enabled = canAsk)
    }
    Text(
        friends.message ?: "Cuando acepte, aparece en tu lista.", Modifier.semantics { liveRegion = LiveRegionMode.Polite },
        color = if (friends.message == null) Ui.Faded else Ui.Accent, fontSize = 14.sp, lineHeight = 18.sp,
    )
}

@Composable
private fun Requests(list: FriendList, isBusy: Boolean, onAccept: (String) -> Unit, onRemove: (String) -> Unit) {
    // Primero las que esperan que conteste esta persona.
    Section(if (list.received.isEmpty()) "Solicitudes" else "Solicitudes: ${list.received.size} para contestar") {
        Pages(list.received + list.sent, REQUESTS_PER_PAGE) { name ->
            if (name in list.received) {
                PersonRow(name) {
                    MainButton("Aceptar", { onAccept(name) }, enabled = !isBusy, color = Ui.Green)
                    IconButton(R.drawable.icono_cerrar, "Rechazar a $name") { if (!isBusy) onRemove(name) }
                }
            } else {
                PersonRow(name, "Falta que acepte") {
                    IconButton(R.drawable.icono_cerrar, "Retirar la solicitud a $name") { if (!isBusy) onRemove(name) }
                }
            }
        }
    }
}

/** De a [size] por vez, con flechas para ver el resto: no hay scroll. */
@Composable
internal fun Pages(names: List<String>, size: Int, row: @Composable (String) -> Unit) {
    val pages = names.chunked(size)
    var page by remember { mutableIntStateOf(0) }
    // Si la lista se achicó, la página puede no existir más.
    val shown = page.coerceIn(pages.indices)
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        for (name in pages[shown]) row(name)
        if (pages.size > 1) {
            Row(Modifier.fillMaxWidth(), Arrangement.spacedBy(12.dp, Alignment.CenterHorizontally), Alignment.CenterVertically) {
                IconButton(R.drawable.icono_izquierda, "Anteriores") { page = (shown - 1).coerceAtLeast(0) }
                Text("${shown + 1} de ${pages.size}", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 15.sp)
                IconButton(R.drawable.icono_derecha, "Siguientes") { page = (shown + 1).coerceAtMost(pages.lastIndex) }
            }
        }
    }
}

@Composable
internal fun PersonRow(name: String, note: String? = null, actions: @Composable () -> Unit) {
    Row(
        Modifier.fillMaxWidth().background(Ui.PanelLight, Ui.Shape).border(1.dp, Ui.Line, Ui.Shape).padding(start = 12.dp, end = 5.dp, top = 4.dp, bottom = 4.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        // Un nombre largo se corta antes que empujar los botones.
        Row(Modifier.weight(1f), Arrangement.spacedBy(8.dp), Alignment.CenterVertically) {
            Text(name, Modifier.weight(1f, fill = false), color = Color.White, fontWeight = FontWeight.Black, fontSize = 16.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
            if (note != null) Text(note, color = Ui.Faded, fontSize = 13.sp, maxLines = 1)
        }
        actions()
    }
}

private const val FRIENDS_PER_PAGE = 4
private const val REQUESTS_PER_PAGE = 2
