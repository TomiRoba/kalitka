package io.github.tomiroba.kalitka.core

import kotlinx.serialization.Serializable

@Serializable
enum class RuleKind { LIMIT, SCHEDULE }

/** A daily allowance shared by [apps], or a time window during which they stay closed. */
@Serializable
data class Rule(
    val id: String,
    val name: String = "",
    val apps: Set<String> = emptySet(),
    val kind: RuleKind = RuleKind.LIMIT,
    val minutes: Int = 30,
    /** ISO days, Monday = 1. */
    val days: Set<Int> = (1..7).toSet(),
    /** Minutes from midnight. A window with [from] > [to] runs past midnight. */
    val from: Int = 22 * 60,
    val to: Int = 7 * 60,
    val enabled: Boolean = true,
)

@Serializable
data class SessionSetup(
    val apps: Set<String> = emptySet(),
    val focusMin: Int = 45,
    val breakMin: Int = 0,
    val rounds: Int = 1,
)

@Serializable
data class Session(val startedAt: Long, val setup: SessionSetup)

@Serializable
data class Pass(val pkg: String, val until: Long)

@Serializable
data class LogEntry(
    val at: Long,
    val pkg: String,
    val text: String,
    val asked: Int,
    /** Minutes granted, 0 for a refusal. */
    val granted: Int,
)

/** The [rules] that were in force up to the end of [until], an epoch day. */
@Serializable
data class PastRules(val until: Long, val rules: List<Rule>)

@Serializable
enum class Strictness { SOFT, NORMAL, STRICT }

@Serializable
enum class ThemeId { FOREST, LAVENDER, SEA, EMBER, NIGHT, PAPER }

/** The picture of the time left on the main screen. */
@Serializable
enum class HeroId { CANDLE, ECLIPSE, WATER }

@Serializable
data class AppState(
    val rules: List<Rule> = emptyList(),
    val pastRules: List<PastRules> = emptyList(),
    val setup: SessionSetup = SessionSetup(),
    val session: Session? = null,
    val passes: List<Pass> = emptyList(),
    val log: List<LogEntry> = emptyList(),
    val strictness: Strictness = Strictness.NORMAL,
    val autoUpdate: Boolean = true,
    val theme: ThemeId = ThemeId.FOREST,
    val iconFollowsTheme: Boolean = true,
    val liveBackground: Boolean = true,
    val hero: HeroId = HeroId.CANDLE,
)
