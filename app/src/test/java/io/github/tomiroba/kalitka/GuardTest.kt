package io.github.tomiroba.kalitka

import android.accessibilityservice.AccessibilityService
import android.app.usage.UsageEvents
import android.app.usage.UsageStatsManager
import android.content.ComponentName
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.PackageInfo
import android.content.pm.ApplicationInfo
import android.view.accessibility.AccessibilityEvent
import androidx.test.core.app.ApplicationProvider
import io.github.tomiroba.kalitka.core.*
import io.github.tomiroba.kalitka.guard.GateActivity
import io.github.tomiroba.kalitka.guard.GuardService
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.shadows.ShadowLooper
import org.robolectric.shadows.ShadowUsageStatsManager

fun installFake(pkg: String, label: String) {
    val pm = shadowOf(ApplicationProvider.getApplicationContext<App>().packageManager)
    pm.installPackage(PackageInfo().apply {
        packageName = pkg
        applicationInfo = ApplicationInfo().apply { packageName = pkg; nonLocalizedLabel = label }
    })
    val main = ComponentName(pkg, "$pkg.Main")
    pm.addActivityIfNotPresent(main)
    pm.addIntentFilterForActivity(main, IntentFilter(Intent.ACTION_MAIN).apply { addCategory(Intent.CATEGORY_LAUNCHER) })
}

/** An app comes to the front, and the gate either appears or does not. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class GuardTest {
    private val app get() = ApplicationProvider.getApplicationContext<App>()
    private val limit = Rule("1", apps = setOf("feed"), minutes = 10)

    @Before fun setUp() = installFake("feed", "Feed").also { installFake("notes", "Notes") }

    private fun used(pkg: String, minutes: Long) {
        val stats = shadowOf(app.getSystemService(UsageStatsManager::class.java))
        val now = System.currentTimeMillis()
        fun add(at: Long, type: Int) = stats.addEvent(
            ShadowUsageStatsManager.EventBuilder.buildEvent().setPackage(pkg).setClass("Main").setTimeStamp(at).setEventType(type).build(),
        )
        // Close to now, so that the test also works shortly after midnight.
        add(now - minutes * 60_000 - 1000, UsageEvents.Event.ACTIVITY_RESUMED)
        add(now - 1000, UsageEvents.Event.ACTIVITY_PAUSED)
    }

    private fun gateAfterOpening(pkg: String): String? {
        val service = Robolectric.buildService(GuardService::class.java).create().get()
        AccessibilityService::class.java.getDeclaredMethod("onServiceConnected").apply { isAccessible = true }.invoke(service)
        settle()
        while (shadowOf(app).nextStartedActivity != null) Unit
        service.onAccessibilityEvent(AccessibilityEvent(AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED).apply { packageName = pkg })
        settle()
        val started = shadowOf(app).nextStartedActivity ?: return null
        assertEquals(GateActivity::class.java.name, started.component?.className)
        return started.getStringExtra("reason")
    }

    private fun settle() = repeat(20) { Thread.sleep(10); ShadowLooper.idleMainLooper() }

    @Test fun `limit reached`() {
        app.store.update { AppState(rules = listOf(limit)) }
        used("feed", 11)
        assertEquals("LIMIT", gateAfterOpening("feed"))
    }

    @Test fun `limit not reached`() {
        app.store.update { AppState(rules = listOf(limit)) }
        used("feed", 3)
        assertNull(gateAfterOpening("feed"))
    }

    @Test fun `other apps are left alone`() {
        app.store.update { AppState(rules = listOf(limit)) }
        used("feed", 11)
        assertNull(gateAfterOpening("notes"))
    }

    @Test fun `pass opens the gate`() {
        app.store.update { AppState(rules = listOf(limit), passes = listOf(Pass("feed", System.currentTimeMillis() + 60_000))) }
        used("feed", 11)
        assertNull(gateAfterOpening("feed"))
    }

    @Test fun session() {
        app.store.update { AppState(session = Session(System.currentTimeMillis(), SessionSetup(setOf("feed")))) }
        assertEquals("SESSION", gateAfterOpening("feed"))
    }
}
