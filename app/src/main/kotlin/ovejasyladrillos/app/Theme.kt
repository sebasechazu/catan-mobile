package ovejasyladrillos.app

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.runtime.Composable
import androidx.compose.ui.text.ExperimentalTextApi
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontVariation
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp

// Cada archivo trae todos los grosores: hay que pedirle el que va, o dibuja el más fino.
@OptIn(ExperimentalTextApi::class)
private fun font(file: Int, weight: FontWeight) =
    Font(file, weight, variationSettings = FontVariation.Settings(FontVariation.weight(weight.weight)))

/** Para los títulos. */
val PixelifySans = FontFamily(font(R.font.pixelify_sans, FontWeight.Bold))

/** Para todo lo demás. */
val Nunito = FontFamily(
    listOf(FontWeight.Normal, FontWeight.Bold, FontWeight.Black).map { font(R.font.nunito, it) },
)

private fun TextStyle.nunito() = copy(fontFamily = Nunito, letterSpacing = 0.sp)

@Composable
fun GameTheme(content: @Composable () -> Unit) {
    val base = Typography()
    // Los textos sueltos usan bodyLarge, y los botones, labelLarge.
    val typography = base.copy(bodyLarge = base.bodyLarge.nunito(), labelLarge = base.labelLarge.nunito())
    MaterialTheme(typography = typography, content = content)
}
