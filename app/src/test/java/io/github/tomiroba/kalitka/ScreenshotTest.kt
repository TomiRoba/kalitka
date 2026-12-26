package io.github.tomiroba.kalitka

import android.app.usage.UsageEvents
import android.app.usage.UsageStatsManager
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
import androidx.compose.ui.graphics.Canvas
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import androidx.test.core.app.ApplicationProvider
import io.github.tomiroba.kalitka.core.*
import io.github.tomiroba.kalitka.data.Access
import io.github.tomiroba.kalitka.ui.*
import io.github.tomiroba.kalitka.widget.TodayWidget
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Rule as TestRule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import org.robolectric.Shadows.shadowOf
import org.robolectric.shadows.ShadowUsageStatsManager
import java.io.File
import java.time.LocalDate
import java.time.ZoneId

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

    /** A week of use, opened day by day: within the limit, over it, and before the limit existed. */
    private fun week(theme: ThemeId, name: String) {
        val stats = shadowOf(app.getSystemService(UsageStatsManager::class.java))
        val today = LocalDate.now()
        fun use(pkg: String, daysAgo: Long, hour: Int, minutes: Long) {
            val from = today.minusDays(daysAgo).atTime(hour, 0).atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()
            for ((at, type) in listOf(from to UsageEvents.Event.ACTIVITY_RESUMED, from + minutes * 60_000 to UsageEvents.Event.ACTIVITY_PAUSED)) stats.addEvent(
                ShadowUsageStatsManager.EventBuilder.buildEvent().setPackage(pkg).setClass("Main").setTimeStamp(at).setEventType(type).build(),
            )
        }
        for ((ago, minutes) in listOf(6L to 58L, 5L to 40L, 4L to 25L, 3L to 47L, 2L to 12L, 1L to 20L)) {
            use("com.instagram.android", ago, 10, minutes)
            use("com.zhiliaoapp.musically", ago, 12, 10)
            use("com.google.android.youtube", ago, 14, 55)
        }
        app.setTheme(theme)
        val state = AppState(theme = theme, rules = listOf(rule), pastRules = listOf(PastRules(today.minusDays(5).toEpochDay(), emptyList())))
        compose.setContent { KalitkaTheme { Box(Modifier.fillMaxSize()) { Backdrop(); TodayScreen(state, all, {}, {}) } } }
        compose.waitUntil(10_000) { compose.onAllNodesWithText("За неделю").fetchSemanticsNodes().isNotEmpty() }
        fun tap(daysAgo: Long) {
            compose.onNodeWithText(dayName(today.minusDays(daysAgo).dayOfWeek.value)).performScrollTo().performClick()
            compose.mainClock.advanceTimeBy(1000)
        }
        tap(1)
        compose.onNodeWithText("осталось 15 мин").assertExists()
        compose.onNodeWithText("30 мин из 45 мин").assertExists()
        compose.onNodeWithText("1 ч 25 мин").assertExists()
        save("${name}_left")
        tap(3)
        compose.onNodeWithText("сверх лимита 12 мин").assertExists()
        save("${name}_over")
        tap(5)
        compose.onNodeWithText("Лимитов в этот день не было").assertExists()
        save("${name}_none")
        tap(5)
        compose.onNodeWithText("Лимитов в этот день не было").assertDoesNotExist()
    }

    @Test fun weekDays() = week(ThemeId.FOREST, "week")
    @Test fun weekDaysPaper() = week(ThemeId.PAPER, "week_paper")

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
