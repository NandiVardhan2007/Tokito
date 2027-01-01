package com.teamtokito.tokito.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.teamtokito.tokito.ui.theme.Ink
import com.teamtokito.tokito.ui.theme.Tokito
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.getValue

/*
 * Lists: every row is its own rounded card, with a round pastel icon and a round chevron.
 */
object Inset {
    /** Corner radius of a row. */
    val corner = Space.cardRadius
    val rowMinHeight = 68.dp
    val iconWell = 48.dp
    val textInset = 18.dp
    /** Space between the rows of a section. */
    val rowGap = 8.dp
}

enum class HeaderStyle {
    Caption,
    Prominent
}

/** The shape of a row, for things that draw over it (swipe actions). */
val InsetCellShape = RoundedCornerShape(Inset.corner)

class InsetSectionScope internal constructor() {
    internal class Cell(val key: Any, val content: @Composable () -> Unit)
    internal val cells = mutableListOf<Cell>()

    fun row(key: Any, content: @Composable () -> Unit) {
        cells += Cell(key, content)
    }

    fun <T> rows(items: List<T>, key: (T) -> Any, content: @Composable (T) -> Unit) {
        items.forEach { item -> row(key(item)) { content(item) } }
    }
}

fun LazyListScope.insetSection(
    key: String,
    header: String? = null,
    headerStyle: HeaderStyle = HeaderStyle.Caption,
    headerAction: Pair<String, () -> Unit>? = null,
    footer: String? = null,
    content: InsetSectionScope.() -> Unit
) {
    val scope = InsetSectionScope().apply(content)
    if (scope.cells.isEmpty()) return
    if (header != null) {
        item(key = "$key:header") { SectionHeader(header, headerStyle, headerAction) }
    } else {
        item(key = "$key:gap") { Spacer(Modifier.height(Space.l)) }
    }
    scope.cells.forEach { cell ->
        item(key = "$key:${cell.key}") { InsetCell(Space.gutter, cell.content) }
    }
    if (footer != null) {
        item(key = "$key:footer") { SectionFooter(footer) }
    }
}

@Composable
fun InsetGroup(
    modifier: Modifier = Modifier,
    header: String? = null,
    headerStyle: HeaderStyle = HeaderStyle.Caption,
    footer: String? = null,
    /** True inside a column that already has side margins. */
    edgeToEdge: Boolean = false,
    content: InsetSectionScope.() -> Unit
) {
    val scope = InsetSectionScope().apply(content)
    Column(modifier = modifier.fillMaxWidth()) {
        if (header != null) SectionHeader(header, headerStyle, null) else if (!edgeToEdge) Spacer(Modifier.height(Space.l))
        scope.cells.forEach { InsetCell(if (edgeToEdge) 0.dp else Space.gutter, it.content) }
        if (footer != null) SectionFooter(footer)
    }
}

@Composable
private fun InsetCell(margin: Dp, content: @Composable () -> Unit) {
    Box(
        Modifier
            .fillMaxWidth()
            .padding(horizontal = margin)
            .padding(bottom = Inset.rowGap)
            .clip(InsetCellShape)
            .background(Tokito.colors.card)
    ) { content() }
}

@Composable
private fun SectionHeader(text: String, style: HeaderStyle, action: Pair<String, () -> Unit>?) {
    val colors = Tokito.colors
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = Space.gutter)
            .padding(
                start = Space.xs,
                top = if (action != null) Space.l else if (style == HeaderStyle.Prominent) Space.xxl else Space.xl,
                bottom = if (action != null) Space.xs else Space.s
            ),
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (style == HeaderStyle.Prominent) {
            Text(
                text,
                style = MaterialTheme.typography.headlineSmall,
                color = colors.textHigh,
                modifier = Modifier.weight(1f).semantics { heading() }
            )
        } else {
            Text(
                text,
                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                color = colors.textMid,
                modifier = Modifier.weight(1f).semantics { heading() }
            )
        }
        if (action != null) {
            Spacer(Modifier.width(Space.s))
            LinkButton(text = action.first, onClick = action.second)
        }
    }
}

@Composable
private fun SectionFooter(text: String) {
    Text(
        text,
        style = MaterialTheme.typography.bodySmall,
        color = Tokito.colors.textMid,
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = Space.gutter)
            .padding(start = Space.xs, end = Space.xs, top = Space.s)
    )
}

@Composable
fun InsetRow(
    title: String,
    modifier: Modifier = Modifier,
    subtitle: String? = null,
    icon: ImageVector? = null,
    iconTint: Color = Tokito.colors.accent,
    value: String? = null,
    valueColor: Color = Tokito.colors.textMid,
    chevron: Boolean = false,
    destructive: Boolean = false,
    enabled: Boolean = true,
    subtitleLines: Int = 2,
    titleLines: Int = 2,
    onClick: (() -> Unit)? = null,
    leading: (@Composable () -> Unit)? = null,
    trailing: (@Composable RowScope.() -> Unit)? = null
) {
    val colors = Tokito.colors
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val highlight by animateColorAsState(
        if (pressed && onClick != null) colors.fill else Color.Transparent,
        if (pressed) Motion.snappy() else Motion.standard(),
        label = "rowHighlight"
    )
    Row(
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = Inset.rowMinHeight)
            .background(highlight)
            // A row that hosts a switch is read as one item: the title, then the switch and its state.
            .then(if (onClick == null && trailing != null) Modifier.semantics(mergeDescendants = true) {} else Modifier)
            .then(
                if (onClick != null) Modifier.clickable(
                    interactionSource = interaction,
                    indication = null,
                    enabled = enabled,
                    role = Role.Button,
                    onClick = onClick
                ) else Modifier
            )
            .padding(start = if (icon != null || leading != null) 10.dp else Inset.textInset, end = if (chevron) Space.m else Inset.textInset, top = 10.dp, bottom = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = if (destructive && icon == null) Arrangement.Center else Arrangement.Start
    ) {
        when {
            leading != null -> {
                leading()
                Spacer(Modifier.width(Space.m))
            }
            icon != null -> {
                IconWell(icon, iconTint)
                Spacer(Modifier.width(Space.m))
            }
        }
        val titleColor = when {
            !enabled -> colors.textLow
            destructive -> colors.danger
            else -> colors.textHigh
        }
        if (destructive && icon == null && value == null && trailing == null) {
            Text(title, style = MaterialTheme.typography.titleMedium, color = titleColor, textAlign = TextAlign.Center)
        } else {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    title,
                    style = MaterialTheme.typography.titleMedium,
                    color = titleColor,
                    maxLines = titleLines,
                    overflow = TextOverflow.Ellipsis
                )
                if (subtitle != null) {
                    Spacer(Modifier.height(2.dp))
                    Text(
                        subtitle,
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.textMid,
                        maxLines = subtitleLines,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
            if (value != null) {
                Spacer(Modifier.width(Space.s))
                Text(
                    value,
                    style = MaterialTheme.typography.bodyMedium,
                    color = valueColor,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    textAlign = TextAlign.End,
                    modifier = Modifier.widthIn(max = 156.dp)
                )
            }
            if (trailing != null) {
                Spacer(Modifier.width(Space.s))
                trailing()
            }
            if (chevron) {
                Spacer(Modifier.width(Space.s))
                Box(Modifier.size(32.dp).clip(CircleShape).background(colors.fill), contentAlignment = Alignment.Center) {
                    Icon(AppleSymbols.ChevronRight, contentDescription = null, tint = colors.textHigh, modifier = Modifier.size(14.dp))
                }
            }
        }
    }
}

/** An icon in a circle of its own colour: solid pastel on dark, a soft tint on light. */
@Composable
fun IconWell(icon: ImageVector, tint: Color, size: Dp = Inset.iconWell) {
    val colors = Tokito.colors
    val quiet = tint == colors.textMid || tint == colors.textLow || tint == colors.textHigh
    val (back, ink) = when {
        quiet -> colors.fill to colors.textHigh
        colors.isDark -> tint to Ink
        else -> tint.copy(alpha = 0.14f) to tint
    }
    Box(Modifier.size(size).clip(CircleShape).background(back), contentAlignment = Alignment.Center) {
        LiveIcon(icon, contentDescription = null, tint = ink, modifier = Modifier.size(size * 0.44f))
    }
}
