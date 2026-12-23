package ovejasyladrillos.app.tablero

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Typeface

const val LABEL_GRID = 4

/** Lo que dice cada celda de la textura, de izquierda a derecha y de arriba a abajo. */
val LABELS = listOf("2", "3", "4", "5", "6", "8", "9", "10", "11", "12", "3:1", "WOOD", "BRICK", "WOOL", "GRAIN", "ORE")

// Provisorio: los puertos especiales llevan el nombre; los dibujos de recursos van en la etapa 1.
private val PORT_NAMES =
    mapOf("WOOD" to "Madera", "BRICK" to "Arcilla", "WOOL" to "Lana", "GRAIN" to "Cereal", "ORE" to "Mineral")

fun labelAtlas(font: Typeface): Bitmap {
    val cell = 256
    val bitmap = Bitmap.createBitmap(cell * LABEL_GRID, cell * LABEL_GRID, Bitmap.Config.ARGB_8888)
    val canvas = Canvas(bitmap)
    canvas.drawColor(0xFFFFF4DA.toInt())
    val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        typeface = font
        fontVariationSettings = "'wght' 900"
        textAlign = Paint.Align.CENTER
    }
    LABELS.forEachIndexed { i, label ->
        val x = (i % LABEL_GRID + 0.5f) * cell
        val y = (i / LABEL_GRID + 0.5f) * cell
        val number = label.toIntOrNull()
        paint.color = if (number == 6 || number == 8) 0xFFC8102E.toInt() else 0xFF2B2B33.toInt()
        when {
            number != null -> {
                paint.textSize = 140f
                canvas.drawText(label, x, y + 32, paint)
                // Un punto por cada forma de sacarlo con dos dados.
                val dots = 6 - kotlin.math.abs(7 - number)
                repeat(dots) { canvas.drawCircle(x + (it - (dots - 1) / 2f) * 24, y + 68, 9f, paint) }
            }
            label == "3:1" -> {
                paint.textSize = 100f
                canvas.drawText(label, x, y + 36, paint)
            }
            else -> {
                paint.textSize = 84f
                canvas.drawText("2:1", x, y - 4, paint)
                paint.textSize = 48f
                canvas.drawText(PORT_NAMES.getValue(label), x, y + 56, paint)
            }
        }
    }
    return bitmap
}
