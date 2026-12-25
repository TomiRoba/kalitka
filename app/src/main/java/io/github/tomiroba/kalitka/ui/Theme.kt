package io.github.tomiroba.kalitka.ui

import androidx.activity.compose.LocalActivity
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.graphics.drawable.toDrawable
import androidx.core.view.WindowCompat

/** Lines a [QuietButton] up with the text above it. */
val flush = Modifier.offset(x = (-14).dp)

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
        primary = Palette.sage, onPrimary = Palette.ink, secondary = Palette.gold, onSecondary = Palette.ink,
        background = Palette.ground, onBackground = Palette.cream, surface = Palette.ground, onSurface = Palette.cream,
        surfaceVariant = Palette.raised, onSurfaceVariant = Palette.muted, outline = Palette.line,
        surfaceContainerHighest = Palette.raised, surfaceContainerHigh = Palette.raised, error = Palette.clay,
    ),
) {
    CompositionLocalProvider(LocalContentColor provides Palette.cream, LocalTextStyle provides Type.body, content = content)
}

@Composable
fun MainButton(text: String, modifier: Modifier = Modifier, enabled: Boolean = true, color: Color = Palette.sage, ink: Color = Palette.ink, onClick: () -> Unit) {
    val source = remember { MutableInteractionSource() }
    val pressed by source.collectIsPressedAsState()
    Box(
        modifier.fillMaxWidth().heightIn(min = 54.dp).alpha(if (!enabled) 0.4f else if (pressed) 0.8f else 1f)
            .clip(RoundedCornerShape(18.dp)).background(color)
            .clickable(source, null, enabled, role = Role.Button, onClick = onClick).padding(horizontal = 20.dp, vertical = 14.dp),
        Alignment.Center,
    ) { Text(text, style = Type.action, color = ink) }
}

@Composable
fun QuietButton(text: String, modifier: Modifier = Modifier, color: Color = Palette.muted, onClick: () -> Unit) = Box(
    modifier.heightIn(min = 48.dp).clip(RoundedCornerShape(14.dp)).clickable(role = Role.Button, onClick = onClick)
        .padding(horizontal = 14.dp),
    Alignment.Center,
) { Text(text, style = Type.action, color = color) }

@Composable
fun Choice(text: String, selected: Boolean, modifier: Modifier = Modifier, onSky: Boolean = false, onClick: () -> Unit) = Box(
    modifier.defaultMinSize(minWidth = 44.dp, minHeight = 44.dp).clip(CircleShape)
        .background(if (selected) Palette.sage else (if (onSky) Palette.skyText else Palette.cream).copy(alpha = if (onSky) 0.14f else 0.08f))
        .clickable(role = Role.RadioButton, onClick = onClick).padding(horizontal = 14.dp, vertical = 10.dp),
    Alignment.Center,
) { Text(text, style = Type.small, color = if (selected) Palette.ink else if (onSky) Palette.skyText else Palette.cream, maxLines = 1) }

@Composable
fun Panel(modifier: Modifier = Modifier, onClick: (() -> Unit)? = null, content: @Composable ColumnScope.() -> Unit) = Column(
    modifier.fillMaxWidth().clip(RoundedCornerShape(22.dp)).background(Palette.raised)
        .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier).padding(18.dp),
    content = content,
)

/** Keeps the clock and battery readable, and the window behind the content in the theme's colour. */
@Composable
fun SystemBars(darkIcons: Boolean) {
    val window = LocalActivity.current?.window ?: return
    val ground = Palette.ground
    SideEffect {
        window.setBackgroundDrawable(ground.toArgb().toDrawable())
        WindowCompat.getInsetsController(window, window.decorView).run {
            isAppearanceLightStatusBars = darkIcons
            isAppearanceLightNavigationBars = darkIcons
        }
    }
}
