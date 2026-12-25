package io.github.tomiroba.kalitka.ui

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.BatteryManager
import android.os.PowerManager
import android.provider.Settings
import androidx.compose.animation.core.withInfiniteAnimationFrameMillis
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.tomiroba.kalitka.app
import io.github.tomiroba.kalitka.core.ThemeId
import kotlinx.coroutines.delay
import kotlin.math.PI
import kotlin.math.floor
import kotlin.math.sin

private const val LOOP_MS = 40_000L

/** About 30 frames a second is plenty for something this slow, and it spares the battery. */
private const val FRAME_MS = 28L

/** Whether pictures may move now: allowed in settings, and neither the battery nor Android asks for rest. */
@Composable
fun rememberMoving(): Boolean {
    val context = LocalContext.current
    val state by context.app.store.state.collectAsStateWithLifecycle()
    var calm by remember { mutableStateOf(true) }
    LifecycleResumeEffect(Unit) {
        val power = object : BroadcastReceiver() {
            override fun onReceive(c: Context, intent: Intent) { calm = wantsCalm(context) }
        }
        val changes = IntentFilter(Intent.ACTION_BATTERY_CHANGED).apply { addAction(PowerManager.ACTION_POWER_SAVE_MODE_CHANGED) }
        ContextCompat.registerReceiver(context, power, changes, ContextCompat.RECEIVER_NOT_EXPORTED)
        calm = wantsCalm(context)
        onPauseOrDispose { context.unregisterReceiver(power) }
    }
    return state.liveBackground && !calm
}

/** Goes from 0 to 1 over and over. Read it while drawing, and nothing recomposes from frame to frame. */
@Composable
fun rememberPhase(): () -> Float {
    val moving = rememberMoving()
    val phase = remember { mutableFloatStateOf(0.3f) }
    LaunchedEffect(moving) {
        while (moving) {
            withInfiniteAnimationFrameMillis { phase.floatValue = it % LOOP_MS / LOOP_MS.toFloat() }
            delay(FRAME_MS)
        }
    }
    return { phase.floatValue }
}

/** The living background of the current theme. With [sky] it is the evening of the session screen. */
@Composable
fun Backdrop(sky: Boolean = false) {
    val state by LocalContext.current.app.store.state.collectAsStateWithLifecycle()
    val phase = rememberPhase()
    val colors = Palette.current
    Canvas(Modifier.fillMaxSize()) { drawScene(state.theme, colors, phase(), sky) }
}

/** Below this charge the background stands still. */
private const val LOW_BATTERY = 20

fun wantsCalm(context: Context) =
    Settings.Global.getFloat(context.contentResolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f) == 0f ||
        context.getSystemService(PowerManager::class.java).isPowerSaveMode || batteryLow(context)

private fun batteryLow(context: Context): Boolean {
    // Sticky: Android answers at once with the latest known charge.
    val now = ContextCompat.registerReceiver(context, null, IntentFilter(Intent.ACTION_BATTERY_CHANGED), ContextCompat.RECEIVER_NOT_EXPORTED) ?: return false
    val level = now.getIntExtra(BatteryManager.EXTRA_LEVEL, -1)
    val full = now.getIntExtra(BatteryManager.EXTRA_SCALE, 100)
    return level >= 0 && level * 100 < LOW_BATTERY * full
}

/**
 * One frame of the scene. [t] runs from 0 to 1 and everything makes a whole number of turns
 * in that time, so the last frame flows into the first.
 */
fun DrawScope.drawScene(theme: ThemeId, c: Colors, t: Float, sky: Boolean) {
    if (sky) drawRect(Brush.verticalGradient(c.dusk)) else drawRect(c.ground)
    if (sky) {
        wave(c.dusk[2].copy(alpha = 0.35f), 0.80f, 0.035f, 1, 1, t, 0.1f)
        wave(Palette.skyText.copy(alpha = 0.18f), 0.89f, 0.03f, 1, -1, t, 0.55f)
    }
    when (theme) {
        ThemeId.FOREST -> {
            if (!sky) { firs(c.moss.copy(alpha = 0.22f), 0.13f, 7, t, 3); firs(c.moss.copy(alpha = 0.32f), 0.08f, 11, t, 40) }
            fireflies(c.gold, t)
        }
        ThemeId.LAVENDER -> {
            if (!sky) { wave(c.moss.copy(alpha = 0.22f), 0.88f, 0.02f, 1, 1, t, 0f); wave(c.moss.copy(alpha = 0.3f), 0.94f, 0.015f, 2, -1, t, 0.4f) }
            petals(if (sky) Palette.skyText else c.sage, t, 18)
        }
        ThemeId.SEA -> {
            if (!sky) {
                wave(c.moss.copy(alpha = 0.25f), 0.84f, 0.012f, 1, 3, t, 0f)
                wave(c.moss.copy(alpha = 0.35f), 0.89f, 0.010f, 2, -4, t, 0.3f)
                wave(c.sage.copy(alpha = 0.14f), 0.94f, 0.008f, 2, 6, t, 0.6f)
            }
            bubbles(if (sky) Palette.skyText else c.sage, t)
        }
        ThemeId.EMBER -> {
            if (!sky) {
                val glow = 0.16f + 0.05f * turn(3, t)
                drawRect(Brush.verticalGradient(0.6f to Color.Transparent, 1f to c.sage.copy(alpha = glow)))
            }
            sparks(c.gold, t)
        }
        ThemeId.NIGHT -> { stars(Palette.skyText, t); meteor(t, 0.18f, 0.75f, 0.10f); meteor(t, 0.68f, 0.40f, 0.28f) }
        ThemeId.PAPER -> {
            if (!sky) { wave(c.moss.copy(alpha = 0.16f), 0.87f, 0.02f, 1, 1, t, 0.2f); wave(c.moss.copy(alpha = 0.2f), 0.93f, 0.015f, 1, -1, t, 0.7f) }
            petals(if (sky) Palette.skyText else c.sage, t, 13)
        }
    }
}

private const val TAU = (2 * PI).toFloat()

/** A sine that makes [times] whole turns per loop. */
internal fun turn(times: Int, t: Float, shift: Float = 0f) = sin(TAU * (times * t + shift))
internal fun frac(x: Float) = x - floor(x)

/** A fixed pseudo-random number from 0 to 1, the same in every frame. */
internal fun dice(i: Int, salt: Int): Float = frac(sin(i * 127.1f + salt * 311.7f) * 4375.85f)

/** Invisible at both ends of a path, so a jump back to the start cannot be seen. */
internal fun fade(p: Float) = sin(PI.toFloat() * p).coerceIn(0f, 1f)

private fun DrawScope.wave(color: Color, level: Float, height: Float, crests: Int, speed: Int, t: Float, shift: Float) {
    val path = Path().apply {
        moveTo(0f, size.height)
        for (i in 0..48) {
            val x = i / 48f
            lineTo(x * size.width, size.height * (level + height * sin(TAU * (crests * x + speed * t + shift))))
        }
        lineTo(size.width, size.height)
        close()
    }
    drawPath(path, color)
}

private fun DrawScope.firs(color: Color, height: Float, count: Int, t: Float, salt: Int) {
    val step = size.width / count
    val path = Path()
    for (i in 0..count) {
        val x = i * step
        val h = size.height * height * (0.7f + 0.5f * dice(i, salt))
        val lean = 3.dp.toPx() * turn(4, t, dice(i, salt + 1) * 0.3f)
        path.moveTo(x - step * 0.62f, size.height)
        path.lineTo(x + lean, size.height - h)
        path.lineTo(x + step * 0.62f, size.height)
        path.close()
    }
    drawPath(path, color)
}

private fun DrawScope.fireflies(color: Color, t: Float) {
    for (i in 0 until 16) {
        val x = dice(i, 1) + 0.06f * turn(1 + i % 3, t, dice(i, 2)) + 0.02f * turn(5, t, dice(i, 3))
        val y = 0.3f + 0.66f * dice(i, 4) + 0.03f * turn(2 + i % 2, t, dice(i, 5))
        val glow = (0.5f + 0.5f * turn(5 + i % 4, t, dice(i, 6))).let { it * it }
        val at = Offset(x * size.width, y * size.height)
        drawCircle(color.copy(alpha = 0.10f * glow), 9.dp.toPx(), at)
        drawCircle(color.copy(alpha = 0.65f * glow), 1.7.dp.toPx(), at)
    }
}

private fun DrawScope.petals(color: Color, t: Float, count: Int) {
    for (i in 0 until count) {
        val p = frac(dice(i, 1) + (1 + i % 2) * t)
        val x = dice(i, 2) + 0.12f * (p - 0.5f) + 0.05f * turn(2 + i % 3, t, dice(i, 3))
        val at = Offset(x * size.width, (p * 1.1f - 0.05f) * size.height)
        val long = (10 + 9 * dice(i, 4)).dp.toPx()
        // A flat petal turning in the air: its width swings while it rotates.
        val wide = long * (0.22f + 0.2f * (1 + turn(3 + i % 3, t, dice(i, 5))) / 2)
        rotate(360f * (dice(i, 6) + (1 + i % 2) * t), at) {
            drawOval(color.copy(alpha = 0.42f * fade(p)), Offset(at.x - long / 2, at.y - wide / 2), Size(long, wide))
        }
    }
}

private fun DrawScope.bubbles(color: Color, t: Float) {
    for (i in 0 until 15) {
        val p = frac(dice(i, 1) + (1 + i % 2) * t)
        val x = dice(i, 2) + 0.02f * turn(4 + i % 3, t, dice(i, 3))
        val at = Offset(x * size.width, (1.02f - p) * size.height)
        val r = (2.5f + 5 * dice(i, 4)).dp.toPx()
        drawCircle(color.copy(alpha = 0.10f * fade(p)), r, at)
        drawCircle(color.copy(alpha = 0.45f * fade(p)), r * 0.22f, at - Offset(r * 0.35f, r * 0.35f))
    }
}

private fun DrawScope.sparks(color: Color, t: Float) {
    for (i in 0 until 28) {
        val p = frac(dice(i, 1) + (2 + i % 3) * t)
        val x = dice(i, 2) + 0.04f * turn(3 + i % 4, t, dice(i, 3))
        val at = Offset(x * size.width, (1.02f - p * (0.5f + 0.5f * dice(i, 4))) * size.height)
        val flicker = 0.75f + 0.25f * turn(19 + i % 7, t, dice(i, 5))
        drawCircle(color.copy(alpha = 0.6f * fade(p) * flicker), (0.9f + 1.4f * dice(i, 6)).dp.toPx() * (1.1f - 0.6f * p), at)
    }
}

private fun DrawScope.stars(color: Color, t: Float) {
    for (i in 0 until 60) {
        val shine = 0.5f + 0.5f * turn(2 + i % 6, t, dice(i, 3))
        drawCircle(
            color.copy(alpha = 0.10f + 0.42f * shine * dice(i, 4)), (0.6f + 0.9f * dice(i, 5)).dp.toPx(),
            Offset(dice(i, 1) * size.width, dice(i, 2) * size.height),
        )
    }
}

/** Crosses the sky once per loop, starting at [start]. */
private fun DrawScope.meteor(t: Float, start: Float, x: Float, y: Float) {
    val p = frac(t - start) / 0.03f
    if (p >= 1f) return
    val way = Offset(-0.55f * size.width, 0.32f * size.width)
    val head = Offset(x * size.width, y * size.height) + way * p
    val tail = head - way * (0.35f * fade(p) + 0.01f)
    drawLine(Brush.linearGradient(listOf(Color.Transparent, Palette.skyText.copy(alpha = 0.7f * fade(p))), tail, head), tail, head, 1.6.dp.toPx(), StrokeCap.Round)
}
