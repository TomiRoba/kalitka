package io.github.tomiroba.kalitka.guard

import android.accessibilityservice.AccessibilityService
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.PowerManager
import android.view.accessibility.AccessibilityEvent
import androidx.core.content.ContextCompat
import io.github.tomiroba.kalitka.app
import io.github.tomiroba.kalitka.core.Verdict
import io.github.tomiroba.kalitka.core.evaluate
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * Notices which app comes to the front and closes the gate when a rule says so.
 * It asks for window changes only and has no access to window content, so it cannot read the screen.
 */
class GuardService : AccessibilityService() {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private var front: String? = null
    private var watch: Job? = null
    private var ignored = emptySet<String>()
    private var homes = emptySet<String>()
    private val screen = object : BroadcastReceiver() {
        override fun onReceive(context: Context, intent: Intent) {
            if (intent.action == Intent.ACTION_SCREEN_OFF) watch?.cancel() else { refresh(); check(verify = true); app.refreshWidgets() }
        }
    }

    override fun onServiceConnected() {
        refresh()
        val filter = IntentFilter(Intent.ACTION_SCREEN_OFF).apply { addAction(Intent.ACTION_USER_PRESENT); addAction(Intent.ACTION_SCREEN_ON) }
        ContextCompat.registerReceiver(this, screen, filter, ContextCompat.RECEIVER_NOT_EXPORTED)
        // Rules, sessions and passes take effect at once, also for the app already in front.
        scope.launch { app.store.state.collect { check(verify = true) } }
        // The timer stands still while the phone sleeps, so this costs nothing in a pocket.
        scope.launch { while (true) { delay(5 * 60_000); app.refreshWidgets() } }
    }

    private fun refresh() {
        homes = app.apps.homes()
        ignored = app.apps.keyboards()
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent) {
        if (event.eventType != AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED) return
        val pkg = event.packageName?.toString() ?: return
        // Keyboards, the notification shade and system dialogs sit on top of an app without replacing it.
        if (pkg != front && (pkg in ignored || (pkg !in homes && !app.apps.launchable(pkg)))) return
        // Widgets are seen on the home screen, so bring them up to date on the way there.
        if (pkg in homes) app.refreshWidgets()
        front = pkg
        check(verify = false)
    }

    private fun check(verify: Boolean) {
        watch?.cancel()
        if (!getSystemService(PowerManager::class.java).isInteractive) return
        watch = scope.launch {
            var confirm = verify
            while (true) {
                if (confirm) withContext(Dispatchers.IO) { app.usage.inFront() }?.let { front = it }
                val pkg = front ?: return@launch
                if (pkg == packageName || pkg in homes) return@launch
                val now = System.currentTimeMillis()
                val verdict = withContext(Dispatchers.IO) {
                    val today by lazy { app.usage.today(now) }
                    evaluate(app.store.state.value, pkg, now) { apps -> apps.sumOf { today[it] ?: 0L } }
                }
                when (verdict) {
                    is Verdict.Block -> {
                        startActivity(GateActivity.intent(this@GuardService, pkg, verdict.reason))
                        return@launch
                    }
                    is Verdict.Allow -> delay((verdict.recheckIn ?: return@launch).coerceIn(500, 60_000))
                }
                confirm = true
            }
        }
    }

    override fun onInterrupt() = Unit

    override fun onDestroy() {
        runCatching { unregisterReceiver(screen) }
        scope.cancel()
        super.onDestroy()
    }
}
