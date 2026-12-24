package ovejasyladrillos.app.tablero

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import ovejasyladrillos.core.Resource

const val LABEL_GRID = 4

/** Lo que dice cada celda de la textura, de izquierda a derecha y de arriba a abajo. */
val LABELS = listOf("2", "3", "4", "5", "6", "8", "9", "10", "11", "12")

fun labelAtlas(font: Typeface): Bitmap {
    val cell = 256
    val bitmap = Bitmap.createBitmap(cell * LABEL_GRID, cell * LABEL_GRID, Bitmap.Config.ARGB_8888)
    val canvas = Canvas(bitmap)
    canvas.drawColor(PAPER)
    val paint = boldPaint(font)
    LABELS.forEachIndexed { i, label ->
        val x = (i % LABEL_GRID + 0.5f) * cell
        val y = (i / LABEL_GRID + 0.5f) * cell
        val number = label.toInt()
        paint.color = if (number == 6 || number == 8) 0xFFC8102E.toInt() else INK
        paint.textSize = 140f
        canvas.drawText(label, x, y + 32, paint)
        // Un punto por cada forma de sacarlo con dos dados.
        val dots = 6 - kotlin.math.abs(7 - number)
        repeat(dots) { canvas.drawCircle(x + (it - (dots - 1) / 2f) * 24, y + 68, 9f, paint) }
    }
    return bitmap
}

/** Lo que cambia cada cartel de puerto, en el orden de la textura. El primero, cualquier recurso. */
val PORT_LABELS: List<Resource?> = listOf(null) + Resource.entries

const val PORT_COLUMNS = 2
const val PORT_ROWS = 3
const val PORT_CELL_WIDTH = 520
const val PORT_CELL_HEIGHT = 256

// Lo que ocupan las cifras y el dibujo, y el aire que los rodea, que es el mismo en todos los carteles.
private const val PORT_TEXT = 232
private const val PORT_ICON = 188
private const val PORT_GAP = 26
private const val PORT_MARGIN = 36

/** El ancho de cada cartel en la textura, centrado en su celda: sin dibujo es más angosto. */
fun portLabelWidth(resource: Resource?): Int =
    PORT_TEXT + 2 * PORT_MARGIN + if (resource == null) 0 else PORT_GAP + PORT_ICON

/** Los carteles de los puertos: el cambio en grande y el dibujo del recurso, que da [image]. */
fun portAtlas(font: Typeface, image: (Resource) -> Bitmap): Bitmap {
    val bitmap = Bitmap.createBitmap(PORT_CELL_WIDTH * PORT_COLUMNS, PORT_CELL_HEIGHT * PORT_ROWS, Bitmap.Config.ARGB_8888)
    val canvas = Canvas(bitmap)
    canvas.drawColor(PAPER)
    val paint = boldPaint(font).apply { color = INK }
    paint.textSize = 174f
    PORT_LABELS.forEachIndexed { i, resource ->
        val text = if (resource == null) "3:1" else "2:1"
        val left = (i % PORT_COLUMNS + 0.5f) * PORT_CELL_WIDTH - portLabelWidth(resource) / 2f + PORT_MARGIN
        val middle = (i / PORT_COLUMNS + 0.5f) * PORT_CELL_HEIGHT
        canvas.drawText(text, left + PORT_TEXT / 2f, middle + 62, paint)
        if (resource != null) {
            val x = left + PORT_TEXT + PORT_GAP
            val place = RectF(x, middle - PORT_ICON / 2f, x + PORT_ICON, middle + PORT_ICON / 2f)
            canvas.drawBitmap(image(resource), null, place, Paint(Paint.FILTER_BITMAP_FLAG))
        }
    }
    return bitmap
}

private const val INK = 0xFF2B2B33.toInt()
private const val PAPER = 0xFFFFF4DA.toInt()

private fun boldPaint(font: Typeface) = Paint(Paint.ANTI_ALIAS_FLAG).apply {
    typeface = font
    fontVariationSettings = "'wght' 900"
    textAlign = Paint.Align.CENTER
}
