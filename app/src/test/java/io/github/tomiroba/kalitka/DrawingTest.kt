package io.github.tomiroba.kalitka

import android.graphics.Bitmap
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Canvas
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.graphics.drawscope.CanvasDrawScope
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import androidx.test.core.app.ApplicationProvider
import io.github.tomiroba.kalitka.core.*
import io.github.tomiroba.kalitka.ui.*
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File
import kotlin.math.abs

/** Checks the drawings themselves, apart from the screens, so that both run at the same time. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [36], qualifiers = "ru")
class DrawingTest {
    private val app get() = ApplicationProvider.getApplicationContext<App>()

    private fun frame(theme: ThemeId, t: Float, sky: Boolean): Bitmap {
        val image = ImageBitmap(400, 860)
        CanvasDrawScope().draw(Density(1f), LayoutDirection.Ltr, Canvas(image), Size(400f, 860f)) { drawScene(theme, colorsOf(theme), t, sky) }
        return image.asAndroidBitmap()
    }

    private fun difference(a: Bitmap, b: Bitmap): Pair<Int, Int> {
        var changed = 0
        var most = 0
        for (y in 0 until a.height) for (x in 0 until a.width) {
            val p = a.getPixel(x, y)
            val q = b.getPixel(x, y)
            val d = maxOf(abs((p shr 16 and 255) - (q shr 16 and 255)), abs((p shr 8 and 255) - (q shr 8 and 255)), abs((p and 255) - (q and 255)))
            if (d > 2) changed++
            most = maxOf(most, d)
        }
        return changed to most
    }

    @Test fun `backgrounds move and loop without a seam`() {
        for (theme in ThemeId.entries) for (sky in listOf(false, true)) {
            val start = frame(theme, 0f, sky)
            assertTrue("$theme moves", difference(start, frame(theme, 0.05f, sky)).first > 50)
            val (pixels, most) = difference(start, frame(theme, 1f, sky))
            // Rounding may touch a few edge pixels by a shade; a shape that jumps changes them by dozens.
            assertTrue("$theme seam: $pixels pixels, up to $most", most <= 12 && pixels < 50)
            for (i in 0..2) File("build/screens/scene_${theme.ordinal}_${if (sky) "sky" else "app"}_$i.png").apply { parentFile!!.mkdirs() }
                .outputStream().use { frame(theme, 0.19f + i * 0.03f, sky).compress(Bitmap.CompressFormat.PNG, 100, it) }
        }
    }

    /** Frames of the entrance, the sun going down and the gate opening, one theme per row. */
    @Test fun gateFrames() {
        val frames = listOf(0.1f, 0.25f, 0.45f, 0.65f, 1f).map { Triple(0.2f, 0f, it) } + listOf(0.6f, 1f).map { Triple(it, 0f, 1f) } + listOf(0.5f, 1f).map { Triple(1 - 0.75f * it, it, 1f) }
        val image = ImageBitmap(frames.size * 200, 600)
        val canvas = Canvas(image)
        for ((row, theme) in listOf(ThemeId.FOREST, ThemeId.EMBER, ThemeId.PAPER).withIndex()) for ((i, f) in frames.withIndex()) {
            canvas.save()
            canvas.translate(i * 200f, row * 200f)
            CanvasDrawScope().draw(Density(1f), LayoutDirection.Ltr, canvas, Size(200f, 200f)) {
                drawRect(colorsOf(theme).ground)
                drawGate(f.first, colorsOf(theme), f.second, f.third)
            }
            canvas.restore()
        }
        File("build/screens/gate_frames.png").apply { parentFile!!.mkdirs() }.outputStream().use { image.asAndroidBitmap().compress(Bitmap.CompressFormat.PNG, 100, it) }
    }

    /** Each picture through the day, then checks that it moves and that its loop has no seam. */
    @Test fun heroes() {
        val levels = listOf(0f, 0.3f, 0.6f, 0.9f, 0.98f, 1f)
        fun draw(hero: HeroId, theme: ThemeId, s: Float, t: Float): Bitmap {
            val image = ImageBitmap(300, 300)
            CanvasDrawScope().draw(Density(1f), LayoutDirection.Ltr, Canvas(image), Size(300f, 300f)) {
                drawRect(colorsOf(theme).ground)
                drawHero(hero, s, heroText(app, (75 * (1 - s)).toInt()), colorsOf(theme), t)
            }
            return image.asAndroidBitmap()
        }
        for (theme in listOf(ThemeId.FOREST, ThemeId.PAPER)) {
            val sheet = Bitmap.createBitmap(levels.size * 300, 900, Bitmap.Config.ARGB_8888)
            for (hero in HeroId.entries) for ((i, s) in levels.withIndex()) android.graphics.Canvas(sheet).drawBitmap(draw(hero, theme, s, 0.3f), i * 300f, hero.ordinal * 300f, null)
            File("build/screens/heroes_${theme.name.lowercase()}.png").apply { parentFile!!.mkdirs() }.outputStream().use { sheet.compress(Bitmap.CompressFormat.PNG, 100, it) }
        }
        for (hero in HeroId.entries) for (s in listOf(0.4f, 1f)) {
            val start = draw(hero, ThemeId.FOREST, s, 0f)
            // With no water left there is nothing to move.
            if (hero != HeroId.WATER || s < 1f) assertTrue("$hero moves", difference(start, draw(hero, ThemeId.FOREST, s, 0.013f)).first > 50)
            val (pixels, most) = difference(start, draw(hero, ThemeId.FOREST, s, 1f))
            assertTrue("$hero seam at $s: $pixels pixels, up to $most", most <= 12 && pixels < 50)
        }
    }
}
