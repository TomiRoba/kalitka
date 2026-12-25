package io.github.tomiroba.kalitka

import io.github.tomiroba.kalitka.core.*
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class GatekeeperTest {
    private fun ask(
        text: String, minutes: Int = 10, hour: Int = 14, first: Boolean = true, session: Boolean = false,
        today: List<LogEntry> = emptyList(), strictness: Strictness = Strictness.NORMAL,
    ) = Gatekeeper.decide(Request(text, minutes, hour, NOW, session, first, today, strictness))

    private fun entry(text: String, granted: Int, minutesAgo: Int = 120) =
        LogEntry(NOW - minutesAgo * 60_000L, "x", text, 10, granted)

    @Test fun `errands pass`() {
        for (t in listOf("Посмотреть адрес на вечер", "ответить маме", "Нужен код подтверждения", "reply to a client", "найти рецепт борща"))
            assertEquals(t, Answer.GRANT, ask(t).answer)
    }

    @Test fun `boredom does not`() {
        for (t in listOf("скучно", "просто полистать ленту", "хочу посмотреть рилсы", "just want to scroll", "отдохнуть немного"))
            assertEquals(t, Answer.REFUSE, ask(t).answer)
    }

    @Test fun `promising not to scroll is not scrolling`() =
        assertEquals(Answer.GRANT, ask("ответить другу, не буду листать ленту").answer)

    @Test fun `unclear request gets one question, then a refusal`() {
        assertEquals(Answer.ASK_MORE, ask("надо").answer)
        assertEquals(Answer.REFUSE, ask("надо", first = false).answer)
    }

    @Test fun `gibberish never passes`() {
        for (t in listOf("asdfgh", "фывапр", "ааааааа", "ввввв ббббб"))
            assertEquals(t, Answer.REFUSE, ask(t, minutes = 5, first = false).answer)
    }

    @Test fun `asking for more is harder`() {
        assertEquals(Answer.GRANT, ask("ответить маме", 10).answer)
        assertEquals(Answer.REFUSE, ask("ответить маме", 45, first = false).answer)
    }

    @Test fun `pass is capped`() {
        val d = ask("срочно ответить клиенту по проекту и отправить документ", 60)
        assertEquals(Answer.GRANT, d.answer)
        assertEquals(15, d.minutes)
    }

    @Test fun `same excuse twice fails`() {
        val d = ask("ответить маме", first = false, today = listOf(entry("надо ответить маме", 10)))
        assertEquals(Answer.REFUSE, d.answer)
        assertTrue(d.factors.any { it.factor == Factor.REPEATED })
    }

    @Test fun `daily budget is final`() {
        val today = listOf(entry("код банка", 15), entry("адрес врача", 15), entry("заказ такси", 10))
        assertEquals(Answer.REFUSE, ask("срочно ответить клиенту по проекту и отправить документ", 5, today = today).answer)
    }

    @Test fun `last pass only gets what is left`() {
        val d = ask("срочно ответить клиенту по проекту и отправить документ", 15, today = listOf(entry("код банка", 35)))
        assertEquals(5, d.minutes)
    }

    @Test fun `strictness matters`() {
        assertEquals(Answer.GRANT, ask("написать Кате", strictness = Strictness.SOFT).answer)
        assertEquals(Answer.REFUSE, ask("написать Кате", first = false, strictness = Strictness.STRICT).answer)
    }

    @Test fun `durations in text`() {
        val cases = mapOf(
            "на 15 минут" to 15, "20 мин" to 20, "5m" to 5, "на полчаса" to 30, "2 часа" to 120, "на час" to 60,
            "на минутку" to 5, "сейчас надо" to null, "в 3 мая" to null, "for 10 minutes" to 10, "half an hour" to 30,
        )
        for ((t, m) in cases) assertEquals(t, m, Gatekeeper.minutesIn(t))
    }

    private companion object { const val NOW = 1_800_000_000_000L }
}
