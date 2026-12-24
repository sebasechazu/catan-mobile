package ovejasyladrillos.app.version

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import ovejasyladrillos.app.partida.GameDialog
import ovejasyladrillos.app.partida.MainButton
import ovejasyladrillos.app.partida.Ui

/** Qué trae la versión nueva y cómo se instala. [onLater] saca el aviso hasta que se vuelva a abrir la app. */
@Composable
internal fun UpdateDialog(update: Update, onLater: () -> Unit, onClose: () -> Unit) {
    val browser = LocalUriHandler.current
    var failed by remember { mutableStateOf(false) }
    GameDialog("Versión ${update.name}", onDismiss = onLater) {
        Text(
            update.notes, Modifier.width(440.dp),
            color = Color.White, fontWeight = FontWeight.Bold, fontSize = 16.sp, lineHeight = 21.sp,
            maxLines = 6, overflow = TextOverflow.Ellipsis,
        )
        Text(
            if (failed) "No se pudo abrir el navegador. La descarga está en ${update.apkUrl}"
            else "Se baja con el navegador y se instala encima de esta. Tu partida y tu perfil quedan como están.",
            Modifier.width(440.dp), color = Ui.Faded, fontSize = 14.sp, lineHeight = 18.sp,
        )
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            MainButton("Más tarde", onLater, primary = false)
            MainButton("Descargar", {
                // Tira un error si no hay con qué abrirla.
                if (runCatching { browser.openUri(update.apkUrl) }.isSuccess) onClose() else failed = true
            })
        }
    }
}
