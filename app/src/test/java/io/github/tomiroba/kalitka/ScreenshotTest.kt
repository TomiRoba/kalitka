package io.github.tomiroba.kalitka

import android.graphics.Bitmap
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.test.captureToImage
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
import org.junit.Before
import org.junit.Rule as TestRule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File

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
        compose.setContent { KalitkaTheme { Box(Modifier.fillMaxSize().background(Palette.ground).then(if (dusk) Modifier.background(duskSky) else Modifier)) { content() } } }
        save(name)
    }

    private fun save(name: String) {
        compose.mainClock.advanceTimeBy(1500)
        val file = File("build/screens/$name.png").apply { parentFile!!.mkdirs() }
        file.outputStream().use { compose.onRoot().captureToImage().asAndroidBitmap().compress(Bitmap.CompressFormat.PNG, 100, it) }
    }

    @Test fun today() = shot("today") { TodayScreen(AppState(), Access(false, false, false), {}, {}) }
    @Test fun rules() = shot("rules") { RulesScreen(AppState(rules = listOf(rule, night)), {}) }
    @Test fun editor() = shot("editor") { RuleEditor(rule, false, { _, _ -> }, {}) }
    @Test fun setup() = shot("setup", true) { SessionScreen(AppState(setup = SessionSetup(rule.apps)), all) { _, _ -> } }
    @Test fun settings() = shot("settings") { SettingsScreen(AppState(), all) {} }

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
