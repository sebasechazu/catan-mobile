package ovejasyladrillos.app.version

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import kotlinx.coroutines.delay
import ovejasyladrillos.app.partida.GameDialog
import ovejasyladrillos.app.partida.MainButton
import ovejasyladrillos.app.partida.Ui
import ovejasyladrillos.app.sala.OpenGame
import ovejasyladrillos.app.sala.leftText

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

/** Qué pasa con las partidas que ya empezaron. [until] es la hora del celular de quien lee. */
internal fun startedText(until: Long?, isOver: Boolean, zone: ZoneId = ZoneId.systemDefault()): String = when {
    isOver -> "Hasta que actualices no podés entrar a tus partidas por turnos ni a las que están en pausa."
    until == null -> "Las partidas que ya empezaste se pueden seguir por unos días."
    else -> "Las partidas que ya empezaste se pueden seguir hasta el ${UNTIL.format(Instant.ofEpochMilli(until).atZone(zone))}."
}

private val UNTIL = DateTimeFormatter.ofPattern("d/M 'a las' H:mm")

/**
 * Para jugar online hace falta la versión nueva. [update] falta si no se pudo leer cuál es. Si [isOver], ya no se puede
 * seguir lo empezado, y [turn] es la partida que espera a la persona, si hay.
 */
@Composable
internal fun OutdatedDialog(update: Update?, isOver: Boolean, turn: OpenGame?, time: () -> Long, onClose: () -> Unit) {
    val browser = LocalUriHandler.current
    val url = update?.apkUrl ?: Update.DOWNLOADS
    var failed by remember { mutableStateOf(false) }
    GameDialog("Hace falta actualizar", onDismiss = onClose) {
        Text(
            if (failed) "No se pudo abrir el navegador. La descarga está en $url"
            else "Para jugar online todos necesitan la misma versión" + (update?.let { ", la ${it.name}" } ?: "") + ". " + startedText(update?.until, isOver) + " Contra la compu se juega igual.",
            Modifier.width(440.dp), color = Color.White, fontWeight = FontWeight.Bold, fontSize = 16.sp, lineHeight = 21.sp,
        )
        val endsAt = turn?.game?.turn?.endsAt
        if (isOver && turn != null && endsAt != null) {
            val left by produceState(endsAt - time(), endsAt) {
                while (true) {
                    delay(10_000)
                    value = endsAt - time()
                }
            }
            Text(
                "${turn.title}: ${turn.label.lowercase()}. El reloj sigue corriendo: quedan ${leftText(left)}.",
                Modifier.width(440.dp), color = Ui.Accent, fontWeight = FontWeight.Bold, fontSize = 15.sp, lineHeight = 20.sp,
            )
        }
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            MainButton("Ahora no", onClose, primary = false)
            MainButton("Actualizar", { if (runCatching { browser.openUri(url) }.isSuccess) onClose() else failed = true })
        }
    }
}
