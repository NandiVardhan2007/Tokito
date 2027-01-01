package com.teamtokito.tokito.ui.components

import com.teamtokito.tokito.R
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.heightIn
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import com.teamtokito.tokito.ui.T
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.teamtokito.tokito.ui.theme.Ink
import com.teamtokito.tokito.ui.theme.Tokito
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue

/** Actions exposed in the top-right profile & settings menu across root tabs. */
class AppMenuActions(
    val profileName: String? = null,
    val onPersonalDetails: () -> Unit,
    val onBackup: () -> Unit,
    val onAppearance: () -> Unit,
    val onSettings: () -> Unit
)

val LocalAppMenu = staticCompositionLocalOf<AppMenuActions?> { null }

/** Who is using Tokito; tapping opens the menu. [nameAlpha] lets the name leave as the page title arrives. */
@Composable
fun AppMenuButton(nameAlpha: () -> Float = { 1f }, onPastel: Boolean = false) {
    val actions = LocalAppMenu.current ?: return
    val colors = Tokito.colors
    val haptics = rememberHaptics()
    val interaction = remember { MutableInteractionSource() }
    var open by remember { mutableStateOf(false) }
    val name = actions.profileName?.trim()?.takeIf { it.isNotEmpty() }
    val menu = stringResource(R.string.am_menu)

    Box {
        Row(
            modifier = Modifier
                .heightIn(min = Space.touch)
                .pressScale(interaction, pressed = 0.96f)
                .clickable(interactionSource = interaction, indication = null, role = Role.Button, onClickLabel = menu) {
                    haptics.tick()
                    open = true
                }
                .semantics(mergeDescendants = true) { contentDescription = menu },
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(Space.m)
        ) {
            Avatar(initial = name, size = Space.touch, fallback = AppleSymbols.Person, photoUrl = com.teamtokito.tokito.account.SessionManager.currentUser?.photoUrl)
            Column(Modifier.widthIn(max = 150.dp).graphicsLayer { alpha = nameAlpha() }) {
                Text(stringResource(R.string.td_welcome), style = MaterialTheme.typography.bodySmall, color = if (onPastel) Ink.copy(alpha = 0.75f) else colors.textMid, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(name ?: "Tokito", style = MaterialTheme.typography.titleSmall, color = if (onPastel) Ink else colors.textHigh, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }
        DropdownMenu(
            expanded = open,
            onDismissRequest = { open = false },
            shape = MaterialTheme.shapes.large,
            containerColor = colors.surface,
            modifier = Modifier.widthIn(min = 230.dp)
        ) {
            MenuItem(T.s(R.string.am_personal), AppleSymbols.PersonCard, colors.textHigh) { open = false; actions.onPersonalDetails() }
            MenuItem(T.s(R.string.am_backup), AppleSymbols.Cloud, colors.textHigh) { open = false; actions.onBackup() }
            MenuItem(T.s(R.string.am_appearance), AppleSymbols.Appearance, colors.textHigh) { open = false; actions.onAppearance() }
            HorizontalDivider(color = colors.separator, thickness = 0.5.dp)
            MenuItem(T.s(R.string.am_settings), AppleSymbols.Gear, colors.textHigh) { open = false; actions.onSettings() }
        }
    }
}

@Composable
private fun MenuItem(
    label: String,
    icon: ImageVector,
    iconTint: Color,
    labelColor: Color = Tokito.colors.textHigh,
    onClick: () -> Unit
) {
    DropdownMenuItem(
        text = { Text(label, style = MaterialTheme.typography.bodyLarge, color = labelColor) },
        leadingIcon = { Icon(icon, contentDescription = null, tint = iconTint) },
        onClick = onClick
    )
}
