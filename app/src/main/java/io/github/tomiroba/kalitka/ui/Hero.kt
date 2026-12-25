package io.github.tomiroba.kalitka.ui

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Paint
import android.graphics.PorterDuff
import android.graphics.PorterDuffXfermode
import android.graphics.Typeface
import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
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
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import io.github.tomiroba.kalitka.R
import io.github.tomiroba.kalitka.core.Budget
import io.github.tomiroba.kalitka.core.HeroId
import java.util.Locale
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/*
 * The picture of the time left today. To add one: a HeroId, its name in SettingsScreen,
 * and a branch in drawHero. Everything is drawn in a square of 200 units.
 */

/** What is written on the picture, prepared outside of drawing. */
data class HeroText(val number: String, val caption: String)

fun heroText(context: Context, left: Int?) = when {
    left == null -> HeroText("∞", context.getString(R.string.left_unlimited))
    left < 60 -> HeroText("$left", context.getString(R.string.left_minutes))
    else -> HeroText("%d:%02d".format(Locale.ROOT, left / 60, left % 60), context.getString(R.string.left_hours))
}

/** [spent] and [phase] are read while drawing only, so a moving picture costs no recomposition. */
@Composable
fun Hero(hero: HeroId, spent: () -> Float, left: Int?, modifier: Modifier = Modifier, phase: () -> Float = { 0.3f }) {
    val context = LocalContext.current
    val text = remember(left, context) { heroText(context, left) }
    val colors = Palette.current
    Canvas(modifier) { drawHero(hero, spent(), text, colors, phase()) }
}

/** The same picture as a bitmap, for the widget. */
fun heroBitmap(context: Context, hero: HeroId, budget: Budget, colors: Colors, side: Int): Bitmap {
    val image = ImageBitmap(side, side)
    val size = Size(side.toFloat(), side.toFloat())
    CanvasDrawScope().draw(Density(1f), LayoutDirection.Ltr, GraphicsCanvas(image), size) {
        drawHero(hero, budget.spent, heroText(context, budget.left), colors, 0.3f)
    }
    return image.asAndroidBitmap()
}

fun DrawScope.drawHero(hero: HeroId, spent: Float, text: HeroText, colors: Colors, t: Float) {
    val unit = minOf(size.width, size.height) / 200
    translate((size.width - 200 * unit) / 2, (size.height - 200 * unit) / 2) {
        scale(unit, unit, Offset.Zero) {
            val s = spent.coerceIn(0f, 1f)
            when (hero) {
                HeroId.CANDLE -> candle(s, colors, t)
                HeroId.ECLIPSE -> eclipse(s, colors, t)
                HeroId.WATER -> water(s, text, colors, t)
            }
        }
    }
}

private fun DrawScope.oval(x: Float, y: Float, rx: Float, ry: Float, color: Color) = drawOval(color, Offset(x - rx, y - ry), Size(rx * 2, ry * 2))

private fun DrawScope.candle(s: Float, c: Colors, t: Float) {
    val wax = if (c.light) c.sage else Palette.skyText
    val shade = Color.Black.copy(alpha = 0.10f)
    val foot = 178f
    val top = foot - (12f + 90f * (1 - s))
    val lit = s < 0.995f
    // The flame weakens over the last fifth of the time.
    val power = if (lit) 0.45f + 0.55f * ((1 - s) / 0.2f).coerceIn(0f, 1f) else 0f
    val sway = 1.6f * turn(41, t) + 1.1f * turn(67, t, 0.3f) + 1.5f * turn(9, t, 0.6f)

    if (lit) {
        val breath = 2f * turn(23, t)
        drawCircle(c.gold.copy(alpha = 0.07f), (52 + breath) * power, Offset(100f, top - 22))
        drawCircle(c.gold.copy(alpha = 0.12f), (34 + breath / 2) * power, Offset(100f, top - 22))
    }
    // The dish, and on it the wax that has already melted.
    oval(100f, foot + 5, 54f, 10f, c.moss)
    oval(100f, foot + 2, 24f + 20f * s, 5.5f + 2f * s, wax)
    oval(100f, foot + 2, 24f + 20f * s, 5.5f + 2f * s, shade)

    drawRect(wax, Offset(79f, top), Size(42f, foot - top))
    oval(100f, foot, 21f, 5.5f, wax)
    drawRect(shade, Offset(109f, top), Size(12f, foot - top))
    oval(100f, top, 21f, 5.5f, wax)
    oval(100f, top, 21f, 5.5f, shade)
    oval(100f, top + 0.6f, 15f, 3.6f, shade)
    // Drips run down as the day goes on, but never past the foot.
    for ((x, length) in listOf(84f to 44f, 93f to 24f, 114f to 62f)) {
        val end = minOf(foot, top + 8 + length * (0.25f + 0.75f * s))
        drawLine(wax, Offset(x, top + 3), Offset(x, end), 6.5f, StrokeCap.Round)
    }

    drawLine(if (c.light) c.cream else Color(0xFF6B5648), Offset(100f, top), Offset(100f + sway * 0.2f * power, top - 9), 2.6f, StrokeCap.Round)
    if (lit) {
        fun tongue(width: Float, height: Float, color: Color) {
            val w = width * power
            val h = height * power + sway * 0.6f
            val tip = Offset(100f + sway, top - 8 - h)
            drawPath(Path().apply {
                moveTo(tip.x, tip.y)
                cubicTo(100 + w * 0.5f, tip.y + h * 0.4f, 100 + w * 1.5f, top - 7, 100f, top - 4)
                cubicTo(100 - w * 1.5f, top - 7, 100 - w * 0.5f, tip.y + h * 0.4f, tip.x, tip.y)
                close()
            }, color)
        }
        tongue(11f, 36f, c.clay)
        tongue(8f, 26f, c.gold)
        tongue(4f, 13f, Palette.skyText)
    } else {
        for (i in 0 until 18) {
            val p = frac(5 * t + i / 18f)
            val x = 100 + sin(p * 7f) * 15 * p + 6 * p * turn(3, t)
            drawCircle(c.muted.copy(alpha = 0.26f * (1 - p) * (p * 8).coerceAtMost(1f)), 2 + p * 8, Offset(x, top - 10 - p * 120))
        }
    }
}

private fun DrawScope.eclipse(s: Float, c: Colors, t: Float) {
    val middle = Offset(100f, 100f)
    val total = s * s * s * s
    val rays = 30
    for (i in 0 until rays) {
        // Two steps per loop put every ray where another one was, and the length depends on the place, not the ray.
        val angle = (i + 2 * t) / rays * 2 * PI.toFloat()
        val length = 5 + (17 + 13 * sin(3 * angle) * cos(2 * angle) + 5 * turn(6, t)) * total
        val way = Offset(cos(angle), sin(angle))
        drawLine(c.gold.copy(alpha = 0.28f + 0.55f * total), middle + way * 59f, middle + way * (59f + length), 2.2f, StrokeCap.Round)
    }
    drawCircle(c.gold.copy(alpha = 0.18f), 55.5f + turn(8, t), middle)
    drawCircle(c.gold, 50f, middle)
    val disc = Path().apply { addOval(Rect(middle, 50.3f)) }
    val moon = Offset(100 + (1 - s) * 104, 100 - (1 - s) * 30)
    clipPath(disc) {
        drawCircle(if (c.light) c.cream else c.ground, 48.5f, moon)
        drawCircle(c.moss.copy(alpha = 0.35f), 8f, moon + Offset(-14f, -12f))
        drawCircle(c.moss.copy(alpha = 0.25f), 5f, moon + Offset(16f, 10f))
        drawCircle(c.moss.copy(alpha = 0.25f), 3.5f, moon + Offset(-6f, 20f))
    }
}

private fun DrawScope.water(s: Float, text: HeroText, c: Colors, t: Float) {
    val canvas = drawContext.canvas.nativeCanvas
    val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        typeface = Typeface.create(Typeface.SERIF, Typeface.BOLD)
        textAlign = Paint.Align.CENTER
        textSize = 128f
    }
    paint.textSize = minOf(128f, 128f * 184f / paint.measureText(text.number))
    val bounds = android.graphics.Rect().also { paint.getTextBounds(text.number, 0, text.number.length, it) }
    val base = 92f - bounds.exactCenterY()
    val top = base + bounds.top
    val height = bounds.height().toFloat()

    // The empty glass first, then water that stays only inside the digits.
    paint.color = (if (c.light) c.muted.copy(alpha = 0.35f) else c.moss).toArgb()
    canvas.drawText(text.number, 100f, base, paint)
    val layer = canvas.saveLayer(0f, 0f, 200f, 200f, null)
    // Until the very end at least a little water stays on the bottom.
    val level = top - 6 + (height + 12) * if (s < 1f) minOf(s, 0.88f) else 1f
    fun surface(color: Color, lift: Float, speed: Int) {
        val path = Path().apply {
            moveTo(0f, 200f)
            for (x in 0..200 step 4) lineTo(x.toFloat(), level + lift + 4 * sin(x * 0.05f + 2 * PI.toFloat() * speed * t))
            lineTo(200f, 200f)
            close()
        }
        drawPath(path, color)
    }
    surface(c.sage.copy(alpha = 0.5f), 0f, 9)
    surface(c.sage, 5f, -11)
    for (i in 0 until 10) {
        val p = frac(dice(i, 1) + 5 * t)
        val y = base + 6 - p * (base + 6 - level)
        drawCircle(c.ground.copy(alpha = 0.3f * fade(p)), 1.5f + 2.6f * dice(i, 3), Offset(20 + 160 * dice(i, 2), y))
    }
    paint.xfermode = PorterDuffXfermode(PorterDuff.Mode.DST_IN)
    paint.color = android.graphics.Color.BLACK
    // DST_IN has to reach the whole layer, not just the pixels under the glyphs.
    val mask = canvas.saveLayer(0f, 0f, 200f, 200f, Paint().apply { xfermode = paint.xfermode })
    paint.xfermode = null
    canvas.drawText(text.number, 100f, base, paint)
    canvas.restoreToCount(mask)
    canvas.restoreToCount(layer)

    paint.typeface = Typeface.DEFAULT
    paint.textSize = 17f
    paint.color = c.muted.toArgb()
    canvas.drawText(text.caption, 100f, 178f, paint)
}
