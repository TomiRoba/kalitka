package io.github.tomiroba.kalitka.ui

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import io.github.tomiroba.kalitka.R
import io.github.tomiroba.kalitka.app
import io.github.tomiroba.kalitka.core.AppState
import io.github.tomiroba.kalitka.core.LimitUse
import io.github.tomiroba.kalitka.core.limits
import io.github.tomiroba.kalitka.core.rulesOn
import kotlinx.coroutines.delay
import java.time.LocalDate
import java.time.format.DateTimeFormatter

private const val OPEN_MS = 260

/** One day of the week panel. [counted] are the apps with limits, or every app while there are no rules. */
private class Day(val date: LocalDate, val counted: Map<String, Long>, val phone: Long, val limits: List<LimitUse>)

private fun minutes(ms: Long) = (ms / 60_000).toInt()

/** Seven bars. A tap on one opens that day below, a second tap closes it. */
@Composable
fun WeekPanel(state: AppState, week: List<Pair<LocalDate, Map<String, Long>>>, counted: (Map<String, Long>) -> Map<String, Long>) {
    val apps = LocalContext.current.app.apps
    val days = remember(week, state.rules, state.pastRules) {
        week.map { (date, usage) ->
            Day(date, counted(usage), apps.opened(usage).values.sum(), limits(state.rulesOn(date.toEpochDay()), usage, date.dayOfWeek.value))
        }
    }
    var picked by rememberSaveable { mutableStateOf<Long?>(null) }
    val requester = remember { BringIntoViewRequester() }
    LaunchedEffect(picked) { if (picked != null) { delay(OPEN_MS + 40L); requester.bringIntoView() } }

    Panel(Modifier.bringIntoViewRequester(requester)) {
        Text(stringResource(R.string.week), style = Type.heading)
        val max = days.maxOf { it.counted.values.sum() }.coerceAtLeast(1)
        Row(Modifier.fillMaxWidth().padding(top = 10.dp)) {
            for (day in days) Bar(day, max, day === days.last(), day.date.toEpochDay() == picked, Modifier.weight(1f)) {
                picked = day.date.toEpochDay().takeIf { it != picked }
            }
        }
        AnimatedContent(
            days.find { it.date.toEpochDay() == picked },
            transitionSpec = { fadeIn(tween(OPEN_MS)) togetherWith fadeOut(tween(OPEN_MS / 2)) using SizeTransform { _, _ -> tween(OPEN_MS) } },
            contentKey = { it?.date }, label = "day",
        ) { if (it == null) Spacer(Modifier.fillMaxWidth()) else Details(it) }
    }
}

@Composable
private fun Bar(day: Day, max: Long, isToday: Boolean, selected: Boolean, modifier: Modifier, onClick: () -> Unit) {
    val used = day.counted.values.sum()
    val spoken = "${fullDate(day.date)}, ${duration(minutes(used))}"
    Column(
        modifier.clip(RoundedCornerShape(12.dp)).background(if (selected) Palette.line else Color.Transparent)
            .selectable(selected, role = Role.Tab, onClick = onClick).padding(horizontal = 4.dp, vertical = 6.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box(Modifier.height(90.dp).fillMaxWidth(), Alignment.BottomCenter) {
            Box(
                Modifier.fillMaxWidth().fillMaxHeight((used / max.toFloat()).coerceAtLeast(0.03f))
                    .clip(RoundedCornerShape(6.dp)).background(if (isToday) Palette.gold else if (selected) Palette.sage else Palette.moss),
            )
        }
        Text(
            dayName(day.date.dayOfWeek.value), Modifier.padding(top = 6.dp).semantics { contentDescription = spoken },
            style = Type.small, color = if (selected) Palette.cream else Palette.muted, maxLines = 1,
        )
    }
}

@Composable
private fun Details(day: Day) = Column(Modifier.fillMaxWidth().padding(top = 18.dp)) {
    Text(fullDate(day.date), style = Type.heading)
    Row(Modifier.padding(top = 12.dp), Arrangement.spacedBy(14.dp)) {
        // Without rules both numbers would be the same.
        if (day.counted.values.sum() != day.phone) Figure(day.counted.values.sum(), stringResource(R.string.day_guarded), Modifier.weight(1f))
        Figure(day.phone, stringResource(R.string.day_phone), Modifier.weight(1f))
    }

    Text(stringResource(R.string.tab_rules), Modifier.padding(top = 20.dp), style = Type.small, color = Palette.muted)
    if (day.limits.isEmpty()) Text(stringResource(R.string.day_no_limits), Modifier.padding(top = 6.dp))
    for (l in day.limits) Column(Modifier.padding(top = 10.dp)) {
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Text(ruleTitle(l.rule), Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(
                when {
                    l.over > 0 -> stringResource(R.string.limit_over, duration(l.over))
                    l.left == 0 -> stringResource(R.string.limit_done)
                    else -> stringResource(R.string.limit_left, duration(l.left))
                },
                color = if (l.left == 0) Palette.clay else Palette.gold,
            )
        }
        Text(stringResource(R.string.limit_of, duration(minutes(l.used)), duration(l.rule.minutes)), style = Type.small, color = Palette.muted)
        Box(Modifier.padding(top = 7.dp).fillMaxWidth().height(4.dp).clip(RoundedCornerShape(2.dp)).background(Palette.line)) {
            Box(Modifier.fillMaxWidth(l.spent).fillMaxHeight().background(if (l.left == 0) Palette.clay else Palette.gold))
        }
    }

    if (day.counted.any { it.value >= 60_000 }) {
        Text(stringResource(R.string.apps), Modifier.padding(top = 20.dp, bottom = 10.dp), style = Type.small, color = Palette.muted)
        AppBars(day.counted)
    }
}

@Composable
private fun Figure(ms: Long, caption: String, modifier: Modifier) = Column(modifier) {
    Text(duration(minutes(ms)), style = Type.title)
    Text(caption, style = Type.small, color = Palette.muted)
}

/** The most used apps, each with a bar relative to the first one. */
@Composable
fun AppBars(usage: Map<String, Long>) {
    val apps = LocalContext.current.app.apps
    val top = usage.entries.filter { it.value >= 60_000 }.sortedByDescending { it.value }.take(6)
    Column(Modifier.fillMaxWidth(), Arrangement.spacedBy(14.dp)) {
        for ((pkg, ms) in top) key(pkg) {
            Row(horizontalArrangement = Arrangement.spacedBy(14.dp), verticalAlignment = Alignment.CenterVertically) {
                AppIcon(pkg)
                Column(Modifier.weight(1f)) {
                    Row { Text(apps.label(pkg), Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis); Text(duration(minutes(ms)), color = Palette.muted) }
                    Spacer(Modifier.height(5.dp))
                    Box(Modifier.fillMaxWidth(ms / top.first().value.toFloat()).height(4.dp).clip(RoundedCornerShape(2.dp)).background(Palette.sage))
                }
            }
        }
    }
}

@Composable
fun fullDate(date: LocalDate): String =
    date.format(DateTimeFormatter.ofPattern(stringResource(R.string.date_pattern), LocalConfiguration.current.locales[0])).replaceFirstChar { it.titlecase() }
