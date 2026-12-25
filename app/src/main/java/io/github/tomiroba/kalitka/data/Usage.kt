package io.github.tomiroba.kalitka.data

import android.app.usage.UsageEvents
import android.app.usage.UsageStatsManager
import android.content.Context
import io.github.tomiroba.kalitka.core.Interval
import io.github.tomiroba.kalitka.core.UseEvent
import io.github.tomiroba.kalitka.core.UseType
import io.github.tomiroba.kalitka.core.intervals
import io.github.tomiroba.kalitka.core.totals
import java.time.LocalDate
import java.time.ZoneId

class Usage(context: Context) {
    private val manager = context.getSystemService(UsageStatsManager::class.java)

    private fun events(from: Long, to: Long): List<UseEvent> {
        val raw = manager.queryEvents(from, to) ?: return emptyList()
        val out = mutableListOf<UseEvent>()
        val e = UsageEvents.Event()
        while (raw.getNextEvent(e)) {
            val type = when (e.eventType) {
                UsageEvents.Event.ACTIVITY_RESUMED -> UseType.RESUMED
                UsageEvents.Event.ACTIVITY_PAUSED -> UseType.PAUSED
                UsageEvents.Event.SCREEN_NON_INTERACTIVE, UsageEvents.Event.KEYGUARD_SHOWN,
                UsageEvents.Event.DEVICE_SHUTDOWN -> UseType.SCREEN_OFF
                else -> continue
            }
            out += UseEvent(e.timeStamp, type, e.packageName.orEmpty(), e.className.orEmpty())
        }
        return out
    }

    fun today(now: Long = System.currentTimeMillis()): Map<String, Long> {
        val start = startOf(LocalDate.now())
        return intervals(events(start, now), start, now).totals(start, now)
    }

    /** The last seven days, oldest first. Android itself keeps only about a week of events. */
    fun week(now: Long = System.currentTimeMillis()): List<Pair<LocalDate, Map<String, Long>>> {
        val today = LocalDate.now()
        val start = startOf(today.minusDays(6))
        val all: List<Interval> = intervals(events(start, now), start, now)
        return (6L downTo 0L).map { today.minusDays(it) }.map { it to all.totals(startOf(it), startOf(it.plusDays(1))) }
    }

    /** The app Android itself considers in front, or null if nothing changed in the last hour. */
    fun inFront(now: Long = System.currentTimeMillis()): String? =
        events(now - 3_600_000, now).lastOrNull { it.type == UseType.RESUMED }?.pkg

    private fun startOf(day: LocalDate) = day.atStartOfDay(ZoneId.systemDefault()).toInstant().toEpochMilli()
}
