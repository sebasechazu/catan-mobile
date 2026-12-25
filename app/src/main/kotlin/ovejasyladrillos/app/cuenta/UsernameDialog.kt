package ovejasyladrillos.app.cuenta

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.launch
import ovejasyladrillos.app.partida.GameDialog
import ovejasyladrillos.app.partida.MainButton
import ovejasyladrillos.app.partida.Ui
import ovejasyladrillos.core.Username

/** Elegir el nombre de usuario la primera vez, o cambiar [current]. */
@Composable
internal fun UsernameDialog(session: Session, current: String?, onClose: () -> Unit, onDone: () -> Unit = {}) {
    val scope = rememberCoroutineScope()
    val focus = remember { FocusRequester() }
    var field by remember { mutableStateOf(TextFieldValue(current.orEmpty(), TextRange(current.orEmpty().length))) }
    val name = field.text
    val canSave = Username.isValid(name) && name != current && !session.isBusy
    val save = { if (canSave) scope.launch { if (session.rename(name)) onDone() } }
    LaunchedEffect(Unit) {
        session.clearProblem()
        focus.requestFocus()
    }
    // Con el teclado abierto, la ventana sube a lo que queda libre.
    Box(Modifier.fillMaxSize().background(Color(0xB3020617)).imePadding()) {
        GameDialog(if (current == null) "Elegí tu nombre" else "Cambiar tu nombre", onDismiss = { if (!session.isBusy) onClose() }) {
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
                NameField(
                    field,
                    {
                        if (it.text != name) session.clearProblem()
                        field = it
                    },
                    onDone = { save() }, Modifier.width(260.dp).focusRequester(focus),
                )
                MainButton(if (session.isBusy) "Guardando…" else "Listo", { save() }, Modifier.width(120.dp).height(42.dp), enabled = canSave)
            }
            val problem = session.problem
            Text(
                problem ?: "De 3 a 15 letras sin acento, números o guion bajo.",
                Modifier.semantics { liveRegion = LiveRegionMode.Polite },
                color = if (problem != null) Ui.Accent else Ui.Faded, fontSize = 13.sp, lineHeight = 16.sp,
            )
        }
    }
}
