package com.teamtokito.tokito.ui.theme

import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color

/*
 * Tokito colours: a near-black plum page (or a pale lilac one), white or ink for the main action,
 * and five pastels that carry the cards and icon circles.
 */

/** Text and icons on any [Pastel]; the same in both themes, because the pastels are. */
val Ink = Color(0xFF140C14)

/** A card colour and the three tones its swirl is drawn with. */
enum class Pastel(val base: Color, val light: Color, val mid: Color, val deep: Color) {
    Lavender(Color(0xFFB4BFFF), Color(0xFFC3B4FF), Color(0xFF9C8CFF), Color(0xFF5B5BFF)),
    Yellow(Color(0xFFFFE58F), Color(0xFFFFDB57), Color(0xFFFFC62E), Color(0xFFFF9A1F)),
    Mint(Color(0xFFC3F2E8), Color(0xFFA4EBE0), Color(0xFF7FE3DC), Color(0xFF35CFCF)),
    Pink(Color(0xFFFBD3F3), Color(0xFFF9BBEA), Color(0xFFF49BE4), Color(0xFFE866D8)),
    Peach(Color(0xFFFCD3AE), Color(0xFFFBC08E), Color(0xFFF8A56B), Color(0xFFF07F4B)),
    /** Only for danger, so it never looks like decoration. */
    Red(Color(0xFFFF8C80), Color(0xFFFF7A6E), Color(0xFFFF6257), Color(0xFFD9182B))
}

@Immutable
data class TokitoColors(
    val isDark: Boolean,
    val background: Color,
    val surface: Color,
    val surfaceRaised: Color,
    /** Cards and rows: a light veil over the page, so its glow shows through. */
    val card: Color,
    val cardBorder: Color,
    val fill: Color,
    val separator: Color,
    val textHigh: Color,
    val textMid: Color,
    val textLow: Color,
    val accent: Color,
    /** The main button and the tab bar: white on dark, ink on light. */
    val accentFill: Color,
    val accentText: Color,
    val onAccent: Color,
    val accentTint: Color,
    val accentWash: Color,
    val success: Color,
    val warning: Color,
    val danger: Color,
    val info: Color,
    val glowWarm: Color,
    val glowCool: Color,
    val shadow: Color,
    val scrim: Color
)

val LightTokitoColors = TokitoColors(
    isDark = false,
    background = Color(0xFFF7F3FA),
    surface = Color(0xFFFFFFFF),
    surfaceRaised = Color(0xFFEFE8F3),
    card = Color(0xE6FFFFFF),
    cardBorder = Color(0x14140C14),
    fill = Color(0x14140C14),
    separator = Color(0xFFE2D9E8),
    textHigh = Ink,
    textMid = Color(0xFF574C5A),
    textLow = Color(0xFF655968),
    accent = Color(0xFF5B4FD6),
    accentFill = Ink,
    accentText = Color(0xFF4F43C4),
    onAccent = Color.White,
    accentTint = Color(0xFFE6E3FF),
    accentWash = Color(0xFFDAD6FF),
    success = Color(0xFF0B6B57),
    warning = Color(0xFF8A4B00),
    danger = Color(0xFFB3164E),
    info = Color(0xFF7A5200),
    glowWarm = Color(0x66FBC9EF),
    glowCool = Color(0x59BFC8FF),
    shadow = Color(0x1F140C14),
    scrim = Color(0x66140C14)
)

val DarkTokitoColors = TokitoColors(
    isDark = true,
    background = Color(0xFF0A0609),
    surface = Color(0xFF1C151A),
    surfaceRaised = Color(0xFF2A2128),
    card = Color(0x1FFFFFFF),
    cardBorder = Color(0x1FFFFFFF),
    fill = Color(0x24FFFFFF),
    separator = Color(0xFF3A3038),
    textHigh = Color(0xFFFDFAFD),
    textMid = Color(0xFFC2B7BF),
    textLow = Color(0xFFA89CA5),
    accent = Pastel.Lavender.base,
    accentFill = Color.White,
    accentText = Color(0xFFC6CEFF),
    onAccent = Ink,
    accentTint = Color(0xFF2B2836),
    accentWash = Color(0xFF3A3550),
    success = Color(0xFF9FEBD9),
    warning = Color(0xFFFFCB8F),
    danger = Color(0xFFFF9DB8),
    info = Color(0xFFFFE08A),
    glowWarm = Color(0x66693550),
    glowCool = Color(0x4D2B3350),
    shadow = Color(0x80000000),
    scrim = Color(0x99060305)
)

val LocalTokitoColors = staticCompositionLocalOf { DarkTokitoColors }

object Tokito {
    val colors: TokitoColors
        @Composable @ReadOnlyComposable get() = LocalTokitoColors.current
}

fun TokitoColors.category(category: String?): Color = when (category?.lowercase()) {
    "work", "office", "project" -> accentText
    "academic", "college", "branch", "study" -> info
    "personal", "person", "family" -> success
    "finance", "payment", "bill" -> warning
    else -> textMid
}

fun TokitoColors.urgency(urgency: String?): Color = when (urgency?.lowercase()) {
    "high" -> danger
    "medium" -> warning
    else -> success
}
