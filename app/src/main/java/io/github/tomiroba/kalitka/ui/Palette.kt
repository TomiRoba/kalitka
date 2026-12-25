package io.github.tomiroba.kalitka.ui

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import io.github.tomiroba.kalitka.core.ThemeId

data class Colors(
    val ground: Color,
    val raised: Color,
    val line: Color,
    /** Main text. */
    val cream: Color,
    val muted: Color,
    /** Accent, and [ink] for text on top of it. */
    val sage: Color,
    val ink: Color,
    /** The gate door and other quiet fills. */
    val moss: Color,
    val gold: Color,
    val clay: Color,
    /** The evening behind the gate, from the top of the sky down. */
    val dusk: List<Color>,
    val light: Boolean = false,
)

private fun sky(vararg c: Long) = c.map { Color(it) }

fun colorsOf(theme: ThemeId): Colors = when (theme) {
    ThemeId.FOREST -> Colors(
        Color(0xFF10150F), Color(0xFF1B221A), Color(0xFF2C352A), Color(0xFFECEBDD), Color(0xFFA0AB99),
        Color(0xFFA9BE94), Color(0xFF10150F), Color(0xFF3E5A43), Color(0xFFE3BC6A), Color(0xFFE09A7A),
        sky(0xFF262A47, 0xFF51456B, 0xFF92607A, 0xFFD48A72, 0xFFE9C083),
    )
    ThemeId.LAVENDER -> Colors(
        Color(0xFF14121D), Color(0xFF211E2E), Color(0xFF343046), Color(0xFFEDE9F5), Color(0xFFA9A3BC),
        Color(0xFFBDB0E6), Color(0xFF17132A), Color(0xFF51467E), Color(0xFFEBBF8A), Color(0xFFE895A0),
        sky(0xFF1F1D45, 0xFF43377A, 0xFF7E5CA3, 0xFFC583AE, 0xFFF0BFB0),
    )
    ThemeId.SEA -> Colors(
        Color(0xFF0C1519), Color(0xFF152329), Color(0xFF253840), Color(0xFFE5EFEF), Color(0xFF96AAB0),
        Color(0xFF8FC7CB), Color(0xFF0A1A1E), Color(0xFF2B5C68), Color(0xFFEBC98A), Color(0xFFEB9C86),
        sky(0xFF10283F, 0xFF1F4C66, 0xFF3E7F8D, 0xFF8DB9AC, 0xFFF0D7A2),
    )
    ThemeId.EMBER -> Colors(
        Color(0xFF19110E), Color(0xFF281C17), Color(0xFF3E2D26), Color(0xFFF4E9DF), Color(0xFFB8A396),
        Color(0xFFE8A47C), Color(0xFF24120A), Color(0xFF7A4030), Color(0xFFF0C56F), Color(0xFFF08A7B),
        sky(0xFF351C2B, 0xFF6E2F39, 0xFFAE4E3E, 0xFFDF8248, 0xFFF3BF6C),
    )
    ThemeId.NIGHT -> Colors(
        Color(0xFF000000), Color(0xFF141414), Color(0xFF2B2B2B), Color(0xFFF2F2F0), Color(0xFF9C9C99),
        Color(0xFFE4E4DF), Color(0xFF0B0B0B), Color(0xFF484846), Color(0xFFE6C98C), Color(0xFFE69A8A),
        sky(0xFF17181C, 0xFF303238, 0xFF585A61, 0xFF8E8D8C, 0xFFCFC7B6),
    )
    ThemeId.PAPER -> Colors(
        Color(0xFFF3F1E7), Color(0xFFFFFEF8), Color(0xFFDCDACB), Color(0xFF1E261D), Color(0xFF5F6A5B),
        Color(0xFF3F6B4A), Color(0xFFFAF9F1), Color(0xFF7E9C7C), Color(0xFFDDA944), Color(0xFFAD4B30),
        sky(0xFF3A426B, 0xFF6F6190, 0xFFB5789A, 0xFFE59F86, 0xFFF6D59B), light = true,
    )
}

/** Colours of the chosen theme. Backed by snapshot state, so every screen follows a change at once. */
object Palette {
    var current by mutableStateOf(colorsOf(ThemeId.FOREST))
        private set

    fun use(theme: ThemeId) { current = colorsOf(theme) }

    val ground get() = current.ground
    val raised get() = current.raised
    val line get() = current.line
    val cream get() = current.cream
    val muted get() = current.muted
    val sage get() = current.sage
    val ink get() = current.ink
    val moss get() = current.moss
    val gold get() = current.gold
    val clay get() = current.clay

    /** Text on the evening sky, which stays a sky in every theme. */
    val skyText = Color(0xFFF5F2E8)
    val skyInk = Color(0xFF12131A)

    val sky get() = Brush.verticalGradient(current.dusk)
}
