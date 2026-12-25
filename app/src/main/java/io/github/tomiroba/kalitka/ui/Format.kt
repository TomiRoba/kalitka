package io.github.tomiroba.kalitka.ui

import android.content.Context
import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import io.github.tomiroba.kalitka.R
import java.time.DayOfWeek
import java.time.Instant
import java.time.ZoneId
import java.time.format.TextStyle
import java.util.Locale

@Composable
fun duration(minutes: Int): String {
    val h = minutes / 60
    val m = minutes % 60
    return when {
        h == 0 -> stringResource(R.string.dur_m, m)
        m == 0 -> stringResource(R.string.dur_h, h)
        else -> stringResource(R.string.dur_hm, h, m)
    }
}

/** The same outside of Compose. */
fun Context.duration(minutes: Int): String {
    val h = minutes / 60
    val m = minutes % 60
    return if (h == 0) getString(R.string.dur_m, m) else if (m == 0) getString(R.string.dur_h, h) else getString(R.string.dur_hm, h, m)
}

fun clock(minutes: Int) = "%02d:%02d".format(Locale.ROOT, minutes / 60 % 24, minutes % 60)

fun clockOf(at: Long): String = Instant.ofEpochMilli(at).atZone(ZoneId.systemDefault()).let { clock(it.hour * 60 + it.minute) }

fun countdown(ms: Long): String {
    val s = (ms + 999) / 1000
    return if (s >= 3600) "%d:%02d:%02d".format(Locale.ROOT, s / 3600, s / 60 % 60, s % 60) else "%02d:%02d".format(Locale.ROOT, s / 60, s % 60)
}

fun dayName(day: Int): String = DayOfWeek.of(day).getDisplayName(TextStyle.SHORT_STANDALONE, Locale.getDefault())
    .replaceFirstChar { it.titlecase() }

@Composable
fun daysText(days: Set<Int>) = when (days) {
    (1..7).toSet() -> stringResource(R.string.days_all)
    (1..5).toSet() -> stringResource(R.string.days_work)
    setOf(6, 7) -> stringResource(R.string.days_weekend)
    else -> days.sorted().joinToString(", ", transform = ::dayName)
}
