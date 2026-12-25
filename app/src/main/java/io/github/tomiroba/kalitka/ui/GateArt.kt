package io.github.tomiroba.kalitka.ui

import android.graphics.Bitmap
import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Canvas as GraphicsCanvas
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.graphics.drawscope.CanvasDrawScope
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection

/** An arch with the evening behind it. The door swings shut as [closed] goes from 0 to 1. */
@Composable
fun GateArt(closed: Float, modifier: Modifier = Modifier, colors: Colors = Palette.current) = Canvas(modifier) { drawGate(closed, colors) }

/** The same picture as a bitmap, for the widget. */
fun gateBitmap(closed: Float, colors: Colors, width: Int, height: Int): Bitmap {
    val image = ImageBitmap(width, height)
    CanvasDrawScope().draw(Density(1f), LayoutDirection.Ltr, GraphicsCanvas(image), Size(width.toFloat(), height.toFloat())) { drawGate(closed, colors) }
    return image.asAndroidBitmap()
}

private fun DrawScope.drawGate(closed: Float, colors: Colors) {
    val stroke = size.width * 0.065f
    val inset = stroke / 2
    val w = size.width - stroke
    val h = size.height - stroke
    val arch = Path().apply {
        moveTo(inset, inset + h)
        lineTo(inset, inset + w / 2)
        arcTo(Rect(Offset(inset, inset), Size(w, w)), 180f, 180f, false)
        lineTo(inset + w, inset + h)
        close()
    }
    clipPath(arch) {
        val band = size.height / colors.dusk.size
        colors.dusk.forEachIndexed { i, c -> drawRect(c, Offset(0f, i * band), Size(size.width, band + 1f)) }
        drawCircle(Palette.skyText, w * 0.11f, Offset(size.width * 0.66f, size.height * 0.62f))

        // The door hangs on the left post; perspective pulls its free edge in as it opens.
        val f = closed.coerceIn(0f, 1f)
        val doorW = w * (0.2f + 0.8f * f)
        val skew = h * 0.1f * (1 - f)
        val top = size.height * 0.36f
        fun x(k: Float) = inset + doorW * k
        fun y(k: Float, base: Float, lean: Float) = base + lean * k
        val door = Path().apply {
            moveTo(x(0f), top); lineTo(x(1f), y(1f, top, skew))
            lineTo(x(1f), size.height + skew); lineTo(x(0f), size.height); close()
        }
        drawPath(door, colors.moss)
        val planks = 5
        for (i in 1 until planks) {
            val k = i / planks.toFloat()
            drawLine(Color.Black.copy(alpha = 0.4f), Offset(x(k), y(k, top, skew)), Offset(x(k), size.height), stroke * 0.22f)
        }
        for (rail in listOf(0.48f, 0.8f)) {
            val r = size.height * rail
            drawLine(colors.sage, Offset(x(0f), r), Offset(x(1f), r + skew * (0.6f - rail)), stroke * 0.5f)
        }
        drawCircle(colors.gold, stroke * 0.42f, Offset(x(0.86f), size.height * 0.64f))
    }
    drawPath(arch, colors.sage, style = Stroke(stroke, cap = StrokeCap.Round))
}
