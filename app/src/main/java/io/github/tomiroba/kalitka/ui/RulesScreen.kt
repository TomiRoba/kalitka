package io.github.tomiroba.kalitka.ui

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import io.github.tomiroba.kalitka.R
import io.github.tomiroba.kalitka.app
import io.github.tomiroba.kalitka.core.AppState
import io.github.tomiroba.kalitka.core.Rule
import io.github.tomiroba.kalitka.core.RuleKind

@Composable
fun RulesScreen(state: AppState, onEdit: (Rule) -> Unit) {
    val app = LocalContext.current.app
    Column(Modifier.fillMaxSize().padding(horizontal = 20.dp)) {
        Text(stringResource(R.string.tab_rules), Modifier.padding(top = 20.dp, bottom = 16.dp), style = Type.title)
        LazyColumn(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            if (state.rules.isEmpty()) item { Text(stringResource(R.string.empty_text), color = Palette.muted) }
            items(state.rules, key = { it.id }) { r ->
                Panel(onClick = { onEdit(r) }) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text(ruleTitle(r), style = Type.heading)
                            Text(
                                (if (r.kind == RuleKind.LIMIT) stringResource(R.string.per_day, duration(r.minutes)) else "${clock(r.from)} – ${clock(r.to)}") + " · " + daysText(r.days),
                                Modifier.padding(top = 2.dp, bottom = 12.dp), style = Type.small, color = Palette.muted,
                            )
                            IconRow(r.apps)
                        }
                        Switch(r.enabled, { on -> app.store.update { s -> s.copy(rules = s.rules.map { if (it.id == r.id) it.copy(enabled = on) else it }) } }, colors = switchColors())
                    }
                }
            }
        }
        MainButton(stringResource(R.string.add_rule), Modifier.padding(vertical = 12.dp)) { onEdit(newRule()) }
    }
}

@Composable
private fun ruleTitle(r: Rule): String {
    val apps = LocalContext.current.app.apps
    return r.name.ifBlank { r.apps.take(2).joinToString(", ") { apps.label(it) } + if (r.apps.size > 2) "…" else "" }
}

@Composable
fun switchColors() = SwitchDefaults.colors(
    checkedTrackColor = Palette.sage, checkedThumbColor = Palette.ground,
    uncheckedTrackColor = Palette.ground, uncheckedThumbColor = Palette.muted, uncheckedBorderColor = Palette.muted,
)

@OptIn(ExperimentalLayoutApi::class, ExperimentalMaterial3Api::class)
@Composable
fun RuleEditor(initial: Rule, isNew: Boolean, onPick: (Set<String>, (Set<String>) -> Unit) -> Unit, onClose: () -> Unit) {
    val app = LocalContext.current.app
    var r by remember(initial.id) { mutableStateOf(initial) }
    var timeFor by remember { mutableStateOf<Boolean?>(null) }
    Column(Modifier.fillMaxSize().imePadding()) {
        TopBar(stringResource(if (isNew) R.string.new_rule else R.string.edit_rule), onClose)
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(horizontal = 20.dp), Arrangement.spacedBy(14.dp)) {
            Field(r.name, stringResource(R.string.rule_name), Modifier.fillMaxWidth()) { r = r.copy(name = it.take(40)) }
            Panel(onClick = { onPick(r.apps) { r = r.copy(apps = it) } }) {
                Text(stringResource(R.string.apps), style = Type.heading)
                Spacer(Modifier.height(12.dp))
                if (r.apps.isEmpty()) Text(stringResource(R.string.pick_apps), color = Palette.sage) else IconRow(r.apps, 36.dp)
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Choice(stringResource(R.string.kind_limit), r.kind == RuleKind.LIMIT) { r = r.copy(kind = RuleKind.LIMIT) }
                Choice(stringResource(R.string.kind_schedule), r.kind == RuleKind.SCHEDULE) { r = r.copy(kind = RuleKind.SCHEDULE) }
            }
            if (r.kind == RuleKind.LIMIT) Panel {
                Text(stringResource(R.string.limit_hint), style = Type.small, color = Palette.muted)
                Text(duration(r.minutes), Modifier.padding(vertical = 6.dp), style = Type.title)
                Slider(
                    r.minutes.toFloat(), { r = r.copy(minutes = (it / 5).toInt() * 5) }, valueRange = 5f..240f,
                    colors = SliderDefaults.colors(thumbColor = Palette.sage, activeTrackColor = Palette.sage, inactiveTrackColor = Palette.line),
                )
            } else Panel {
                Text(stringResource(R.string.schedule_hint), style = Type.small, color = Palette.muted)
                Row(Modifier.padding(top = 8.dp), Arrangement.spacedBy(8.dp), Alignment.CenterVertically) {
                    TextButton({ timeFor = true }) { Text(clock(r.from), style = Type.title, color = Palette.cream) }
                    Text("–", style = Type.title, color = Palette.muted)
                    TextButton({ timeFor = false }) { Text(clock(r.to), style = Type.title, color = Palette.cream) }
                }
            }
            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                for (d in 1..7) Choice(dayName(d), d in r.days) { r = r.copy(days = if (d in r.days) r.days - d else r.days + d) }
            }
            if (!isNew) QuietButton(stringResource(R.string.delete), color = Palette.clay) {
                app.store.update { s -> s.copy(rules = s.rules.filter { it.id != r.id }) }
                onClose()
            }
        }
        MainButton(stringResource(R.string.save), Modifier.padding(20.dp, 10.dp, 20.dp, 16.dp), enabled = r.apps.isNotEmpty() && r.days.isNotEmpty()) {
            app.store.update { s -> s.copy(rules = if (isNew) s.rules + r else s.rules.map { if (it.id == r.id) r else it }) }
            onClose()
        }
    }
    timeFor?.let { start ->
        val time = rememberTimePickerState((if (start) r.from else r.to) / 60, (if (start) r.from else r.to) % 60, is24Hour = true)
        AlertDialog(
            { timeFor = null },
            confirmButton = {
                TextButton({
                    val t = time.hour * 60 + time.minute
                    r = if (start) r.copy(from = t) else r.copy(to = t)
                    timeFor = null
                }) { Text(stringResource(R.string.done)) }
            },
            dismissButton = { TextButton({ timeFor = null }) { Text(stringResource(R.string.cancel)) } },
            text = { TimePicker(time) },
        )
    }
}
