package com.teamtokito.tokito.ui.theme

import android.content.Context
import android.content.SharedPreferences
import androidx.annotation.StringRes
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import com.teamtokito.tokito.R
import com.teamtokito.tokito.ui.T

enum class ThemeMode(@StringRes val labelRes: Int) {
    SYSTEM(R.string.theme_system),
    LIGHT(R.string.theme_light),
    DARK(R.string.theme_dark);

    val label: String get() = T.s(labelRes)
}

/** All fonts are on the phone already, so text never waits for a download. [id] is what is saved. */
enum class FontPreset(val label: String, val id: Int) {
    TOKITO("Tokito", 0),
    SYSTEM("System Default", 3)
}

/** Dark is the look Tokito is designed in, so it is the default; the choice is in Appearance. */
@Immutable
data class TokitoThemeConfig(
    val themeMode: ThemeMode = ThemeMode.DARK,
    val fontPreset: FontPreset = FontPreset.TOKITO
)

@Stable
class TokitoThemeController(private val prefs: SharedPreferences) {
    var config by mutableStateOf(load(prefs))
        private set

    fun update(transform: (TokitoThemeConfig) -> TokitoThemeConfig) {
        config = transform(config)
        prefs.edit()
            .putInt(KEY_THEME_MODE, config.themeMode.ordinal)
            .putInt(KEY_FONT_PRESET, config.fontPreset.id)
            .apply()
    }

    fun resetDefaults() = update { TokitoThemeConfig() }

    private companion object {
        const val KEY_THEME_MODE = "ui_theme_mode"
        const val KEY_FONT_PRESET = "ui_font_preset"

        fun load(prefs: SharedPreferences): TokitoThemeConfig {
            val defaults = TokitoThemeConfig()
            return TokitoThemeConfig(
                themeMode = ThemeMode.entries.getOrElse(prefs.getInt(KEY_THEME_MODE, defaults.themeMode.ordinal)) { defaults.themeMode },
                fontPreset = FontPreset.entries.firstOrNull { it.id == prefs.getInt(KEY_FONT_PRESET, defaults.fontPreset.id) } ?: defaults.fontPreset
            )
        }
    }
}

val LocalThemeConfig = staticCompositionLocalOf { TokitoThemeConfig() }
val LocalThemeController = staticCompositionLocalOf<TokitoThemeController?> { null }

@Composable
fun rememberTokitoThemeController(context: Context): TokitoThemeController = remember(context) {
    TokitoThemeController(context.applicationContext.getSharedPreferences("tokito_prefs", Context.MODE_PRIVATE))
}
