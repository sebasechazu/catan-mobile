package ovejasyladrillos.app

import androidx.compose.foundation.layout.Box
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.text.ExperimentalTextApi
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontVariation
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.constrainHeight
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

// Sin letras pegadas: en Pixelify Sans, "fi" se lee como una A.
private fun TextStyle.nunito() = copy(fontFamily = Nunito, letterSpacing = 0.sp, fontFeatureSettings = "\"liga\" 0")

// La pantalla que las ventanas del juego necesitan para entrar enteras.
private const val MIN_WIDTH = 800f
private const val MIN_HEIGHT = 411f

/** Lo que crece la letra grande. Con más, las ventanas del juego dejan de entrar sin scroll. */
internal const val LARGE_TEXT = 1.15f

/**
 * Las medidas salen del tamaño de la pantalla y no de los ajustes de letra y de visualización del celular:
 * así el juego se ve igual en todos y nada se corta.
 */
internal fun gameDensity(widthPx: Int, heightPx: Int, isTextLarge: Boolean = false) =
    Density(min(widthPx / MIN_WIDTH, heightPx / MIN_HEIGHT), fontScale = if (isTextLarge) LARGE_TEXT else 1f)

/** Lo más chica que puede quedar la letra para que algo entre. */
private const val SMALLEST_TEXT = 0.85f
private const val TEXT_STEP = 0.05f

/**
 * Si [content] no entra a lo alto, le achica la letra lo justo para que entre: en el juego no hay scroll.
 * Adentro no puede haber nada que se estire a lo alto.
 */
@Composable
internal fun FitText(content: @Composable () -> Unit) {
    val base = LocalDensity.current
    var scale by remember(base) { mutableFloatStateOf(base.fontScale) }
    CompositionLocalProvider(LocalDensity provides Density(base.density, scale)) {
        Box(
            Modifier.layout { measurable, constraints ->
                val placeable = measurable.measure(constraints.copy(minHeight = 0, maxHeight = Constraints.Infinity))
                val fits = placeable.height <= constraints.maxHeight || scale <= SMALLEST_TEXT
                if (!fits) scale -= TEXT_STEP
                layout(placeable.width, constraints.constrainHeight(placeable.height)) {
                    // Que no se vea un instante cortado mientras encuentra la medida.
                    if (fits) placeable.place(0, 0)
                }
            },
        ) { content() }
    }
}

@Composable
fun GameTheme(isTextLarge: Boolean = false, content: @Composable () -> Unit) {
    val base = Typography()
    // Los textos sueltos usan bodyLarge, y los botones, labelLarge.
    val typography = base.copy(bodyLarge = base.bodyLarge.nunito(), labelLarge = base.labelLarge.nunito())
    val window = LocalWindowInfo.current.containerSize
    // Al arrancar puede no haber tamaño todavía.
    val density = if (window.width > 0 && window.height > 0) gameDensity(window.width, window.height, isTextLarge) else LocalDensity.current
    CompositionLocalProvider(LocalDensity provides density) {
        MaterialTheme(typography = typography, content = content)
    }
}
