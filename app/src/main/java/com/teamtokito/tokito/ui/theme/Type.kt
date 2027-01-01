package com.teamtokito.tokito.ui.theme

import androidx.compose.material3.Typography
import androidx.compose.ui.text.ExperimentalTextApi
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontVariation
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import com.teamtokito.tokito.R
import java.util.Locale

@OptIn(ExperimentalTextApi::class)
private fun variable(file: Int) = FontFamily(
    listOf(FontWeight.Light, FontWeight.Normal, FontWeight.Medium, FontWeight.SemiBold, FontWeight.Bold).map { w ->
        Font(file, weight = w, variationSettings = FontVariation.Settings(FontVariation.weight(w.weight)))
    }
)

/** Wide Archivo for titles, Outfit for text (both SIL Open Font License). */
private val Archivo = variable(R.font.archivo)
private val Outfit = variable(R.font.outfit)

fun tokitoTypography(preset: FontPreset = FontPreset.TOKITO): Typography {
    // Our fonts have no Hindi or Telugu letters; there the system font draws everything, so digits and names match the words.
    val ours = preset == FontPreset.TOKITO && Locale.getDefault().language !in setOf("hi", "te")
    val title = if (ours) Archivo else FontFamily.Default
    val body = if (ours) Outfit else FontFamily.Default
    fun style(family: FontFamily, size: Int, leading: Int, weight: FontWeight) =
        TextStyle(fontFamily = family, fontWeight = weight, fontSize = size.sp, lineHeight = leading.sp)
    return Typography(
        displayLarge = style(title, 34, 42, FontWeight.Medium),     // Page title
        displayMedium = style(title, 44, 50, FontWeight.Medium),    // A single big number
        displaySmall = style(title, 28, 36, FontWeight.Medium),
        headlineLarge = style(title, 28, 36, FontWeight.Medium),
        headlineMedium = style(title, 24, 31, FontWeight.Medium),
        headlineSmall = style(title, 20, 27, FontWeight.Medium),    // Section title
        titleLarge = style(title, 18, 24, FontWeight.Medium),
        titleMedium = style(title, 15, 21, FontWeight.Medium),      // Card and row title
        titleSmall = style(body, 15, 20, FontWeight.Medium),
        bodyLarge = style(body, 16, 24, FontWeight.Normal),
        bodyMedium = style(body, 15, 21, FontWeight.Normal),
        bodySmall = style(body, 13, 18, FontWeight.Normal),
        labelLarge = style(title, 15, 20, FontWeight.SemiBold),     // Buttons
        labelMedium = style(body, 12, 16, FontWeight.Medium),
        labelSmall = style(body, 12, 16, FontWeight.Medium)
    )
}

/** Figures of equal width, for numbers that change in place. */
fun TextStyle.metricNumber(): TextStyle = copy(fontFeatureSettings = "tnum")
