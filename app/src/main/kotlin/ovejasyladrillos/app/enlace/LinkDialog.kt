package ovejasyladrillos.app.enlace

import android.util.Log
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch
import ovejasyladrillos.app.amigos.Friends
import ovejasyladrillos.app.partida.Body
import ovejasyladrillos.app.partida.GameDialog
import ovejasyladrillos.app.partida.MainButton
import ovejasyladrillos.app.sala.InvitationDialog
import ovejasyladrillos.app.sala.Lobbies
import ovejasyladrillos.core.LobbyAction
import ovejasyladrillos.core.LobbyView
import ovejasyladrillos.core.PlayerLook

/** Cómo salió la consulta de un link. [value] es null si ya no sirve. */
private sealed interface Found<out T> {
    data object Searching : Found<Nothing>
    data object Failed : Found<Nothing>
    data class Done<T>(val value: T?) : Found<T>
}

/**
 * Se abrió [link]. Sin [lobbies] ni [friends] no hay cuenta: [signIn] ofrece entrar, y al volver sigue con el link.
 * [onOpen] lleva a la sala o partida en la que ya se está.
 */
@Composable
internal fun LinkDialog(
    link: AppLink,
    lobbies: Lobbies?,
    friends: Friends?,
    look: () -> PlayerLook,
    signIn: @Composable () -> Unit,
    problem: String?,
    onOpen: (LobbyView) -> Unit,
    onClose: () -> Unit,
) {
    when {
        lobbies == null || friends == null -> GameDialog(if (link is AppLink.Room) "Te invitaron a jugar" else "Te quieren sumar como amigo", onDismiss = onClose) {
            Body(problem ?: "Para seguir hace falta una cuenta.")
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                MainButton("Ahora no", onClose, primary = false)
                signIn()
            }
        }
        link is AppLink.Room -> RoomLink(link, lobbies, look, onOpen, onClose)
        else -> FriendLink(link, friends, onClose)
    }
}

@Composable
private fun RoomLink(link: AppLink, lobbies: Lobbies, look: () -> PlayerLook, onOpen: (LobbyView) -> Unit, onClose: () -> Unit) {
    val scope = rememberCoroutineScope()
    LaunchedEffect(link) { lobbies.clearProblem() }
    Search(link, { lobbies.find(link.secret) }, onClose) { lobby ->
        // Por turnos se pueden tener varias.
        val busy = lobbies.current?.takeUnless { it.isByTurns } ?: lobbies.playing?.takeUnless { lobby?.isByTurns == true }
        when {
            lobby == null -> Notice("Esa sala ya no está", "Se cerró, o la partida ya empezó.", onClose)
            lobby.you != null -> LaunchedEffect(lobby) { onOpen(lobby) }
            busy != null -> Notice(
                "Ya estás en otra ${if (busy.hasStarted) "partida" else "sala"}", "Para entrar a esta primero tenés que terminar la otra o salir.", onClose,
            )
            lobby.isFull -> Notice("La sala ya se llenó", "No queda lugar en la partida de ${lobby.seats[0].name}.", onClose)
            else -> InvitationDialog(
                lobby, lobbies,
                onAnswer = { onClose() },
                onJoin = { scope.launch { if (lobbies.act(lobby, LobbyAction.Join(look()))) onOpen(lobby) } },
            )
        }
    }
}

@Composable
private fun FriendLink(link: AppLink, friends: Friends, onClose: () -> Unit) {
    val scope = rememberCoroutineScope()
    var isDone by remember(link) { mutableStateOf(false) }
    LaunchedEffect(link) { friends.clearMessage() }
    Search(link, { friends.owner(link.secret) }, onClose) { name ->
        when {
            name == null -> Notice("Ese link ya no sirve", "Los links de amistad duran 7 días. Pedí uno nuevo.", onClose)
            isDone -> Notice("¡Listo!", friends.message ?: "Ya son amigos con $name.") {
                friends.clearMessage()
                onClose()
            }
            else -> GameDialog("¿Sumar a $name como amigo?", onDismiss = onClose) {
                Body(friends.message ?: "Van a poder invitarse a jugar.")
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    MainButton("No, gracias", onClose, primary = false, enabled = !friends.isBusy)
                    MainButton("Sumar", { scope.launch { isDone = friends.befriend(link.secret, name) } }, enabled = !friends.isBusy)
                }
            }
        }
    }
}

/** Le pregunta al servidor por el link y muestra [content] con la respuesta. */
@Composable
private fun <T : Any> Search(link: AppLink, ask: suspend () -> T?, onClose: () -> Unit, content: @Composable (T?) -> Unit) {
    var attempt by remember { mutableIntStateOf(0) }
    val found by produceState<Found<T>>(Found.Searching, link, attempt) {
        value = Found.Searching
        value = try {
            Found.Done(ask())
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.w("Link", "No se pudo consultar", e)
            Found.Failed
        }
    }
    when (val now = found) {
        Found.Searching -> GameDialog("Abriendo el link…", onDismiss = onClose) { Body("Un momento.") }
        Found.Failed -> GameDialog("No se pudo abrir el link", onDismiss = onClose) {
            Body("Fijate si tenés internet.")
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                MainButton("Cerrar", onClose, primary = false)
                MainButton("Probar de nuevo", { attempt++ })
            }
        }
        is Found.Done -> content(now.value)
    }
}

@Composable
private fun Notice(title: String, text: String, onClose: () -> Unit) = GameDialog(title, onDismiss = onClose) {
    Body(text)
    MainButton("Entendido", onClose)
}
