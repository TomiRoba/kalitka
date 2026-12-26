package io.github.tomiroba.kalitka

import io.github.tomiroba.kalitka.core.*
import org.junit.Assert.*
import org.junit.Test
import java.time.LocalDateTime
import java.time.ZoneOffset

class RulesTest {
    // 2026-12-25 is a Friday (5).
    private fun ms(day: Int, h: Int, m: Int = 0) = LocalDateTime.of(2026, 12, day, h, m).toInstant(ZoneOffset.UTC).toEpochMilli()
    private fun check(state: AppState, now: Long, usedMin: Int = 0) =
        evaluate(state, "a", now, ZoneOffset.UTC) { usedMin * 60_000L }

    private val limit = Rule("1", apps = setOf("a", "b"), minutes = 30)
    private val night = Rule("2", apps = setOf("a"), kind = RuleKind.SCHEDULE, days = setOf(5))

    @Test fun limits() {
        val s = AppState(rules = listOf(limit))
        assertEquals(Verdict.Allow(10 * 60_000L), check(s, ms(25, 12), 20))
        assertEquals(Verdict.Block(Reason.LIMIT), check(s, ms(25, 12), 30))
        assertEquals(Verdict.Allow(null), check(AppState(rules = listOf(limit.copy(enabled = false))), ms(25, 12), 30))
        assertTrue(check(AppState(rules = listOf(limit.copy(days = setOf(1)))), ms(25, 12), 30) is Verdict.Allow)
    }

    @Test fun `overnight window belongs to the day it starts`() {
        val s = AppState(rules = listOf(night))
        assertTrue(check(s, ms(25, 6)) is Verdict.Allow)
        assertEquals(Verdict.Block(Reason.SCHEDULE), check(s, ms(25, 23)))
        assertEquals(Verdict.Block(Reason.SCHEDULE), check(s, ms(26, 6, 59)))
        assertTrue(check(s, ms(26, 7)) is Verdict.Allow)
        assertTrue(check(s, ms(26, 23)) is Verdict.Allow)
    }

    @Test fun `pass opens and expires`() {
        val now = ms(25, 12)
        val s = AppState(rules = listOf(limit), passes = listOf(Pass("a", now + 60_000)))
        assertEquals(Verdict.Allow(60_000), check(s, now, 99))
        assertEquals(Verdict.Block(Reason.LIMIT), check(s, now + 60_000, 99))
    }

    @Test fun `pomodoro opens on breaks`() {
        val t = ms(25, 12)
        val s = AppState(session = Session(t, SessionSetup(setOf("a"), 25, 5, 2)))
        assertEquals(Verdict.Block(Reason.SESSION), check(s, t))
        assertEquals(Verdict.Allow(5 * 60_000L), check(s, t + 25 * 60_000L))
        assertEquals(Verdict.Block(Reason.SESSION), check(s, t + 30 * 60_000L))
        assertEquals(Verdict.Allow(null), check(s, t + 55 * 60_000L))
    }

    @Test fun `budget follows the tightest limit`() {
        val s = AppState(rules = listOf(limit, limit.copy(id = "3", apps = setOf("c"), minutes = 100), night))
        assertEquals(Budget(0f, null), budget(AppState(rules = listOf(night)), emptyMap(), 5))
        assertEquals(Budget(0.5f, 15), budget(s, mapOf("a" to 10 * 60_000L, "b" to 5 * 60_000L, "c" to 20 * 60_000L), 5))
        assertEquals(1, budget(s, mapOf("a" to 30 * 60_000L - 1), 5).left)
        assertEquals(Budget(1f, 0), budget(s, mapOf("a" to 99 * 60_000L), 5))
    }

    @Test fun `a limit says what is left and what went over`() {
        fun use(ms: Long) = limits(listOf(limit, night), mapOf("a" to ms, "c" to 1), 5).single()
        assertEquals(listOf(20, 0), use(10 * 60_000L).run { listOf(left, over) })
        assertEquals(listOf(0, 0), use(30 * 60_000L).run { listOf(left, over) })
        assertEquals(listOf(0, 12), use(42 * 60_000L).run { listOf(left, over) })
        assertTrue(limits(listOf(limit.copy(days = setOf(1)), limit.copy(enabled = false)), emptyMap(), 5).isEmpty())
    }

    @Test fun `past days keep their rules`() {
        fun AppState.change(day: Long, minutes: Int) = rememberRules(this, copy(rules = listOf(limit.copy(minutes = minutes))), day)
        fun AppState.minutesOn(day: Long) = rulesOn(day).firstOrNull()?.minutes
        // Two changes on day 100, one on day 103.
        val s = AppState().change(100, 30).change(100, 45).change(103, 60)
        assertEquals(listOf(null, 45, 45, 60, 60), listOf(99L, 100, 102, 103, 104).map { s.minutesOn(it) })
        assertEquals(s, rememberRules(s, s, 110))
        assertEquals(listOf(119L), s.change(120, 5).pastRules.map { it.until })
    }

    @Test fun usage() {
        val ev = listOf(
            UseEvent(100, UseType.PAUSED, "a", "1"),
            UseEvent(200, UseType.RESUMED, "b", "1"),
            UseEvent(250, UseType.PAUSED, "b", "1"),
            UseEvent(251, UseType.RESUMED, "b", "2"),
            UseEvent(300, UseType.SCREEN_OFF),
            UseEvent(400, UseType.RESUMED, "a", "1"),
        )
        val list = intervals(ev, 0, 500)
        assertEquals(mapOf("a" to 200L, "b" to 99L), list.totals(0, 500))
        assertEquals(mapOf("a" to 50L), list.totals(450, 500))
    }
}
