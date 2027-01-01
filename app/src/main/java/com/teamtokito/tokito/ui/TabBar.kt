package com.teamtokito.tokito.ui

import androidx.annotation.StringRes
import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.teamtokito.tokito.R
import com.teamtokito.tokito.Routes
import com.teamtokito.tokito.ui.components.AppleSymbols
import com.teamtokito.tokito.ui.components.LiveIcon
import com.teamtokito.tokito.ui.components.Motion
import com.teamtokito.tokito.ui.components.Space
import com.teamtokito.tokito.ui.components.pressScale
import com.teamtokito.tokito.ui.components.rememberHaptics
import com.teamtokito.tokito.ui.theme.Ink
import com.teamtokito.tokito.ui.theme.Pastel
import com.teamtokito.tokito.ui.theme.Tokito

enum class Tab(val route: String, @StringRes val labelRes: Int, val icon: ImageVector, val activeIcon: ImageVector) {
    Today(Routes.TODAY, R.string.tab_today, AppleSymbols.Calendar, AppleSymbols.CalendarFill),
    Ask(Routes.ASK, R.string.tab_ask, AppleSymbols.ChatBubble, AppleSymbols.ChatBubbleFill),
    Library(Routes.LIBRARY, R.string.tab_library, AppleSymbols.Stack, AppleSymbols.StackFill);

    val label: String
        @Composable get() = stringResource(labelRes)
}

val TabBarHeight = 72.dp
private val Inner = 4.dp
private val Gap = 8.dp

/** One pill with the three tabs, between a scan button and the voice button. */
@Composable
fun TokitoTabBar(
    selected: Tab,
    onSelect: (Tab) -> Unit,
    onScan: () -> Unit,
    onMic: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = Tokito.colors
    val haptics = rememberHaptics()
    BoxWithConstraints(
        modifier = modifier
            .fillMaxWidth()
            .background(Brush.verticalGradient(listOf(colors.background.copy(alpha = 0f), colors.background)))
            .navigationBarsPadding()
            .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Horizontal))
            .padding(horizontal = Space.gutter)
            .padding(top = Space.l, bottom = Space.s),
        contentAlignment = Alignment.Center
    ) {
        // Five buttons share the width, so the bar fits every phone; 48dp is the smallest touch target.
        val button = ((maxWidth - Gap * 2 - Inner * 2) / 5).coerceIn(48.dp, TabBarHeight - Inner * 2)
        Row(horizontalArrangement = Arrangement.spacedBy(Gap), verticalAlignment = Alignment.CenterVertically) {
            RoundButton(AppleSymbols.QrCode, stringResource(R.string.tb_scan_cd), button, colors.accentFill, colors.onAccent, Modifier.shadow(12.dp, CircleShape)) {
                haptics.press(); onScan()
            }
            Row(Modifier.shadow(12.dp, CircleShape).clip(CircleShape).background(colors.accentFill).padding(Inner)) {
                Tab.entries.forEach { tab ->
                    val on = tab == selected
                    val back by animateColorAsState(if (on) colors.onAccent else colors.onAccent.copy(alpha = 0f), Motion.standard(), label = "tabBack")
                    val tint by animateColorAsState(if (on) colors.accentFill else colors.onAccent, Motion.standard(), label = "tabTint")
                    RoundButton(
                        if (on) tab.activeIcon else tab.icon, tab.label, button, back, tint,
                        Modifier.semantics { this.selected = on }, Role.Tab, live = on
                    ) { if (!on) { haptics.tick(); onSelect(tab) } }
                }
            }
            RoundButton(AppleSymbols.Mic, stringResource(R.string.vm_orb_cd), button, Pastel.Lavender.base, Ink, Modifier.shadow(12.dp, CircleShape)) {
                haptics.press(); onMic()
            }
        }
    }
}

@Composable
private fun RoundButton(
    icon: ImageVector,
    description: String,
    size: Dp,
    container: Color,
    tint: Color,
    modifier: Modifier = Modifier,
    role: Role = Role.Button,
    live: Boolean = true,
    onClick: () -> Unit
) {
    val interaction = remember { MutableInteractionSource() }
    Box(
        modifier = Modifier
            .pressScale(interaction, 0.92f)
            .then(modifier)
            .size(size)
            .clip(CircleShape)
            .background(container)
            .clickable(interactionSource = interaction, indication = null, role = role, onClick = onClick)
            .semantics { contentDescription = description },
        contentAlignment = Alignment.Center
    ) {
        // Only the tab you go to draws itself, not the one you leave.
        if (live) LiveIcon(icon, contentDescription = null, tint = tint, modifier = Modifier.size(24.dp))
        else Icon(icon, contentDescription = null, tint = tint, modifier = Modifier.size(24.dp))
    }
}
