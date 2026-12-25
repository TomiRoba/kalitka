package io.github.tomiroba.kalitka.ui

import android.graphics.Bitmap
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Canvas as GraphicsCanvas
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.graphics.drawscope.CanvasDrawScope
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import androidx.lifecycle.compose.LifecycleStartEffect

/**
 * The gate from the launcher icon with the sun behind it. The sun is the time left:
 * it sinks as [spent] goes from 0 to 1 and is down once the limit is reached.
 *
 * [open] swings the two leaves apart. [entrance] is the opening animation, over at 1.
 */
@Composable
fun GateArt(
    spent: Float,
    modifier: Modifier = Modifier,
    colors: Colors = Palette.current,
    open: Float = 0f,
    entrance: () -> Float = { 1f },
) = Canvas(modifier) { drawGate(spent, colors, open, entrance()) }

/** Runs from 0 to 1 once every time the screen comes into view. */
@Composable
fun rememberEntrance(millis: Int): () -> Float {
    val progress = remember { Animatable(0f) }
    var visits by remember { mutableIntStateOf(0) }
    LifecycleStartEffect(Unit) { visits++; onStopOrDispose { } }
    LaunchedEffect(visits) {
        progress.snapTo(0f)
        progress.animateTo(1f, tween(millis, easing = LinearEasing))
    }
    return { progress.value }
}

/** The same picture as a bitmap, for the widget. */
fun gateBitmap(spent: Float, colors: Colors, side: Int): Bitmap {
    val image = ImageBitmap(side, side)
    CanvasDrawScope().draw(Density(1f), LayoutDirection.Ltr, GraphicsCanvas(image), Size(side.toFloat(), side.toFloat())) { drawGate(spent, colors) }
    return image.asAndroidBitmap()
}

/** Progress of a part that lives between [from] and [to] of the whole animation. */
private fun part(t: Float, from: Float, to: Float) = ((t - from) / (to - from)).coerceIn(0f, 1f)
private fun easeOut(t: Float) = 1 - (1 - t) * (1 - t) * (1 - t)

/** Shoots a little past the end and settles, like a board pushed into the ground. */
private fun spring(t: Float): Float = 1 + 2.4f * (t - 1) * (t - 1) * (t - 1) + 1.4f * (t - 1) * (t - 1)

// The drawing lives in a square of 100 units.
private const val GROUND = 96f
private const val LEFT = 18f
private const val BOARD = 13f
private const val STEP = 17f
private val tops = listOf(36f, 26f, 26f, 36f)

fun DrawScope.drawGate(spent: Float, colors: Colors, open: Float = 0f, entrance: Float = 1f) {
    val unit = minOf(size.width, size.height) / 100
    val boards = if (colors.light) colors.sage else Palette.skyText
    val rails = if (colors.light) colors.moss else colors.sage
    translate((size.width - 100 * unit) / 2, (size.height - 100 * unit) / 2) {
        scale(unit, unit, Offset.Zero) {
            // Everything comes out of the ground.
            clipRect(-20f, -20f, 120f, GROUND) {
                // Slow at first, then quickly below the ground as the limit runs out.
                val gone = spent.coerceIn(0f, 1f)
                val rest = 21f + 43f * gone + 54f * gone * gone * gone * gone
                val sun = GROUND + 18f + (rest - GROUND - 18f) * easeOut(part(entrance, 0.35f, 1f))
                drawCircle(colors.gold.copy(alpha = 0.16f), 21f, Offset(50f, sun))
                drawCircle(colors.gold, 16f, Offset(50f, sun))

                for (side in 0..1) {
                    // Each leaf turns on its outer post, so from the front it only gets narrower.
                    val hinge = if (side == 0) LEFT - 3 else 100 - LEFT + 3
                    scale(1 - 0.68f * open.coerceIn(0f, 1f), 1f, Offset(hinge, GROUND)) {
                        val reach = 35f * easeOut(part(entrance, 0.3f, 0.6f))
                        val x = if (side == 0) hinge else hinge - reach
                        for (y in listOf(48f, 74f)) drawRect(rails, Offset(x, y), Size(reach, 8f))
                        for (i in side * 2..side * 2 + 1) board(boards, LEFT + i * STEP, tops[i], part(entrance, 0.07f * i, 0.07f * i + 0.4f))
                    }
                }
            }
        }
    }
}

private fun DrawScope.board(color: Color, x: Float, top: Float, grown: Float) {
    if (grown <= 0f) return
    val y = GROUND - (GROUND - top) * spring(grown)
    drawPath(
        Path().apply {
            moveTo(x, y + 7); lineTo(x + BOARD / 2, y); lineTo(x + BOARD, y + 7)
            // Longer than needed: the overshoot must not lift the board off the ground.
            lineTo(x + BOARD, GROUND + 20); lineTo(x, GROUND + 20); close()
        },
        color,
    )
}
