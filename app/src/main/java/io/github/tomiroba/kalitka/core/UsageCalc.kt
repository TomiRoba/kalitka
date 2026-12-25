package io.github.tomiroba.kalitka.core

enum class UseType { RESUMED, PAUSED, SCREEN_OFF }

data class UseEvent(val at: Long, val type: UseType, val pkg: String = "", val cls: String = "")

data class Interval(val pkg: String, val from: Long, val to: Long)

/** Turns raw foreground events between [start] and [end] into the stretches each app was in front. */
fun intervals(events: List<UseEvent>, start: Long, end: Long): List<Interval> {
    val out = mutableListOf<Interval>()
    var open: UseEvent? = null
    var seenForeground = false
    fun close(at: Long) {
        open?.let { if (at > it.at) out += Interval(it.pkg, it.at, at) }
        open = null
    }
    for (e in events) when (e.type) {
        UseType.RESUMED -> { close(e.at); open = e; seenForeground = true }
        UseType.PAUSED -> {
            // Already in front when the period began, e.g. a video running over midnight.
            if (!seenForeground && e.at > start) out += Interval(e.pkg, start, e.at)
            seenForeground = true
            if (open?.pkg == e.pkg && open?.cls == e.cls) close(e.at)
        }
        UseType.SCREEN_OFF -> close(e.at)
    }
    close(end)
    return out
}

/** Time per app inside [from, to). */
fun List<Interval>.totals(from: Long, to: Long): Map<String, Long> = buildMap {
    for (i in this@totals) {
        val ms = minOf(i.to, to) - maxOf(i.from, from)
        if (ms > 0) merge(i.pkg, ms, Long::plus)
    }
}
