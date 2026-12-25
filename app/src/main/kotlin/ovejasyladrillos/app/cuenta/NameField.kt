package ovejasyladrillos.app.cuenta

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import ovejasyladrillos.app.Nunito
import ovejasyladrillos.app.partida.Ui
import ovejasyladrillos.core.Username

/** Donde se escribe un nombre de usuario. */
@Composable
internal fun NameField(
    value: TextFieldValue,
    onChange: (TextFieldValue) -> Unit,
    onDone: () -> Unit,
    modifier: Modifier = Modifier,
    hint: String = "",
) = BasicTextField(
    value,
    { if (it.text.length <= Username.MAX_LENGTH) onChange(it) },
    modifier.height(42.dp).semantics { contentDescription = "Nombre de usuario" },
    singleLine = true,
    textStyle = TextStyle(color = Color.White, fontFamily = Nunito, fontWeight = FontWeight.Bold, fontSize = 18.sp),
    cursorBrush = SolidColor(Ui.Accent),
    keyboardOptions = KeyboardOptions(autoCorrectEnabled = false, keyboardType = KeyboardType.Ascii, imeAction = ImeAction.Done),
    keyboardActions = KeyboardActions(onDone = { onDone() }),
) { text ->
    Box(
        Modifier.background(Ui.PanelLight, Ui.Shape).border(1.dp, Ui.Line, Ui.Shape).padding(horizontal = 12.dp),
        contentAlignment = Alignment.CenterStart,
    ) {
        if (value.text.isEmpty()) Text(hint, color = Ui.Faded, fontSize = 15.sp)
        text()
    }
}
