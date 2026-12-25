package io.github.tomiroba.kalitka.ui

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.unit.dp
import io.github.tomiroba.kalitka.R
import io.github.tomiroba.kalitka.app
import io.github.tomiroba.kalitka.core.*
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

private sealed interface Line {
    data class Mine(val text: String) : Line
    data class Keeper(val decision: Decision) : Line
}

fun List<LogEntry>.today(): List<LogEntry> {
    val zone = ZoneId.systemDefault()
    val start = LocalDate.now(zone).atStartOfDay(zone).toInstant().toEpochMilli()
    return filter { it.at >= start }
}

@Composable
fun GateScreen(pkg: String, reason: Reason, onLeave: () -> Unit, onOpen: (Int) -> Unit) {
    val app = LocalContext.current.app
    val label = remember(pkg) { app.apps.label(pkg) }
    var lines by remember { mutableStateOf(emptyList<Line>()) }
    var said by remember { mutableStateOf("") }
    var text by remember { mutableStateOf("") }
    var minutes by remember { mutableIntStateOf(5) }
    val last = (lines.lastOrNull() as? Line.Keeper)?.decision
    val granted = last?.takeIf { it.answer == Answer.GRANT }
    val refused = last?.answer == Answer.REFUSE
    val scroll = rememberScrollState()
    LaunchedEffect(lines.size) { scroll.animateScrollTo(scroll.maxValue) }

    fun send() {
        val message = text.trim()
        if (message.isEmpty()) return
        // The answer to a clarifying question is judged together with the first message.
        val whole = if (said.isEmpty()) message else "$said. $message"
        val now = System.currentTimeMillis()
        val state = app.store.state.value
        val decision = Gatekeeper.decide(
            Request(
                whole, minutes, Instant.ofEpochMilli(now).atZone(ZoneId.systemDefault()).hour, now,
                inSession = reason == Reason.SESSION, firstTry = said.isEmpty(), today = state.log.today(), strictness = state.strictness,
            ),
        )
        lines = lines + Line.Mine(message) + Line.Keeper(decision)
        text = ""
        if (decision.answer == Answer.ASK_MORE) said = whole else {
            said = ""
            app.store.update { it.copy(log = (it.log + LogEntry(now, pkg, whole, decision.asked, decision.minutes)).takeLast(300)) }
        }
    }

    val open by animateFloatAsState(if (granted != null) 1f else 0f, tween(900), label = "gate")
    Backdrop()
    Column(Modifier.fillMaxSize().safeDrawingPadding().padding(horizontal = 20.dp)) {
        Column(Modifier.weight(1f).verticalScroll(scroll).padding(vertical = 24.dp), Arrangement.spacedBy(12.dp)) {
            Row(verticalAlignment = Alignment.Bottom, horizontalArrangement = Arrangement.spacedBy(18.dp)) {
                GateArt(1f - 0.75f * open, Modifier.size(100.dp), open = open, entrance = rememberEntrance(1100))
                Column {
                    Text(
                        stringResource(when (reason) { Reason.LIMIT -> R.string.gate_limit; Reason.SCHEDULE -> R.string.gate_schedule; Reason.SESSION -> R.string.gate_session }),
                        style = Type.small, color = Palette.muted,
                    )
                    Text(stringResource(R.string.gate_question, label), style = Type.title)
                }
            }
            Spacer(Modifier.height(8.dp))
            for (line in lines) when (line) {
                is Line.Mine -> Bubble(line.text, mine = true)
                is Line.Keeper -> {
                    Bubble(keeperText(line.decision), mine = false)
                    if (line.decision.answer != Answer.ASK_MORE) Scales(line.decision)
                }
            }
        }
        if (granted != null) {
            Column(Modifier.clip(RoundedCornerShape(24.dp)).background(Palette.gold).padding(20.dp)) {
                Text(stringResource(R.string.pass_for, label), style = Type.small, color = Palette.skyInk)
                Text(duration(granted.minutes), style = Type.title, color = Palette.skyInk)
                Spacer(Modifier.height(14.dp))
                MainButton(stringResource(R.string.pass_open), color = Palette.skyText, ink = Palette.skyInk) { onOpen(granted.minutes) }
            }
        } else {
            if (!refused) {
                Row(Modifier.padding(bottom = 10.dp), Arrangement.spacedBy(8.dp)) {
                    for (m in listOf(5, 10, 15, 30)) Choice(duration(m), minutes == m) { minutes = m }
                }
            }
            Row(verticalAlignment = Alignment.Bottom, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                BasicTextField(
                    text, { text = it.take(300) }, Modifier.weight(1f), maxLines = 4,
                    textStyle = Type.body.copy(color = Palette.cream), cursorBrush = SolidColor(Palette.gold),
                    keyboardOptions = KeyboardOptions(KeyboardCapitalization.Sentences, imeAction = ImeAction.Send),
                    keyboardActions = KeyboardActions(onSend = { send() }),
                    decorationBox = { inner ->
                        Box(Modifier.clip(RoundedCornerShape(20.dp)).background(Palette.raised).padding(16.dp, 15.dp)) {
                            if (text.isEmpty()) Text(stringResource(if (refused) R.string.gate_hint_again else R.string.gate_hint), color = Palette.muted)
                            inner()
                        }
                    },
                )
                if (text.isNotBlank()) QuietButton(stringResource(R.string.send), color = Palette.sage, onClick = ::send)
            }
        }
        Spacer(Modifier.height(8.dp))
        if (refused) MainButton(stringResource(R.string.leave), onClick = onLeave)
        else QuietButton(stringResource(R.string.leave), Modifier.fillMaxWidth(), onClick = onLeave)
        Spacer(Modifier.height(10.dp))
    }
}

@Composable
private fun Bubble(text: String, mine: Boolean) = Box(Modifier.fillMaxWidth(), if (mine) Alignment.CenterEnd else Alignment.CenterStart) {
    val r = 20.dp
    Text(
        text,
        Modifier.widthIn(max = 300.dp)
            .clip(if (mine) RoundedCornerShape(r, r, 5.dp, r) else RoundedCornerShape(r, r, r, 5.dp))
            .background(if (mine) Palette.sage else Palette.raised).padding(16.dp, 12.dp),
        color = if (mine) Palette.ink else Palette.cream,
    )
}

/** Shows what the decision was made of, so it never feels arbitrary. */
@Composable
private fun Scales(d: Decision) = Column(Modifier.padding(start = 4.dp), Arrangement.spacedBy(2.dp)) {
    for ((factor, points) in d.factors) {
        val color: Color = if (points > 0) Palette.sage else Palette.clay
        Text((if (points > 0) "+ " else "− ") + stringResource(factorText(factor)), style = Type.small, color = color)
    }
}

private fun factorText(f: Factor) = when (f) {
    Factor.PURPOSE -> R.string.f_purpose
    Factor.URGENT -> R.string.f_urgent
    Factor.DETAIL -> R.string.f_detail
    Factor.SHORT_ASK -> R.string.f_short
    Factor.LEISURE -> R.string.f_leisure
    Factor.VAGUE -> R.string.f_vague
    Factor.GIBBERISH -> R.string.f_gibberish
    Factor.LONG_ASK -> R.string.f_long
    Factor.REPEATED -> R.string.f_repeated
    Factor.MANY_PASSES -> R.string.f_many
    Factor.RECENT_REFUSAL -> R.string.f_recent
    Factor.LATE -> R.string.f_late
    Factor.IN_SESSION -> R.string.f_session
    Factor.NO_BUDGET -> R.string.f_budget
}

@Composable
private fun keeperText(d: Decision): String = when (d.answer) {
    Answer.GRANT -> if (d.minutes < d.asked) stringResource(R.string.k_less, duration(d.minutes)) else stringResource(R.string.k_grant, duration(d.minutes))
    Answer.ASK_MORE -> stringResource(if (d.factors.any { it.factor == Factor.LONG_ASK }) R.string.k_ask_long else R.string.k_ask)
    Answer.REFUSE -> stringResource(
        when (d.factors.minByOrNull { it.points }?.takeIf { it.points < 0 }?.factor) {
            Factor.NO_BUDGET -> R.string.k_budget
            Factor.GIBBERISH -> R.string.k_gibberish
            Factor.LEISURE -> R.string.k_leisure
            Factor.REPEATED -> R.string.k_repeated
            Factor.LONG_ASK -> R.string.k_long
            Factor.MANY_PASSES -> R.string.k_many
            Factor.LATE -> R.string.k_late
            Factor.IN_SESSION -> R.string.k_session
            else -> R.string.k_refuse
        },
    )
}
