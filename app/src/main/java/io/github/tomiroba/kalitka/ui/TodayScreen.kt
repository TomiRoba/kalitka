package io.github.tomiroba.kalitka.ui

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import io.github.tomiroba.kalitka.R
import io.github.tomiroba.kalitka.app
import io.github.tomiroba.kalitka.core.AppState
import io.github.tomiroba.kalitka.core.budget
import io.github.tomiroba.kalitka.data.Access
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import java.time.LocalDate
import java.time.format.DateTimeFormatter

@Composable
fun TodayScreen(state: AppState, access: Access, onSettings: () -> Unit, onAddRule: () -> Unit) {
    val app = LocalContext.current.app
    val owner = LocalLifecycleOwner.current
    val guarded = remember(state.rules) { state.rules.flatMap { it.apps }.toSet() }
    val week by produceState<List<Pair<LocalDate, Map<String, Long>>>?>(null, access.usage) {
        if (access.usage) owner.repeatOnLifecycle(Lifecycle.State.RESUMED) {
            while (true) { value = withContext(Dispatchers.IO) { app.usage.week() }; delay(60_000) }
        }
    }
    // With no rules yet, show everything the user opens by hand.
    val counted = { usage: Map<String, Long> -> if (guarded.isEmpty()) app.apps.opened(usage) else usage.filterKeys { it in guarded } }
    val today = remember(week, guarded) { week?.last()?.second?.let(counted).orEmpty() }
    val day = LocalDate.now()
    val phone = remember(week) { week?.last()?.second?.let(app.apps::opened)?.values?.sum() ?: 0L }
    // The picture shows the limit closest to running out. On entering, the day so far plays out in a moment.
    val budget = budget(state, today, day.dayOfWeek.value)
    val spent = animateFloatAsState(budget.spent, tween(800), label = "spent")
    val entrance = rememberEntrance(1800)

    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 20.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        Row(Modifier.fillMaxWidth().padding(top = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(
                day.format(DateTimeFormatter.ofPattern(stringResource(R.string.date_pattern), LocalConfiguration.current.locales[0])).replaceFirstChar { it.titlecase() },
                Modifier.weight(1f), style = Type.small, color = Palette.muted,
            )
            IconButton(onSettings) { Icon(painterResource(R.drawable.ic_settings), stringResource(R.string.settings), tint = Palette.muted) }
        }
        if (!access.ready) { Permissions(access, Modifier.padding(top = 8.dp)); Spacer(Modifier.height(16.dp)) }
        Spacer(Modifier.height(12.dp))
        Hero(state.hero, { spent.value * easeInOut(entrance()) }, budget.left, Modifier.size(232.dp), rememberPhase())
        Spacer(Modifier.height(22.dp))
        Text(duration((today.values.sum() / 60_000).toInt()), style = Type.huge)
        Text(stringResource(if (guarded.isEmpty()) R.string.total_all else R.string.total_guarded), style = Type.small, color = Palette.muted, textAlign = TextAlign.Center)
        if (guarded.isNotEmpty()) Text(stringResource(R.string.total_phone, duration((phone / 60_000).toInt())), Modifier.padding(top = 2.dp), style = Type.small, color = Palette.muted)
        Spacer(Modifier.height(28.dp))

        if (state.rules.isEmpty()) {
            Panel {
                Text(stringResource(R.string.empty_title), style = Type.heading)
                Text(stringResource(R.string.empty_text), Modifier.padding(top = 6.dp, bottom = 16.dp), color = Palette.muted)
                MainButton(stringResource(R.string.add_rule), onClick = onAddRule)
            }
            Spacer(Modifier.height(14.dp))
        }

        val top = today.entries.filter { it.value >= 60_000 }.sortedByDescending { it.value }.take(6)
        if (top.isNotEmpty()) {
            val max = top.first().value.toFloat()
            Column(Modifier.fillMaxWidth(), Arrangement.spacedBy(14.dp)) {
                for ((pkg, ms) in top) Row(horizontalArrangement = Arrangement.spacedBy(14.dp), verticalAlignment = Alignment.CenterVertically) {
                    AppIcon(pkg)
                    Column(Modifier.weight(1f)) {
                        Row { Text(app.apps.label(pkg), Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis); Text(duration((ms / 60_000).toInt()), color = Palette.muted) }
                        Spacer(Modifier.height(5.dp))
                        Box(Modifier.fillMaxWidth(ms / max).height(4.dp).clip(RoundedCornerShape(2.dp)).background(Palette.sage))
                    }
                }
            }
            Spacer(Modifier.height(28.dp))
        }

        week?.let { days ->
            val sums = days.map { it.first to counted(it.second).values.sum() }
            val max = sums.maxOf { it.second }.coerceAtLeast(1)
            if (sums.count { it.second > 0 } > 1) Panel {
                Text(stringResource(R.string.week), style = Type.heading)
                Row(Modifier.fillMaxWidth().padding(top = 16.dp), Arrangement.spacedBy(8.dp), Alignment.Bottom) {
                    for ((date, ms) in sums) Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                        Box(Modifier.height(90.dp).fillMaxWidth(), Alignment.BottomCenter) {
                            Box(
                                Modifier.fillMaxWidth().fillMaxHeight((ms / max.toFloat()).coerceAtLeast(0.03f))
                                    .clip(RoundedCornerShape(6.dp)).background(if (date == day) Palette.gold else Palette.moss),
                            )
                        }
                        Text(dayName(date.dayOfWeek.value), Modifier.padding(top = 6.dp), style = Type.small, color = Palette.muted)
                    }
                }
            }
            Spacer(Modifier.height(14.dp))
        }

        val log = remember(state.log) { state.log.takeLast(8).reversed() }
        if (log.isNotEmpty()) Panel {
            Text(stringResource(R.string.journal), style = Type.heading)
            for (e in log) Row(Modifier.padding(top = 14.dp), Arrangement.spacedBy(12.dp)) {
                AppIcon(e.pkg, 32.dp)
                Column(Modifier.weight(1f)) {
                    Text(e.text, maxLines = 2, overflow = TextOverflow.Ellipsis)
                    Text(clockOf(e.at), style = Type.small, color = Palette.muted)
                }
                Text(if (e.granted > 0) duration(e.granted) else stringResource(R.string.refused), style = Type.small, color = if (e.granted > 0) Palette.gold else Palette.clay)
            }
        }
        Spacer(Modifier.height(20.dp))
    }
}
