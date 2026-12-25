package io.github.tomiroba.kalitka.ui

import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath

/** An arch with the evening behind it. The door swings shut as [closed] goes from 0 to 1. */
@Composable
fun GateArt(closed: Float, modifier: Modifier = Modifier) = Canvas(modifier) {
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
        val band = size.height / Palette.dusk.size
        Palette.dusk.forEachIndexed { i, c -> drawRect(c, Offset(0f, i * band), Size(size.width, band + 1f)) }
        drawCircle(Palette.cream, w * 0.11f, Offset(size.width * 0.66f, size.height * 0.62f))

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
        drawPath(door, Palette.moss)
        val planks = 5
        for (i in 1 until planks) {
            val k = i / planks.toFloat()
            drawLine(Palette.ground.copy(alpha = 0.55f), Offset(x(k), y(k, top, skew)), Offset(x(k), size.height), stroke * 0.22f)
        }
        for (rail in listOf(0.48f, 0.8f)) {
            val r = size.height * rail
            drawLine(Palette.sage, Offset(x(0f), r), Offset(x(1f), r + skew * (0.6f - rail)), stroke * 0.5f)
        }
        drawCircle(Palette.gold, stroke * 0.42f, Offset(x(0.86f), size.height * 0.64f))
    }
    drawPath(arch, Palette.sage, style = Stroke(stroke, cap = StrokeCap.Round))
}
