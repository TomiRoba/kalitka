package io.github.tomiroba.kalitka.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/** Lines a [QuietButton] up with the text above it. */
val flush = Modifier.offset(x = (-14).dp)

object Palette {
    val ground = Color(0xFF10150F)
    val raised = Color(0xFF1B221A)
    val line = Color(0xFF2C352A)
    val cream = Color(0xFFECEBDD)
    val muted = Color(0xFFA0AB99)
    val sage = Color(0xFFA9BE94)
    val moss = Color(0xFF3E5A43)
    val gold = Color(0xFFE3BC6A)
    val clay = Color(0xFFE09A7A)

    /** The evening behind the gate, from the top of the sky down. */
    val dusk = listOf(Color(0xFF262A47), Color(0xFF51456B), Color(0xFF92607A), Color(0xFFD48A72), Color(0xFFE9C083))
}

val duskSky = Brush.verticalGradient(Palette.dusk)

object Type {
    private val serif = FontFamily.Serif
    val huge = TextStyle(fontFamily = serif, fontSize = 60.sp, lineHeight = 64.sp, letterSpacing = (-1.5).sp, fontFeatureSettings = "tnum")
    val title = TextStyle(fontFamily = serif, fontSize = 30.sp, lineHeight = 36.sp, letterSpacing = (-0.4).sp)
    val heading = TextStyle(fontFamily = serif, fontSize = 20.sp, lineHeight = 26.sp)
    val body = TextStyle(fontSize = 16.sp, lineHeight = 23.sp)
    val small = TextStyle(fontSize = 14.sp, lineHeight = 19.sp)
    val action = TextStyle(fontSize = 16.sp, lineHeight = 20.sp, fontWeight = FontWeight.Medium)
}

@Composable
fun KalitkaTheme(content: @Composable () -> Unit) = MaterialTheme(
    colorScheme = darkColorScheme(
        primary = Palette.sage, onPrimary = Palette.ground, secondary = Palette.gold, onSecondary = Palette.ground,
        background = Palette.ground, onBackground = Palette.cream, surface = Palette.ground, onSurface = Palette.cream,
        surfaceVariant = Palette.raised, onSurfaceVariant = Palette.muted, outline = Palette.line,
        surfaceContainerHighest = Palette.raised, surfaceContainerHigh = Palette.raised, error = Palette.clay,
    ),
) {
    CompositionLocalProvider(LocalContentColor provides Palette.cream, LocalTextStyle provides Type.body, content = content)
}

@Composable
fun MainButton(text: String, modifier: Modifier = Modifier, enabled: Boolean = true, color: Color = Palette.sage, onClick: () -> Unit) {
    val source = remember { MutableInteractionSource() }
    val pressed by source.collectIsPressedAsState()
    Box(
        modifier.fillMaxWidth().heightIn(min = 54.dp).alpha(if (!enabled) 0.4f else if (pressed) 0.8f else 1f)
            .clip(RoundedCornerShape(18.dp)).background(color)
            .clickable(source, null, enabled, role = Role.Button, onClick = onClick).padding(horizontal = 20.dp, vertical = 14.dp),
        Alignment.Center,
    ) { Text(text, style = Type.action, color = Palette.ground) }
}

@Composable
fun QuietButton(text: String, modifier: Modifier = Modifier, color: Color = Palette.muted, onClick: () -> Unit) = Box(
    modifier.heightIn(min = 48.dp).clip(RoundedCornerShape(14.dp)).clickable(role = Role.Button, onClick = onClick)
        .padding(horizontal = 14.dp),
    Alignment.Center,
) { Text(text, style = Type.action, color = color) }

@Composable
fun Choice(text: String, selected: Boolean, modifier: Modifier = Modifier, onClick: () -> Unit) = Box(
    modifier.defaultMinSize(minWidth = 44.dp, minHeight = 44.dp).clip(CircleShape)
        .background(if (selected) Palette.sage else Palette.cream.copy(alpha = 0.08f))
        .clickable(role = Role.RadioButton, onClick = onClick).padding(horizontal = 14.dp, vertical = 10.dp),
    Alignment.Center,
) { Text(text, style = Type.small, color = if (selected) Palette.ground else Palette.cream, maxLines = 1) }

@Composable
fun Panel(modifier: Modifier = Modifier, onClick: (() -> Unit)? = null, content: @Composable ColumnScope.() -> Unit) = Column(
    modifier.fillMaxWidth().clip(RoundedCornerShape(22.dp)).background(Palette.raised)
        .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier).padding(18.dp),
    content = content,
)
