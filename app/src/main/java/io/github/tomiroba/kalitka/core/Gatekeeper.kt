package io.github.tomiroba.kalitka.core

import kotlin.math.max

/** Everything that can tip the scales. Points are added up and compared with a threshold. */
enum class Factor {
    PURPOSE, URGENT, DETAIL, SHORT_ASK,
    LEISURE, VAGUE, GIBBERISH, LONG_ASK, REPEATED, MANY_PASSES, RECENT_REFUSAL, LATE, IN_SESSION, NO_BUDGET,
}

data class Weighed(val factor: Factor, val points: Int)

enum class Answer { GRANT, REFUSE, ASK_MORE }

data class Decision(val answer: Answer, val asked: Int, val minutes: Int, val factors: List<Weighed>)

data class Request(
    val text: String,
    /** Used when the text itself names no duration. */
    val pickedMinutes: Int,
    val hour: Int,
    val now: Long,
    val inSession: Boolean,
    val firstTry: Boolean,
    /** Today's requests only. */
    val today: List<LogEntry>,
    val strictness: Strictness,
)

/**
 * A small rule-based gatekeeper. It is not a language model: it looks for familiar word stems,
 * weighs how much is asked and how often, and always explains itself through [Decision.factors].
 */
object Gatekeeper {
    fun maxPass(s: Strictness) = when (s) { Strictness.SOFT -> 20; Strictness.NORMAL -> 15; Strictness.STRICT -> 10 }
    fun dailyBudget(s: Strictness) = when (s) { Strictness.SOFT -> 60; Strictness.NORMAL -> 40; Strictness.STRICT -> 20 }
    private fun threshold(s: Strictness) = when (s) { Strictness.SOFT -> 1; Strictness.NORMAL -> 2; Strictness.STRICT -> 3 }

    // Stems, grouped by kind of errand: two different kinds in one request weigh more than one.
    private val purposes = listOf(
        "ответ напис напиш сообщ переписк связат позвон созвон звон reply answer messag text call contact dm",
        "адрес маршрут карт такси билет заказ доставк заброн брон address direction map taxi ticket order deliver book",
        "код парол подтверд оплат счет перевод банк документ code password verif pay invoice bank document",
        "работ рабоч клиент коллег начальник проект задач встреч work client boss project meeting task",
        "учеб урок учит домашк экзамен лекц инструкц рецепт ремонт почин study lesson homework exam lecture tutorial recipe repair fix",
        "врач больниц аптек лекарств мам пап родител ребен сын доч школ doctor hospital pharmac medicin mom dad parent kid school",
        "опубликов выложит загрузит отправ скачат publish post upload send download",
        "расписан время_работы номер контакт schedule hours number",
    ).map { it.split(" ") }
    private val urgent = "срочн важн экстрен авари опазд urgent emergenc important late asap".split(" ")
    private val leisure = ("скучн скук полист листа лент рилс reels шортс shorts залип развле мем мемы мемас отдохн отдых " +
        "расслаб просто поигра тикток bored boring scroll feed browse meme relax chill fun just").split(" ")
    private val stop = ("я мне меня мой моя мы он она оно они и а но в во на с со к ко у о об за из от до по для что чтобы как " +
        "это этот эта надо нужно хочу можно пожалуйста очень там тут ну да нет же бы ли не без минут минуту минутку минуты мин час часа " +
        "i me my we he she it they the a an and or but in on at to of for with from is am are be need want please can could " +
        "that this so very no not without minute minutes min hour hours").split(" ").toSet()
    private val negations = setOf("не", "без", "нет", "not", "no", "without", "don't", "dont", "won't", "wont")
    private val keyboardRuns = listOf("qwertyuiop", "asdfghjkl", "zxcvbnm", "йцукенгшщзхъ", "фывапролджэ", "ячсмитьбю")
    private const val VOWELS = "аеиоуыэюяaeiouy"

    fun decide(r: Request): Decision {
        val words = words(r.text)
        val meaningful = words.filter { it !in stop && it.any(Char::isLetter) }
        val asked = (minutesIn(r.text) ?: r.pickedMinutes).coerceIn(1, 24 * 60)
        val factors = mutableListOf<Weighed>()
        fun add(f: Factor, points: Int) { factors += Weighed(f, points) }

        val kinds = purposes.count { stems -> meaningful.any { w -> stems.any(w::startsWith) } }
        val idle = words.withIndex().any { (i, w) ->
            leisure.any(w::startsWith) && words.subList(max(0, i - 3), i).none { it in negations }
        }
        val nonsense = meaningful.isNotEmpty() && meaningful.count(::isGibberish) * 2 >= meaningful.size

        if (nonsense) add(Factor.GIBBERISH, -3)
        if (kinds > 0) add(Factor.PURPOSE, if (kinds > 1) 3 else 2)
        if (meaningful.any { w -> urgent.any(w::startsWith) }) add(Factor.URGENT, 1)
        val distinct = meaningful.distinct().count { w -> leisure.none(w::startsWith) }
        when {
            nonsense -> Unit
            distinct >= 6 -> add(Factor.DETAIL, 2)
            distinct >= 3 -> add(Factor.DETAIL, 1)
            distinct <= 1 -> add(Factor.VAGUE, -1)
        }
        if (idle) add(Factor.LEISURE, -2)
        when {
            asked <= 5 -> add(Factor.SHORT_ASK, 1)
            asked > 30 -> add(Factor.LONG_ASK, -2)
            asked > 15 -> add(Factor.LONG_ASK, -1)
        }

        val granted = r.today.filter { it.granted > 0 }
        if (granted.any { similar(words(it.text), words) }) add(Factor.REPEATED, -2)
        if (granted.size > 1) add(Factor.MANY_PASSES, -(granted.size - 1).coerceAtMost(3))
        if (r.today.any { it.granted == 0 && r.now - it.at < 10 * 60_000 }) add(Factor.RECENT_REFUSAL, -1)
        if (r.hour >= 23 || r.hour < 5) add(Factor.LATE, -1)
        if (r.inSession) add(Factor.IN_SESSION, -1)

        val budget = dailyBudget(r.strictness) - granted.sumOf { it.granted }
        if (budget <= 0) {
            add(Factor.NO_BUDGET, -5)
            return Decision(Answer.REFUSE, asked, 0, factors)
        }
        val score = factors.sumOf { it.points }
        return when {
            score >= threshold(r.strictness) ->
                Decision(Answer.GRANT, asked, minOf(asked, maxPass(r.strictness), budget), factors)
            // Nothing recognisable either way: worth one clarifying question.
            r.firstTry && !idle -> Decision(Answer.ASK_MORE, asked, 0, factors)
            else -> Decision(Answer.REFUSE, asked, 0, factors)
        }
    }

    fun words(text: String) =
        text.lowercase().replace('ё', 'е').split(Regex("[^\\p{L}\\p{N}'_]+")).filter { it.isNotEmpty() }

    fun minutesIn(text: String): Int? {
        val t = text.lowercase()
        Regex("(\\d{1,3})\\s*(?:м(?:ин\\p{L}*)?|m(?:in\\p{L}*)?)(?!\\p{L})").find(t)?.let { return it.groupValues[1].toInt() }
        Regex("(\\d{1,2})\\s*(?:ч(?:ас\\p{L}*)?|h(?:ours?|rs?)?)(?!\\p{L})").find(t)?.let { return it.groupValues[1].toInt() * 60 }
        if ("полчаса" in t || "half an hour" in t) return 30
        if (Regex("(?<!\\p{L})(на час|an hour)(?!\\p{L})").containsMatchIn(t)) return 60
        if (Regex("(?<!\\p{L})(минутк\\p{L}*|на минуту|a minute)(?!\\p{L})").containsMatchIn(t)) return 5
        return null
    }

    private fun isGibberish(w: String): Boolean {
        if (w.any(Char::isDigit)) return false
        val noVowels = w.length >= 4 && w.none { it in VOWELS }
        val stuck = Regex("(.)\\1{3,}").containsMatchIn(w)
        val run = w.length >= 4 && keyboardRuns.any { row -> w.windowed(4).any(row::contains) }
        return noVowels || stuck || run
    }

    private fun similar(a: List<String>, b: List<String>): Boolean {
        fun stems(l: List<String>) = l.filter { it !in stop }.map { it.take(5) }.toSet()
        val x = stems(a)
        val y = stems(b)
        if (x.isEmpty() || y.isEmpty()) return false
        return (x intersect y).size.toDouble() / minOf(x.size, y.size) >= 0.6
    }
}
