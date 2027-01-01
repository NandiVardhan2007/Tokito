package com.teamtokito.tokito.ui.screens

import com.teamtokito.tokito.R
import com.teamtokito.tokito.ui.T
import androidx.compose.ui.semantics.*

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.teamtokito.tokito.ui.components.AppleSymbols
import com.teamtokito.tokito.ui.components.JellyRadio
import com.teamtokito.tokito.ui.components.JellyRadioItem
import com.teamtokito.tokito.ui.components.LargeTitleScaffold
import com.teamtokito.tokito.ui.components.LargeTitleSubtitle
import com.teamtokito.tokito.ui.components.LinkButton
import com.teamtokito.tokito.ui.components.SegmentedTabs
import com.teamtokito.tokito.ui.components.Space
import com.teamtokito.tokito.ui.components.insetSection
import com.teamtokito.tokito.ui.components.rememberHaptics
import com.teamtokito.tokito.ui.theme.FontPreset
import com.teamtokito.tokito.ui.theme.LocalThemeConfig
import com.teamtokito.tokito.ui.theme.LocalThemeController
import com.teamtokito.tokito.ui.theme.ThemeMode
import com.teamtokito.tokito.ui.theme.Tokito
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue

/** Theme and font. Changes apply at once across the app. */
@Composable
fun AppearanceScreen(onBack: () -> Unit) {
    val colors = Tokito.colors
    val config = LocalThemeConfig.current
    val controller = LocalThemeController.current
    val haptics = rememberHaptics()

    LargeTitleScaffold(
        title = T.s(R.string.ap_title),
        subtitle = { LargeTitleSubtitle(T.s(R.string.ap_sub)) },
        onBack = onBack,
        actions = {
            LinkButton(
                text = T.s(R.string.c_reset),
                onClick = {
                    controller?.resetDefaults()
                    haptics.confirm()
                }
            )
        }
    ) {
        insetSection(
            key = "theme",
            header = T.s(R.string.ap_theme)
        ) {
            row("mode") {
                Column(modifier = Modifier.padding(Space.m)) {
                    SegmentedTabs(
                        options = ThemeMode.entries.map { it.label },
                        selectedIndex = config.themeMode.ordinal,
                        onSelect = { idx ->
                            controller?.update { it.copy(themeMode = ThemeMode.entries[idx]) }
                        }
                    )
                }
            }
        }

        insetSection(
            key = "typography",
            header = T.s(R.string.ap_typo)
        ) {
            row("font-family") {
                Column(modifier = Modifier.padding(horizontal = Space.m, vertical = Space.s)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(Space.s),
                        modifier = Modifier.padding(vertical = Space.xs)
                    ) {
                        Icon(AppleSymbols.TextFormat, contentDescription = null, tint = colors.accent, modifier = Modifier.size(18.dp))
                        Text(T.s(R.string.ap_font), style = MaterialTheme.typography.titleMedium, color = colors.textHigh)
                    }
                    JellyRadio(
                        items = remember { FontPreset.entries.map { JellyRadioItem(it.name, it.label) } },
                        selectedValue = config.fontPreset.name,
                        onSelect = { _, index ->
                            controller?.update { it.copy(fontPreset = FontPreset.entries[index]) }
                        },
                        swell = 0.04f,
                        barge = 2.dp,
                        jelly = 0f,
                        bounce = 0.08f,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }
        }
    }
}
