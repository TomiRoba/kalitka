package io.github.tomiroba.kalitka

import android.content.Intent
import android.graphics.Bitmap
import android.os.BatteryManager
import android.view.View
import android.widget.FrameLayout
import android.widget.TextView
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Canvas
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.graphics.drawscope.CanvasDrawScope
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import androidx.test.core.app.ApplicationProvider
import io.github.tomiroba.kalitka.core.*
import io.github.tomiroba.kalitka.data.Access
import io.github.tomiroba.kalitka.ui.*
import io.github.tomiroba.kalitka.widget.TodayWidget
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule as TestRule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File
import kotlin.math.abs

/** Draws every screen into app/build/screens. Fails if a screen crashes. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [36], qualifiers = "ru-w400dp-h860dp-xhdpi")
class ScreenshotTest {
    @get:TestRule val compose = createComposeRule()
    private val app get() = ApplicationProvider.getApplicationContext<App>()
    private val all = Access(usage = true, guard = true, install = true)
    private val rule = Rule("1", "Соцсети", setOf("com.instagram.android", "com.zhiliaoapp.musically"), minutes = 45)
    private val night = Rule("2", "Ночь", setOf("com.google.android.youtube"), RuleKind.SCHEDULE, days = (1..5).toSet())

    @Before fun installApps() {
        installFake("com.instagram.android", "Instagram")
        installFake("com.zhiliaoapp.musically", "TikTok")
        installFake("com.google.android.youtube", "YouTube")
    }

    private fun shot(name: String, dusk: Boolean = false, content: @Composable () -> Unit) {
        compose.setContent { KalitkaTheme { Box(Modifier.fillMaxSize()) { Backdrop(dusk); content() } } }
        save(name)
    }

    private fun save(name: String) {
        compose.mainClock.advanceTimeBy(2000)
        val file = File("build/screens/$name.png").apply { parentFile!!.mkdirs() }
        file.outputStream().use { compose.onRoot().captureToImage().asAndroidBitmap().compress(Bitmap.CompressFormat.PNG, 100, it) }
    }

    @Test fun today() = shot("today") { TodayScreen(AppState(), Access(false, false, false), {}, {}) }
    @Test fun rules() = shot("rules") { RulesScreen(AppState(rules = listOf(rule, night)), {}) }
    @Test fun editor() = shot("editor") { RuleEditor(rule, false, { _, _ -> }, {}) }
    @Test fun setup() = shot("setup", true) { SessionScreen(AppState(setup = SessionSetup(rule.apps)), all) { _, _ -> } }
    @Test fun settings() = shot("settings") { SettingsScreen(AppState(), all) {} }
    @Test fun appearance() = shot("appearance") { SettingsScreen(AppState(), all, SettingsPage.APPEARANCE) {} }

    private fun themed(theme: ThemeId) {
        app.setTheme(theme)
        shot("theme_${theme.name.lowercase()}") { SettingsScreen(AppState(theme = theme), all, SettingsPage.APPEARANCE) {} }
    }

    @Test fun lavender() = themed(ThemeId.LAVENDER)
    @Test fun ember() = themed(ThemeId.EMBER)
    @Test fun paper() = themed(ThemeId.PAPER)
    @Test fun paperRules() { app.setTheme(ThemeId.PAPER); shot("paper_rules") { RulesScreen(AppState(rules = listOf(rule, night)), {}) } }
    @Test fun paperGate() { app.setTheme(ThemeId.PAPER); gate("paper_gate", "Посмотреть адрес на вечер") }
    @Test fun paperSession() { app.setTheme(ThemeId.PAPER); shot("paper_setup", true) { SessionScreen(AppState(setup = SessionSetup(rule.apps)), all) { _, _ -> } } }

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

    @Test fun `background rests on low battery`() {
        fun charge(level: Int) = app.sendStickyBroadcast(Intent(Intent.ACTION_BATTERY_CHANGED).putExtra(BatteryManager.EXTRA_LEVEL, level).putExtra(BatteryManager.EXTRA_SCALE, 100))
        charge(20)
        assertEquals(false, wantsCalm(app))
        charge(19)
        assertEquals(true, wantsCalm(app))
    }

    @Test fun todayUsed() {
        app.store.update { AppState(rules = listOf(rule)) }
        shot("today_ready") { TodayScreen(AppState(rules = listOf(rule)), all, {}, {}) }
    }

    @Test fun todayWater() {
        shot("today_water") { TodayScreen(AppState(rules = listOf(rule), hero = HeroId.WATER), all, {}, {}) }
    }

    /** Inflates the real RemoteViews at the size of a home screen cell. */
    @Test fun widgets() {
        val usage = mapOf("com.instagram.android" to 74 * 60_000L, "com.zhiliaoapp.musically" to 41 * 60_000L, "com.google.android.youtube" to 27 * 60_000L)
        for (theme in ThemeId.entries) for ((name, layout, w) in listOf(Triple("small", R.layout.widget_small, 160), Triple("wide", R.layout.widget_wide, 330))) {
            app.setTheme(theme)
            app.store.update { it.copy(rules = listOf(rule.copy(minutes = 200)), hero = HeroId.entries[theme.ordinal % 3]) }
            val view = TodayWidget.views(app, usage, layout).apply(app, FrameLayout(app))
            val (pw, ph) = w * 2 to 160 * 2
            view.measure(View.MeasureSpec.makeMeasureSpec(pw, View.MeasureSpec.EXACTLY), View.MeasureSpec.makeMeasureSpec(ph, View.MeasureSpec.EXACTLY))
            view.layout(0, 0, pw, ph)
            val bitmap = Bitmap.createBitmap(pw, ph, Bitmap.Config.ARGB_8888)
            view.draw(android.graphics.Canvas(bitmap))
            File("build/screens/widget_${name}_${theme.ordinal}.png").apply { parentFile!!.mkdirs() }.outputStream().use { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }
            assertEquals("2 ч 22 мин", view.findViewById<TextView>(R.id.total).text.toString())
        }
    }

    @Test fun `exactly one launcher icon`() {
        for (theme in listOf(ThemeId.SEA, ThemeId.PAPER, ThemeId.FOREST)) {
            IconSync.apply(app, theme)
            val main = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER).setPackage(app.packageName)
            assertEquals(listOf(IconSync.component(app, theme).className), app.packageManager.queryIntentActivities(main, 0).map { it.activityInfo.name })
        }
    }

    @Test fun session() {
        compose.mainClock.autoAdvance = false
        shot("session", true) { SessionScreen(AppState(session = Session(System.currentTimeMillis(), SessionSetup(rule.apps, 25, 5, 4))), all) { _, _ -> } }
    }

    private fun gate(name: String, text: String) {
        shot("gate") { GateScreen("com.instagram.android", Reason.LIMIT, {}, {}) }
        compose.onNode(hasSetTextAction()).performTextInput(text)
        compose.onNodeWithText("Отправить").performClick()
        save(name)
    }

    @Test fun grant() = gate("gate_grant", "Посмотреть адрес на вечер")
    @Test fun refuse() = gate("gate_refuse", "Скучно, просто полистать")
    @Test fun ask() = gate("gate_ask", "Надо")
}
