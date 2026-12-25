package ovejasyladrillos.app.partida

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.input.InputTransformation
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.foundation.text.input.clearText
import androidx.compose.foundation.text.input.maxLength
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import ovejasyladrillos.app.Nunito
import ovejasyladrillos.app.R
import ovejasyladrillos.core.Chat

/** Con su descripción para quien usa un lector de pantalla. */
private val EMOJIS = listOf("😂" to "risa", "😮" to "sorpresa", "😭" to "llanto", "😡" to "enojo", "👍" to "bien", "🐑" to "oveja")

/** El chat: lo último que se dijo, las frases y los emojis de un toque, y dónde escribir. [names] son los de cada lugar. */
@Composable
internal fun ColumnScope.ChatPanel(chat: GameChat, names: List<String>, draft: TextFieldState) {
    LaunchedEffect(chat.unread) { chat.markRead() }
    val sendDraft = { if (chat.say(draft.text.toString())) draft.clearText() }
    ChatMessages(chat, names, Modifier.weight(1f))
    chat.problem?.let { Text(it, color = Ui.Accent, fontWeight = FontWeight.Bold, fontSize = 12.sp, lineHeight = 15.sp) }
    if (!isTyping()) {
        for (row in Chat.PHRASES.chunked(2)) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                // Cada una ocupa según su largo.
                for (phrase in row) QuickButton(phrase, phrase, Modifier.weight(phrase.length + 3f)) { chat.say(phrase) }
            }
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            for ((emoji, name) in EMOJIS) QuickButton(emoji, "Mandar $name", Modifier.weight(1f), size = 17) { chat.say(emoji) }
        }
    }
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
        MessageField(draft, sendDraft)
        IconButton(R.drawable.icono_enviar, "Enviar", withClick(sendDraft))
    }
}

/** Con el teclado abierto solo queda lugar para los mensajes y lo que se escribe. */
@Composable
internal fun isTyping(): Boolean = WindowInsets.ime.getBottom(LocalDensity.current) > 0

/** Los que entran, con el más nuevo abajo. */
@Composable
private fun ChatMessages(chat: GameChat, names: List<String>, modifier: Modifier) {
    Box(modifier.fillMaxWidth().clipToBounds()) {
        if (chat.messages.isEmpty() && chat.unsent.isEmpty()) Body("Todavía nadie dijo nada.", Ui.Faded)
        Column(
            Modifier.wrapContentHeight(Alignment.Bottom, unbounded = true).fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(5.dp),
        ) {
            for (message in chat.messages.takeLast(SHOWN)) Message(message.seat, names[message.seat], message.text)
            for (mine in chat.unsent) {
                Message(
                    chat.me, names[chat.me], mine.text(), note = if (mine.failed) "No salió. Tocá para reintentar." else "Enviando…",
                    noteColor = if (mine.failed) Ui.Accent else Ui.Faded,
                    onClick = if (mine.failed) ({ chat.retry(mine) }) else null,
                )
            }
        }
    }
}

private fun Unsent.text() = request.text

@Composable
private fun Message(player: Int, name: String, text: String, note: String? = null, noteColor: Color = Ui.Faded, onClick: (() -> Unit)? = null) {
    Row(
        Modifier.fillMaxWidth().then(if (onClick != null) Modifier.clickable(onClick = withClick(onClick)) else Modifier).semantics(mergeDescendants = true) {},
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        PlayerBadge(player, 16.dp, Modifier.padding(top = 1.dp))
        Column {
            Text(name, color = Ui.Accent, fontWeight = FontWeight.Bold, fontSize = 12.sp, lineHeight = 15.sp, maxLines = 1)
            Text(text, color = Color.White, fontSize = 14.sp, lineHeight = 17.sp)
            if (note != null) Text(note, color = noteColor, fontWeight = FontWeight.Bold, fontSize = 12.sp, lineHeight = 15.sp)
        }
    }
}

@Composable
private fun QuickButton(text: String, description: String, modifier: Modifier, size: Int = 12, onClick: () -> Unit) {
    Box(
        modifier
            .height(30.dp)
            .clip(Ui.Shape)
            .background(Ui.PanelLight)
            .border(1.dp, Ui.Line, Ui.Shape)
            .clickable(onClick = withClick(onClick))
            .semantics { contentDescription = description },
        contentAlignment = Alignment.Center,
    ) { Text(text, color = Color.White, fontWeight = FontWeight.Bold, fontSize = size.sp, maxLines = 1, softWrap = false) }
}

/** Lo escrito queda en [draft] aunque se esconda el panel. */
@Composable
private fun RowScope.MessageField(draft: TextFieldState, onSend: () -> Unit) = BasicTextField(
    draft,
    Modifier.weight(1f).height(ICON_BUTTON).semantics { contentDescription = "Mensaje" },
    inputTransformation = InputTransformation.maxLength(Chat.MAX_LENGTH),
    lineLimits = TextFieldLineLimits.SingleLine,
    textStyle = TextStyle(color = Color.White, fontFamily = Nunito, fontWeight = FontWeight.Bold, fontSize = 15.sp),
    cursorBrush = SolidColor(Ui.Accent),
    keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences, imeAction = ImeAction.Send),
    onKeyboardAction = { onSend() },
    decorator = { text ->
        Box(
            Modifier.background(Ui.PanelLight, Ui.Shape).border(1.dp, Ui.Line, Ui.Shape).padding(horizontal = 10.dp),
            contentAlignment = Alignment.CenterStart,
        ) {
            if (draft.text.isEmpty()) Text("Escribir mensaje…", color = Ui.Faded, fontSize = 14.sp, maxLines = 1)
            text()
        }
    },
)

/** Más que esto no entra en la pantalla. */
private const val SHOWN = 15
