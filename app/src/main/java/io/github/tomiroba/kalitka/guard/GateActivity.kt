package io.github.tomiroba.kalitka.guard

import android.content.Context
import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import io.github.tomiroba.kalitka.app
import io.github.tomiroba.kalitka.core.Pass
import io.github.tomiroba.kalitka.core.Reason
import io.github.tomiroba.kalitka.ui.GateScreen
import io.github.tomiroba.kalitka.ui.KalitkaTheme
import io.github.tomiroba.kalitka.ui.Palette
import io.github.tomiroba.kalitka.ui.SystemBars

/** Stands in front of a closed app until the user leaves or gets a pass. */
class GateActivity : ComponentActivity() {
    private var target by mutableStateOf("" to Reason.LIMIT)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(SystemBarStyle.dark(0), SystemBarStyle.dark(0))
        read(intent)
        setContent {
            KalitkaTheme {
                SystemBars(darkIcons = Palette.current.light)
                BackHandler { leave() }
                key(target) { GateScreen(target.first, target.second, onLeave = ::leave, onOpen = ::open) }
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        read(intent)
    }

    /** Going home or to another app closes the conversation. */
    override fun onUserLeaveHint() {
        super.onUserLeaveHint()
        finishAndRemoveTask()
    }

    private fun read(intent: Intent) {
        target = intent.getStringExtra(PKG).orEmpty() to Reason.valueOf(intent.getStringExtra(REASON) ?: Reason.LIMIT.name)
    }

    private fun leave() {
        startActivity(Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        finishAndRemoveTask()
    }

    private fun open(minutes: Int) {
        val now = System.currentTimeMillis()
        val pkg = target.first
        app.store.update { s -> s.copy(passes = s.passes.filter { it.until > now && it.pkg != pkg } + Pass(pkg, now + minutes * 60_000L)) }
        packageManager.getLaunchIntentForPackage(pkg)?.let(::startActivity)
        finishAndRemoveTask()
    }

    companion object {
        private const val PKG = "pkg"
        private const val REASON = "reason"

        fun intent(context: Context, pkg: String, reason: Reason): Intent = Intent(context, GateActivity::class.java)
            .putExtra(PKG, pkg).putExtra(REASON, reason.name)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_NO_ANIMATION)
    }
}
