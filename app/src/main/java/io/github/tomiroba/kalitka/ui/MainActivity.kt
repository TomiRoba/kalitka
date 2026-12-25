package io.github.tomiroba.kalitka.ui

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.tomiroba.kalitka.R
import io.github.tomiroba.kalitka.app
import io.github.tomiroba.kalitka.core.Rule
import io.github.tomiroba.kalitka.core.ThemeId
import io.github.tomiroba.kalitka.data.Access

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(SystemBarStyle.dark(0), SystemBarStyle.dark(0))
        setContent { KalitkaTheme { Root() } }
    }

    override fun onStart() { super.onStart(); visible = true }
    override fun onStop() {
        visible = false
        // Swapping the launcher icon is safest once the app is out of sight.
        app.store.state.value.let { IconSync.apply(this, if (it.iconFollowsTheme) it.theme else ThemeId.FOREST) }
        super.onStop()
    }

    companion object { @Volatile var visible = false; private set }
}

private enum class Tab(val label: Int, val icon: Int) {
    TODAY(R.string.tab_today, R.drawable.ic_today),
    RULES(R.string.tab_rules, R.drawable.ic_rules),
    SESSION(R.string.tab_session, R.drawable.ic_session),
}

@Composable
private fun Root() {
    val context = androidx.compose.ui.platform.LocalContext.current
    val state by context.app.store.state.collectAsStateWithLifecycle()
    var access by remember { mutableStateOf(Access.of(context)) }
    LifecycleResumeEffect(Unit) { access = Access.of(context); onPauseOrDispose { } }

    var tab by rememberSaveable { mutableStateOf(Tab.TODAY) }
    var settings by rememberSaveable { mutableStateOf(false) }
    var editing by remember { mutableStateOf<Rule?>(null) }
    var pickingFor by remember { mutableStateOf<Pair<Set<String>, (Set<String>) -> Unit>?>(null) }

    val dusk = tab == Tab.SESSION && !settings && editing == null && pickingFor == null
    SystemBars(darkIcons = Palette.current.light && !dusk)
    Box(Modifier.fillMaxSize().background(Palette.ground).then(if (dusk) Modifier.background(Palette.sky) else Modifier)) {
        val full = Modifier.fillMaxSize().safeDrawingPadding()
        val picking = pickingFor
        val rule = editing
        // The editor stays composed under the picker, so nothing typed there is lost.
        if (rule != null) Box(full) {
            BackHandler { editing = null }
            RuleEditor(rule, isNew = state.rules.none { it.id == rule.id }, onPick = { now, done -> pickingFor = now to done }, onClose = { editing = null })
        } else if (settings) Box(full) {
            BackHandler { settings = false }
            SettingsScreen(state, access) { settings = false }
        } else Column(full) {
            BackHandler(tab != Tab.TODAY && picking == null) { tab = Tab.TODAY }
            Box(Modifier.weight(1f)) {
                when (tab) {
                    Tab.TODAY -> TodayScreen(state, access, onSettings = { settings = true }, onAddRule = { editing = newRule() })
                    Tab.RULES -> RulesScreen(state, onEdit = { editing = it })
                    Tab.SESSION -> SessionScreen(state, access) { now, done -> pickingFor = now to done }
                }
            }
            Row(Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 6.dp)) {
                for (t in Tab.entries) {
                    val on = t == tab
                    val color = if (dusk) (if (on) Palette.skyInk else Palette.skyInk.copy(alpha = 0.65f)) else if (on) Palette.cream else Palette.muted
                    Column(
                        Modifier.weight(1f).heightIn(min = 54.dp)
                            .clickable(remember { MutableInteractionSource() }, null, role = Role.Tab) { tab = t }.padding(vertical = 6.dp),
                        Arrangement.spacedBy(3.dp), Alignment.CenterHorizontally,
                    ) {
                        Icon(painterResource(t.icon), null, Modifier.size(24.dp), tint = color)
                        Text(stringResource(t.label), style = Type.small, color = color)
                    }
                }
            }
        }
        if (picking != null) Box(Modifier.fillMaxSize().background(Palette.ground).safeDrawingPadding()) {
            BackHandler { pickingFor = null }
            AppPicker(picking.first) { picking.second(it); pickingFor = null }
        }
    }
}

fun newRule() = Rule(id = java.util.UUID.randomUUID().toString())
