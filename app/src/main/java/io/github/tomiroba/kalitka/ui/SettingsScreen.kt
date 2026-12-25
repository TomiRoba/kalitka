package io.github.tomiroba.kalitka.ui

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.provider.Settings
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.core.net.toUri
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.tomiroba.kalitka.BuildConfig
import io.github.tomiroba.kalitka.R
import io.github.tomiroba.kalitka.app
import io.github.tomiroba.kalitka.core.AppState
import io.github.tomiroba.kalitka.core.Gatekeeper
import io.github.tomiroba.kalitka.core.Strictness
import io.github.tomiroba.kalitka.data.Access
import io.github.tomiroba.kalitka.update.UpdateState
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

@Composable
fun SettingsScreen(state: AppState, access: Access, onBack: () -> Unit) {
    val context = LocalContext.current
    val app = context.app
    val scope = rememberCoroutineScope()
    val update by app.updater.state.collectAsStateWithLifecycle()
    Column(Modifier.fillMaxSize()) {
        TopBar(stringResource(R.string.settings), onBack)
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(horizontal = 20.dp), Arrangement.spacedBy(14.dp)) {
            Panel {
                Text(stringResource(R.string.strictness), style = Type.heading)
                Row(Modifier.padding(vertical = 14.dp), Arrangement.spacedBy(8.dp)) {
                    for ((s, name) in listOf(Strictness.SOFT to R.string.soft, Strictness.NORMAL to R.string.normal, Strictness.STRICT to R.string.strict))
                        Choice(stringResource(name), state.strictness == s) { app.store.update { it.copy(strictness = s) } }
                }
                Text(
                    stringResource(R.string.strictness_text, Gatekeeper.maxPass(state.strictness), Gatekeeper.dailyBudget(state.strictness)),
                    style = Type.small, color = Palette.muted,
                )
            }
            Permissions(access)
            Panel {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text(stringResource(R.string.auto_update), style = Type.heading)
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
            Panel(onClick = { runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, "https://github.com/${BuildConfig.REPO}".toUri())) } }) {
                Text(stringResource(R.string.source), style = Type.heading)
                Text(stringResource(R.string.source_text), style = Type.small, color = Palette.muted)
            }
            Spacer(Modifier.height(10.dp))
        }
    }
}
