package ovejasyladrillos.app

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.text.ExperimentalTextApi
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontVariation
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.sp
import kotlin.math.min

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

// La pantalla que las ventanas del juego necesitan para entrar enteras.
private const val MIN_WIDTH = 800f
private const val MIN_HEIGHT = 411f

/**
 * Las medidas salen del tamaño de la pantalla y no de los ajustes de letra y de visualización del celular:
 * así el juego se ve igual en todos y nada se corta.
 */
internal fun gameDensity(widthPx: Int, heightPx: Int) =
    Density(density = min(widthPx / MIN_WIDTH, heightPx / MIN_HEIGHT), fontScale = 1f)

@Composable
fun GameTheme(content: @Composable () -> Unit) {
    val base = Typography()
    // Los textos sueltos usan bodyLarge, y los botones, labelLarge.
    val typography = base.copy(bodyLarge = base.bodyLarge.nunito(), labelLarge = base.labelLarge.nunito())
    val window = LocalWindowInfo.current.containerSize
    // Al arrancar puede no haber tamaño todavía.
    val density = if (window.width > 0 && window.height > 0) gameDensity(window.width, window.height) else LocalDensity.current
    CompositionLocalProvider(LocalDensity provides density) {
        MaterialTheme(typography = typography, content = content)
    }
}
