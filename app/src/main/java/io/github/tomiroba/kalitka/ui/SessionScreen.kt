package io.github.tomiroba.kalitka.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import io.github.tomiroba.kalitka.R
import io.github.tomiroba.kalitka.app
import io.github.tomiroba.kalitka.core.AppState
import io.github.tomiroba.kalitka.core.Session
import io.github.tomiroba.kalitka.core.SessionSetup
import io.github.tomiroba.kalitka.core.phase
import io.github.tomiroba.kalitka.data.Access
import kotlinx.coroutines.delay

@Composable
fun SessionScreen(state: AppState, access: Access, onPick: (Set<String>, (Set<String>) -> Unit) -> Unit) {
    val store = LocalContext.current.app.store
    var now by remember { mutableLongStateOf(System.currentTimeMillis()) }
    val session = state.session
    val phase = session?.phase(now)
    LaunchedEffect(session) { while (session != null) { now = System.currentTimeMillis(); delay(250) } }
    LaunchedEffect(session, phase == null) { if (session != null && session.phase(System.currentTimeMillis()) == null) store.update { it.copy(session = null) } }

    CompositionLocalProvider(LocalContentColor provides Palette.skyText) { Box(Modifier.fillMaxSize()) {
        Hills(Modifier.fillMaxWidth().fillMaxHeight(0.3f).align(Alignment.BottomCenter))
        if (session != null && phase != null) Column(Modifier.fillMaxSize().padding(20.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Text(stringResource(R.string.tab_session), Modifier.fillMaxWidth(), style = Type.title)
            Spacer(Modifier.weight(1f))
            Text(stringResource(if (phase.focus) R.string.focus else R.string.rest), style = Type.heading)
            Text(countdown(phase.endsAt - now), style = Type.huge)
            Text(
                stringResource(R.string.ends_at, clockOf(phase.endsAt)) + if (session.setup.rounds > 1) " · ${phase.round}/${session.setup.rounds}" else "",
                style = Type.small,
            )
            Spacer(Modifier.weight(1f))
            IconRow(session.setup.apps)
            QuietButton(stringResource(R.string.stop_session), Modifier.padding(top = 12.dp), color = Palette.skyInk) { store.update { it.copy(session = null) } }
        } else Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(20.dp), Arrangement.spacedBy(14.dp)) {
            val setup = state.setup
            fun set(s: SessionSetup) = store.update { it.copy(setup = s) }
            Text(stringResource(R.string.tab_session), style = Type.title)
            Text(stringResource(R.string.session_text))
            Glass {
                val pomodoro = setup.rounds > 1
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Choice(stringResource(R.string.session_regular), !pomodoro, onSky = true) { set(setup.copy(focusMin = 45, breakMin = 0, rounds = 1)) }
                    Choice(stringResource(R.string.session_pomodoro), pomodoro, onSky = true) { set(setup.copy(focusMin = 25, breakMin = 5, rounds = 4)) }
                }
                Text(duration(setup.focusMin), Modifier.padding(top = 14.dp), style = Type.title)
                if (pomodoro) Text(stringResource(R.string.pomodoro_text, setup.breakMin, setup.rounds), style = Type.small)
                Slider(
                    setup.focusMin.toFloat(), { set(setup.copy(focusMin = (it / 5).toInt() * 5)) }, valueRange = 10f..180f,
                    colors = SliderDefaults.colors(thumbColor = Palette.skyText, activeTrackColor = Palette.skyText, inactiveTrackColor = Palette.skyText.copy(alpha = 0.25f)),
                )
            }
            Glass(Modifier.clickable { onPick(setup.apps) { store.update { s -> s.copy(setup = s.setup.copy(apps = it)) } } }) {
                Text(stringResource(R.string.session_apps), style = Type.heading)
                Spacer(Modifier.height(10.dp))
                if (setup.apps.isEmpty()) Text(stringResource(R.string.pick_apps)) else IconRow(setup.apps, 36.dp)
            }
            if (!access.ready) Glass { Text(stringResource(R.string.need_access)) }
            MainButton(stringResource(R.string.start_session), color = Palette.skyText, ink = Palette.skyInk, enabled = setup.apps.isNotEmpty() && access.ready) {
                store.update { it.copy(session = Session(System.currentTimeMillis(), setup)) }
            }
        }
    } }
}

@Composable
private fun Glass(modifier: Modifier = Modifier, content: @Composable ColumnScope.() -> Unit) = Column(
    Modifier.fillMaxWidth().clip(RoundedCornerShape(22.dp)).background(Palette.skyInk.copy(alpha = 0.42f)).then(modifier).padding(18.dp),
    content = content,
)

@Composable
private fun Hills(modifier: Modifier) = Canvas(modifier) {
    fun hill(color: Color, vararg p: Float) = drawPath(Path().apply {
        moveTo(0f, size.height); lineTo(0f, size.height * p[0])
        cubicTo(size.width * 0.3f, size.height * p[1], size.width * 0.6f, size.height * p[2], size.width, size.height * p[3])
        lineTo(size.width, size.height); close()
    }, color)
    hill(Palette.current.dusk[2].copy(alpha = 0.35f), 0.35f, 0.0f, 0.55f, 0.15f)
    hill(Palette.skyText.copy(alpha = 0.18f), 0.75f, 0.9f, 0.3f, 0.6f)
}
