package io.github.tomiroba.kalitka.core

import java.time.Instant
import java.time.ZoneId
import java.time.ZonedDateTime

enum class Reason { LIMIT, SCHEDULE, SESSION }

sealed interface Verdict {
    data class Block(val reason: Reason) : Verdict

    /** [recheckIn] is how long this stays true, in ms; null when no rule concerns the app. */
    data class Allow(val recheckIn: Long?) : Verdict
}

data class Phase(val focus: Boolean, val round: Int, val endsAt: Long)

private const val MIN = 60_000L

/** Current phase of the session, or null once it is over. There is no break after the last round. */
fun Session.phase(now: Long): Phase? {
    var t = startedAt
    for (round in 1..setup.rounds) {
        t += setup.focusMin * MIN
        if (now < t) return Phase(true, round, t)
        if (round < setup.rounds && setup.breakMin > 0) {
            t += setup.breakMin * MIN
            if (now < t) return Phase(false, round, t)
        }
    }
    return null
}

/** The moment the window covering [at] closes, or null if [at] is outside of it. */
fun Rule.windowEnd(at: ZonedDateTime): ZonedDateTime? {
    val midnight = at.toLocalDate().atStartOfDay(at.zone)
    val minute = at.hour * 60 + at.minute
    val today = at.dayOfWeek.value
    val yesterday = at.minusDays(1).dayOfWeek.value
    val overnight = from >= to
    return when {
        !overnight -> if (today in days && minute in from until to) midnight.plusMinutes(to.toLong()) else null
        today in days && minute >= from -> midnight.plusDays(1).plusMinutes(to.toLong())
        yesterday in days && minute < to -> midnight.plusMinutes(to.toLong())
        else -> null
    }
}

/** How a daily limit was used, with [used] in ms. */
data class LimitUse(val rule: Rule, val used: Long) {
    private val whole get() = rule.minutes * MIN

    /** From 0 to 1. */
    val spent get() = (used / whole.toFloat()).coerceIn(0f, 1f)

    /** Minutes, rounded up: 0 appears only when the gate is really closed. */
    val left get() = (((whole - used).coerceAtLeast(0) + MIN - 1) / MIN).toInt()

    /** Full minutes beyond the limit, spent on passes. */
    val over get() = ((used - whole).coerceAtLeast(0) / MIN).toInt()
}

/** The limits of a day and the time used from them. */
fun limits(rules: List<Rule>, usage: Map<String, Long>, weekday: Int): List<LimitUse> =
    rules.filter { it.enabled && it.kind == RuleKind.LIMIT && weekday in it.days && it.minutes > 0 }
        .map { r -> LimitUse(r, r.apps.sumOf { usage[it] ?: 0L }) }

/** [spent] goes from 0 to 1. [left] is in minutes, null when there is no limit today. */
data class Budget(val spent: Float, val left: Int?)

/** The state of today's most used-up limit. */
fun budget(state: AppState, today: Map<String, Long>, weekday: Int): Budget =
    limits(state.rules, today, weekday).maxByOrNull { it.spent }?.let { Budget(it.spent, it.left) } ?: Budget(0f, null)

/** The rules as they stood at the end of [day], so that changing a limit does not rewrite the week. */
fun AppState.rulesOn(day: Long): List<Rule> = pastRules.filter { it.until >= day }.minByOrNull { it.until }?.rules ?: rules

/** Keeps the rules of the days before [today] when [next] changes them. A week is all the main screen shows. */
fun rememberRules(before: AppState, next: AppState, today: Long): AppState {
    if (next.rules == before.rules || before.pastRules.any { it.until == today - 1 }) return next
    return next.copy(pastRules = before.pastRules.filter { it.until >= today - 7 } + PastRules(today - 1, before.rules))
}

/** [usedToday] returns the time spent today across the given apps, in ms. */
fun evaluate(
    state: AppState,
    pkg: String,
    now: Long,
    zone: ZoneId = ZoneId.systemDefault(),
    usedToday: (Set<String>) -> Long,
): Verdict {
    state.passes.filter { it.pkg == pkg && it.until > now }.maxOfOrNull { it.until }
        ?.let { return Verdict.Allow(it - now) }

    val at = Instant.ofEpochMilli(now).atZone(zone)
    var recheck: Long? = null
    fun soonest(ms: Long) { recheck = minOf(recheck ?: ms, ms) }

    state.session?.takeIf { pkg in it.setup.apps }?.phase(now)?.let {
        if (it.focus) return Verdict.Block(Reason.SESSION)
        soonest(it.endsAt - now)
    }

    val rules = state.rules.filter { it.enabled && pkg in it.apps }
    for (rule in rules.filter { it.kind == RuleKind.SCHEDULE }) {
        if (rule.windowEnd(at) != null) return Verdict.Block(Reason.SCHEDULE)
        soonest(MIN)
    }
    for (rule in rules.filter { it.kind == RuleKind.LIMIT }) {
        if (at.dayOfWeek.value !in rule.days) { soonest(MIN); continue }
        val left = rule.minutes * MIN - usedToday(rule.apps)
        if (left <= 0) return Verdict.Block(Reason.LIMIT)
        soonest(left)
    }
    return Verdict.Allow(recheck)
}
