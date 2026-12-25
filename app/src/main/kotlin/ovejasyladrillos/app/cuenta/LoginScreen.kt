package ovejasyladrillos.app.cuenta

import androidx.activity.compose.LocalActivity
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.launch
import ovejasyladrillos.app.PixelifySans
import ovejasyladrillos.app.R
import ovejasyladrillos.app.partida.MainButton
import ovejasyladrillos.app.partida.Ui
import ovejasyladrillos.app.partida.symmetricHorizontal
import ovejasyladrillos.app.version.Update
import ovejasyladrillos.app.version.UpdateDialog

/** Lo primero que se ve: entrar con Google o jugar sin cuenta. */
@Composable
internal fun LoginScreen(session: Session, update: Update?, onCloseUpdate: () -> Unit) {
    var updating by remember { mutableStateOf(false) }
    Box(Modifier.fillMaxSize().island().windowInsetsPadding(WindowInsets.safeDrawing.symmetricHorizontal()).padding(12.dp)) {
        Column(
            Modifier.align(Alignment.Center),
            verticalArrangement = Arrangement.spacedBy(18.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Row(
                Modifier.clearAndSetSemantics { contentDescription = "Ovejas y Ladrillos" },
                horizontalArrangement = Arrangement.spacedBy(24.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Image(painterResource(R.drawable.recurso_lana), null, Modifier.size(130.dp))
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Title("OVEJAS", 46.sp, Color.White)
                    Title("Y", 24.sp, Ui.Accent)
                    Title("LADRILLOS", 46.sp, Color.White)
                }
                Image(painterResource(R.drawable.recurso_arcilla), null, Modifier.size(130.dp))
            }
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                GoogleButton(session)
                MainButton("Jugar sin cuenta", session::playAsGuest, enabled = !session.isBusy)
            }
            Problem(session, Modifier.height(22.dp))
        }
        if (update != null) {
            MainButton(
                "Actualizar", { updating = true }, Modifier.align(Alignment.TopEnd),
                color = Ui.Blue, icon = R.drawable.icono_actualizar,
            )
        }
    }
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
internal fun GoogleButton(session: Session, modifier: Modifier = Modifier) {
    val activity = LocalActivity.current ?: return
    val scope = rememberCoroutineScope()
    MainButton(
        if (session.isBusy) "Entrando…" else "Entrar con Google", { scope.launch { session.signIn(activity) } },
        modifier, enabled = !session.isBusy, color = Color.White,
    )
}

/** Lo que no salió, si algo no salió. Lo lee solo el lector de pantalla. */
@Composable
internal fun Problem(session: Session, modifier: Modifier = Modifier) {
    Text(
        session.problem.orEmpty(), modifier.semantics { liveRegion = LiveRegionMode.Polite },
        color = Color.White, fontWeight = FontWeight.Bold, fontSize = 15.sp, lineHeight = 19.sp,
    )
}

@Composable
private fun Title(text: String, size: TextUnit, color: Color) = Text(
    text, color = color, fontWeight = FontWeight.Bold, fontFamily = PixelifySans, fontSize = size, lineHeight = size, maxLines = 1,
    style = TextStyle(shadow = Shadow(Color(0x730F172A), Offset(0f, 8f))),
)

/** El cielo y la loma de la maqueta. */
internal fun Modifier.island(): Modifier =
    background(Brush.linearGradient(listOf(Color(0xFF0284C7), Color(0xFF0E7490), Color(0xFF075985)))).drawBehind {
        val hill = Size(size.width * 1.2f, size.height * 0.6f)
        val corner = Offset(-size.width * 0.1f, size.height * 0.86f)
        drawOval(Color(0xFF6EE7B7), corner - Offset(0f, 4.dp.toPx()), hill)
        drawOval(Color(0xFF059669), corner, hill)
    }
