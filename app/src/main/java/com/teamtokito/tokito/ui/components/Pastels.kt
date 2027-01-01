package com.teamtokito.tokito.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.teamtokito.tokito.ui.theme.Ink
import com.teamtokito.tokito.ui.theme.Pastel
import com.teamtokito.tokito.ui.theme.metricNumber

/**
 * Three overlapping discs whose colour turns around their centre, entering from the top right.
 * Sized from the card's height, so it looks the same on a small tile and a wide banner.
 */
fun Modifier.swirl(tone: Pastel, turn: () -> Float = { 0f }): Modifier = drawWithCache {
    val h = size.height
    fun disc(x: Float, y: Float, r: Float, from: Color, to: Color): Triple<Offset, Float, Brush> {
        val c = Offset(size.width - h * x, h * y)
        return Triple(c, h * r, Brush.sweepGradient(listOf(from, to, from), c))
    }
    val discs = listOf(
        disc(0.10f, 0.78f, 0.52f, tone.light, tone.mid) to 200f,
        disc(0.42f, 0.34f, 0.40f, tone.base, tone.deep) to 90f,
        disc(-0.14f, 0.86f, 0.42f, tone.mid, tone.light) to 20f
    )
    onDrawBehind {
        drawRect(tone.base)
        discs.forEach { (disc, rest) ->
            val (centre, radius, brush) = disc
            rotate(rest + turn(), centre) { drawCircle(brush, radius, centre) }
        }
    }
}

/** A small translucent label on a pastel card. */
@Composable
fun PastelChip(text: String, modifier: Modifier = Modifier) {
    Text(
        text,
        style = MaterialTheme.typography.labelMedium,
        color = Ink,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
        modifier = modifier.clip(CircleShape).background(Color.White.copy(alpha = 0.55f)).padding(horizontal = 10.dp, vertical = 3.dp)
    )
}

/** A feature as a pastel card: its icon in a white circle, a short status or one [big] figure, and its name. The swirl spins in once. */
@Composable
fun PastelCard(
    title: String,
    tone: Pastel,
    icon: ImageVector,
    modifier: Modifier = Modifier,
    chip: String? = null,
    big: String? = null,
    minHeight: Dp = 156.dp,
    onClick: (() -> Unit)? = null
) {
    val interaction = remember { MutableInteractionSource() }
    val reduce = rememberReducedMotion()
    val spin = remember { Animatable(if (reduce) 0f else -150f) }
    LaunchedEffect(Unit) { spin.animateTo(0f, tween(1100, easing = CubicBezierEasing(0.1f, 0.8f, 0.2f, 1f))) }
    Box(
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = minHeight)
            .pressScale(interaction, 0.97f)
            .clip(RoundedCornerShape(Space.cardRadius))
            .swirl(tone) { spin.value }
            .then(if (onClick != null) Modifier.clickable(interactionSource = interaction, indication = null, role = Role.Button, onClick = onClick) else Modifier)
            .padding(Space.m)
    ) {
        Box(
            Modifier.align(Alignment.TopEnd).size(44.dp).clip(CircleShape).background(Color.White),
            contentAlignment = Alignment.Center
        ) { Icon(icon, contentDescription = null, tint = Ink, modifier = Modifier.size(20.dp)) }
        // The circle's height is kept clear, so large text grows the card instead of running under it.
        Column(Modifier.align(Alignment.BottomStart).padding(start = Space.xs, top = 52.dp, bottom = Space.xs)) {
            if (big != null) Text(big, style = MaterialTheme.typography.displayMedium.metricNumber(), color = Ink, maxLines = 1)
            if (chip != null) {
                PastelChip(chip)
                Spacer(Modifier.height(Space.s))
            }
            Text(title, style = MaterialTheme.typography.titleMedium, color = Ink, maxLines = 3, overflow = TextOverflow.Ellipsis)
        }
    }
}

/** One line of a bento grid: cards of uneven width (their weights) and one height. */
@Composable
fun BentoRow(vararg cards: Pair<Float, @Composable (Modifier) -> Unit>) {
    Row(Modifier.fillMaxWidth().padding(horizontal = Space.gutter).padding(bottom = Space.s).height(IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(Space.s)) {
        cards.forEach { (weight, card) -> card(Modifier.weight(weight).fillMaxHeight()) }
    }
}

/** The answer to "is this safe?": rays burst out behind a shield, in mint, yellow or pink. The icon and words say it too, never colour alone. */
@Composable
fun VerdictBurst(tone: Pastel, icon: ImageVector, modifier: Modifier = Modifier) {
    val reduce = rememberReducedMotion()
    val burst = remember { Animatable(if (reduce) 1f else 0f) }
    LaunchedEffect(Unit) { burst.animateTo(1f, Motion.momentum()) }
    Box(
        modifier = modifier.size(200.dp).drawWithCache {
            val rays = Brush.radialGradient(0.3f to tone.deep, 0.7f to tone.mid, 1f to tone.mid.copy(alpha = 0f))
            onDrawBehind {
                val r = size.minDimension / 2
                repeat(12) { i ->
                    rotate(i * 30f + 40f * (1f - burst.value)) {
                        val length = r * (if (i % 2 == 0) 1f else 0.82f) * burst.value
                        drawOval(rays, Offset(center.x - r * 0.15f, center.y - length), Size(r * 0.3f, length), alpha = 0.85f)
                    }
                }
            }
        },
        contentAlignment = Alignment.Center
    ) {
        Box(Modifier.size(92.dp).clip(CircleShape).background(tone.base), contentAlignment = Alignment.Center) {
            Icon(icon, contentDescription = null, tint = Ink, modifier = Modifier.size(42.dp))
        }
    }
}
