package io.github.tomiroba.kalitka.ui

import android.appwidget.AppWidgetManager
import android.content.ActivityNotFoundException
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.provider.Settings
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.core.net.toUri
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.tomiroba.kalitka.BuildConfig
import io.github.tomiroba.kalitka.R
import io.github.tomiroba.kalitka.app
import io.github.tomiroba.kalitka.core.AppState
import io.github.tomiroba.kalitka.core.Gatekeeper
import io.github.tomiroba.kalitka.core.HeroId
import io.github.tomiroba.kalitka.core.Strictness
import io.github.tomiroba.kalitka.core.ThemeId
import io.github.tomiroba.kalitka.data.Access
import io.github.tomiroba.kalitka.update.UpdateState
import io.github.tomiroba.kalitka.widget.TodayWidget
import kotlinx.coroutines.launch

private fun Context.open(action: String, own: Boolean = false) {
    val intent = Intent(action).apply { if (own) data = "package:$packageName".toUri() }
    try { startActivity(intent) } catch (_: ActivityNotFoundException) { startActivity(Intent(Settings.ACTION_SETTINGS)) }
}

@Composable
fun Permissions(access: Access, modifier: Modifier = Modifier) {
    val context = LocalContext.current
    Panel(modifier) {
        Text(stringResource(R.string.access_title), style = Type.heading)
        Step(stringResource(R.string.access_usage), stringResource(R.string.access_usage_text), access.usage) { context.open(Settings.ACTION_USAGE_ACCESS_SETTINGS) }
        Step(stringResource(R.string.access_guard), stringResource(R.string.access_guard_text), access.guard) { context.open(Settings.ACTION_ACCESSIBILITY_SETTINGS) }
        if (!access.guard) {
            Text(stringResource(R.string.access_restricted), Modifier.padding(top = 14.dp), style = Type.small, color = Palette.muted)
            QuietButton(stringResource(R.string.app_info), flush, color = Palette.sage) { context.open(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, own = true) }
        }
    }
}

@Composable
private fun Step(title: String, text: String, done: Boolean, onClick: () -> Unit) = Row(Modifier.padding(top = 14.dp), Arrangement.spacedBy(8.dp), Alignment.CenterVertically) {
    Column(Modifier.weight(1f)) {
        Text(title)
        Text(text, style = Type.small, color = Palette.muted)
    }
    if (done) Text(stringResource(R.string.allowed), Modifier.padding(horizontal = 14.dp), style = Type.small, color = Palette.sage)
    else QuietButton(stringResource(R.string.allow), color = Palette.gold, onClick = onClick)
}

enum class SettingsPage(val title: Int, val icon: Int) {
    HOME(R.string.settings, R.drawable.ic_settings),
    APPEARANCE(R.string.appearance, R.drawable.ic_appearance),
    GATEKEEPER(R.string.strictness, R.drawable.ic_gatekeeper),
    ACCESS(R.string.access_title, R.drawable.ic_access),
    UPDATES(R.string.updates, R.drawable.ic_update),
}

@Composable
fun SettingsScreen(state: AppState, access: Access, start: SettingsPage = SettingsPage.HOME, onBack: () -> Unit) {
    var page by rememberSaveable { mutableStateOf(start) }
    BackHandler(page != SettingsPage.HOME) { page = SettingsPage.HOME }
    AnimatedContent(
        page, label = "settings",
        transitionSpec = {
            val side = if (targetState == SettingsPage.HOME) -1 else 1
            (fadeIn(tween(220)) + slideInHorizontally(tween(260)) { side * it / 10 }) togetherWith fadeOut(tween(90))
        },
    ) { shown ->
        Column(Modifier.fillMaxSize()) {
            TopBar(stringResource(shown.title)) { if (shown == SettingsPage.HOME) onBack() else page = SettingsPage.HOME }
            Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(horizontal = 20.dp), Arrangement.spacedBy(14.dp)) {
                when (shown) {
                    SettingsPage.HOME -> Home(access) { page = it }
                    SettingsPage.APPEARANCE -> Appearance(state)
                    SettingsPage.GATEKEEPER -> GatekeeperPage(state)
                    SettingsPage.ACCESS -> Permissions(access)
                    SettingsPage.UPDATES -> Updates(state, access)
                }
                Spacer(Modifier.height(10.dp))
            }
        }
    }
}

@Composable
private fun Home(access: Access, onOpen: (SettingsPage) -> Unit) {
    val context = LocalContext.current
    Column(Modifier.clip(RoundedCornerShape(22.dp)).background(Palette.raised).padding(vertical = 6.dp)) {
        Entry(R.drawable.ic_appearance, stringResource(R.string.appearance), stringResource(R.string.appearance_text)) { onOpen(SettingsPage.APPEARANCE) }
        Entry(R.drawable.ic_gatekeeper, stringResource(R.string.strictness), stringResource(R.string.gatekeeper_text)) { onOpen(SettingsPage.GATEKEEPER) }
        Entry(R.drawable.ic_access, stringResource(R.string.access_title), stringResource(if (access.ready) R.string.access_ok else R.string.access_missing)) { onOpen(SettingsPage.ACCESS) }
        Entry(R.drawable.ic_update, stringResource(R.string.updates), stringResource(R.string.version, BuildConfig.VERSION_NAME)) { onOpen(SettingsPage.UPDATES) }
        Entry(R.drawable.ic_source, stringResource(R.string.source), stringResource(R.string.source_text)) {
            runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, "https://github.com/${BuildConfig.REPO}".toUri())) }
        }
    }
}

@Composable
private fun Entry(icon: Int, title: String, text: String, onClick: () -> Unit) = Row(
    Modifier.fillMaxWidth().clickable(role = Role.Button, onClick = onClick).padding(horizontal = 18.dp, vertical = 13.dp),
    Arrangement.spacedBy(16.dp), Alignment.CenterVertically,
) {
    Icon(painterResource(icon), null, Modifier.size(26.dp), tint = Palette.sage)
    Column(Modifier.weight(1f)) {
        Text(title)
        Text(text, style = Type.small, color = Palette.muted)
    }
    Icon(painterResource(R.drawable.ic_forward), null, Modifier.size(18.dp), tint = Palette.muted)
}

private val themeNames = mapOf(
    ThemeId.FOREST to R.string.t_forest, ThemeId.LAVENDER to R.string.t_lavender, ThemeId.SEA to R.string.t_sea,
    ThemeId.EMBER to R.string.t_ember, ThemeId.NIGHT to R.string.t_night, ThemeId.PAPER to R.string.t_paper,
)

private val heroNames = mapOf(HeroId.CANDLE to R.string.h_candle, HeroId.ECLIPSE to R.string.h_eclipse, HeroId.WATER to R.string.h_water)

@Composable
private fun Appearance(state: AppState) {
    val context = LocalContext.current
    val app = context.app
    Text(stringResource(R.string.theme), style = Type.heading)
    for (line in ThemeId.entries.chunked(3)) Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        for (t in line) {
            val c = remember(t) { colorsOf(t) }
            val on = t == state.theme
            val shape = RoundedCornerShape(20.dp)
            Column(
                Modifier.weight(1f).clip(shape).background(c.ground).border(if (on) 2.dp else 1.dp, if (on) Palette.sage else Palette.line, shape)
                    .clickable(role = Role.RadioButton) { app.setTheme(t) }.semantics { selected = on }.padding(vertical = 16.dp),
                Arrangement.spacedBy(10.dp), Alignment.CenterHorizontally,
            ) {
                GateArt(0.3f, Modifier.size(60.dp), c)
                Text(stringResource(themeNames.getValue(t)), style = Type.small, color = c.cream)
            }
        }
    }
    Text(stringResource(R.string.hero), Modifier.padding(top = 6.dp), style = Type.heading)
    for (line in HeroId.entries.chunked(3)) Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        for (h in line) {
            val on = h == state.hero
            val shape = RoundedCornerShape(20.dp)
            Column(
                Modifier.weight(1f).clip(shape).background(Palette.raised).border(if (on) 2.dp else 1.dp, if (on) Palette.sage else Palette.line, shape)
                    .clickable(role = Role.RadioButton) { app.store.update { it.copy(hero = h) } }.semantics { selected = on }.padding(vertical = 14.dp),
                Arrangement.spacedBy(6.dp), Alignment.CenterHorizontally,
            ) {
                Hero(h, { 0.4f }, 36, Modifier.size(84.dp))
                Text(stringResource(heroNames.getValue(h)), style = Type.small)
            }
        }
    }
    Panel {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f).padding(end = 12.dp)) {
                Text(stringResource(R.string.icon_theme))
                Text(stringResource(R.string.icon_theme_text), style = Type.small, color = Palette.muted)
            }
            Switch(state.iconFollowsTheme, { on -> app.store.update { it.copy(iconFollowsTheme = on) } }, colors = switchColors())
        }
    }
    Panel {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f).padding(end = 12.dp)) {
                Text(stringResource(R.string.live))
                Text(stringResource(R.string.live_text), style = Type.small, color = Palette.muted)
            }
            Switch(state.liveBackground, { on -> app.store.update { it.copy(liveBackground = on) } }, colors = switchColors())
        }
    }
    Panel {
        val manager = AppWidgetManager.getInstance(context)
        Text(stringResource(R.string.widget_name))
        Text(stringResource(R.string.widget_text), style = Type.small, color = Palette.muted)
        if (manager.isRequestPinAppWidgetSupported) QuietButton(stringResource(R.string.widget_add), flush, color = Palette.sage) {
            manager.requestPinAppWidget(ComponentName(context, TodayWidget::class.java), null, null)
        } else Text(stringResource(R.string.widget_manual), Modifier.padding(top = 10.dp), style = Type.small)
    }
}

@Composable
private fun GatekeeperPage(state: AppState) {
    val store = LocalContext.current.app.store
    Panel {
        Row(Modifier.padding(bottom = 14.dp), Arrangement.spacedBy(8.dp)) {
            for ((s, name) in listOf(Strictness.SOFT to R.string.soft, Strictness.NORMAL to R.string.normal, Strictness.STRICT to R.string.strict))
                Choice(stringResource(name), state.strictness == s) { store.update { it.copy(strictness = s) } }
        }
        Text(
            stringResource(R.string.strictness_text, Gatekeeper.maxPass(state.strictness), Gatekeeper.dailyBudget(state.strictness)),
            style = Type.small, color = Palette.muted,
        )
    }
}

@Composable
private fun Updates(state: AppState, access: Access) {
    val context = LocalContext.current
    val app = context.app
    val scope = rememberCoroutineScope()
    val update by app.updater.state.collectAsStateWithLifecycle()
    Panel {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(stringResource(R.string.auto_update))
                Text(stringResource(R.string.auto_update_text), style = Type.small, color = Palette.muted)
            }
            Switch(state.autoUpdate, { on -> app.store.update { it.copy(autoUpdate = on) } }, colors = switchColors())
        }
        if (!access.install) Step(stringResource(R.string.access_install), stringResource(R.string.access_install_text), false) { context.open(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES, own = true) }
        Text(
            when (val u = update) {
                UpdateState.Idle -> stringResource(R.string.version, BuildConfig.VERSION_NAME)
                UpdateState.Checking -> stringResource(R.string.u_checking)
                UpdateState.UpToDate -> stringResource(R.string.u_latest, BuildConfig.VERSION_NAME)
                is UpdateState.Downloading -> stringResource(R.string.u_downloading, u.version)
                is UpdateState.Installing -> stringResource(R.string.u_installing, u.version)
                is UpdateState.NeedsConfirm -> stringResource(R.string.u_confirm)
                is UpdateState.Failed -> stringResource(R.string.u_failed, u.message)
            },
            Modifier.padding(top = 14.dp), style = Type.small,
        )
        val confirm = (update as? UpdateState.NeedsConfirm)?.confirm
        if (confirm != null) QuietButton(stringResource(R.string.u_install), flush, color = Palette.gold) { context.startActivity(confirm) }
        else QuietButton(stringResource(R.string.u_check), flush, color = Palette.sage) { scope.launch { app.updater.run() } }
    }
}
