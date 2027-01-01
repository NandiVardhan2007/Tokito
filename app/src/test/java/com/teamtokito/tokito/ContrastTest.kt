package com.teamtokito.tokito

import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import com.teamtokito.tokito.ui.theme.*
import org.junit.Test

class ContrastTest {
    private fun contrast(a: Color, b: Color): Float {
        val x = a.luminance()
        val y = b.luminance()
        return (maxOf(x, y) + .05f) / (minOf(x, y) + .05f)
    }

    private fun readable(a: Color, b: Color, label: String = "") {
        val ratio = contrast(a, b)
        check(ratio >= 4.5f) { "$label ($a on $b) contrast=${"%.2f".format(ratio)} < 4.5" }
    }

    @Test
    fun readableTextAndActions() {
        for (theme in listOf(LightTokitoColors, DarkTokitoColors)) {
            val modeLabel = if (theme.isDark) "Dark" else "Light"
            for ((name, fg) in listOf(
                "textHigh" to theme.textHigh,
                "textMid" to theme.textMid,
                "textLow" to theme.textLow,
                "accentText" to theme.accentText,
                "danger" to theme.danger,
                "success" to theme.success,
                "warning" to theme.warning
            )) {
                for (bg in listOf(theme.background, theme.surface, theme.surfaceRaised)) {
                    readable(fg, bg, "$modeLabel $name")
                }
            }
            readable(theme.onAccent, theme.accentFill, "$modeLabel onAccent/accentFill")
        }
    }

    @Test
    fun inkIsReadableOnEveryPastel() {
        for (tone in Pastel.entries) for (bg in listOf(tone.base, tone.light, tone.mid)) readable(Ink, bg, "ink on ${tone.name}")
    }

    /** Cards are a veil over the page, so text is checked on what the eye sees: card over background and over its glow. */
    @Test
    fun textIsReadableOnCards() {
        for (theme in listOf(LightTokitoColors, DarkTokitoColors)) {
            for (glow in listOf(theme.background, theme.glowWarm.compositeOver(theme.background), theme.glowCool.compositeOver(theme.background))) {
                val card = theme.card.compositeOver(glow)
                for (fg in listOf(theme.textHigh, theme.textMid, theme.accentText, theme.danger, theme.success, theme.warning)) readable(fg, card, "dark=${theme.isDark} on card")
            }
        }
    }
}
