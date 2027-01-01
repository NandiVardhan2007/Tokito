package com.teamtokito.tokito.ui.screens

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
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
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.unit.dp
import com.teamtokito.tokito.R
import com.teamtokito.tokito.ui.components.AppleSymbols
import com.teamtokito.tokito.ui.components.IconWell
import com.teamtokito.tokito.ui.components.PastelCard
import com.teamtokito.tokito.ui.components.Space
import com.teamtokito.tokito.ui.components.rememberReducedMotion
import com.teamtokito.tokito.ui.components.swirl
import com.teamtokito.tokito.ui.theme.Ink
import com.teamtokito.tokito.ui.theme.Pastel
import com.teamtokito.tokito.ui.theme.Tokito

/**
 * One picture of the setup, played once: [content] is given the time from 0 to 1. Without animations it
 * starts finished. Decorative, so screen readers go straight to the headline.
 */
@Composable
private fun Scene(content: @Composable BoxScope.(time: () -> Float) -> Unit) {
    val reduce = rememberReducedMotion()
    val time = remember { Animatable(if (reduce) 1f else 0f) }
    LaunchedEffect(Unit) { time.animateTo(1f, tween(1300, delayMillis = 150, easing = LinearEasing)) }
    Box(Modifier.fillMaxWidth().heightIn(min = 300.dp).padding(vertical = Space.l).clearAndSetSemantics { }, contentAlignment = Alignment.Center) { content { time.value } }
}

/** How far a step that runs from [from] to [to] has come. */
private fun (() -> Float).step(from: Float, to: Float) = FastOutSlowInEasing.transform(((this() - from) / (to - from)).coerceIn(0f, 1f))

/** Fades in while moving up by [rise] and turning to [tilt]. */
private fun Modifier.arrive(time: () -> Float, from: Float, to: Float, rise: Float = 28f, tilt: Float = 0f) = graphicsLayer {
    val p = time.step(from, to)
    alpha = p
    translationY = rise.dp.toPx() * (1f - p)
    rotationZ = tilt * p
    scaleX = 0.92f + 0.08f * p
    scaleY = scaleX
}

@Composable
private fun SampleMessage(text: String, icon: ImageVector, modifier: Modifier = Modifier) {
    val colors = Tokito.colors
    Row(
        modifier.fillMaxWidth().clip(RoundedCornerShape(Space.cardRadius)).background(colors.surfaceRaised).padding(Space.m),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Space.m)
    ) {
        IconWell(icon, colors.textMid, size = 44.dp)
        Text(text, style = MaterialTheme.typography.bodyMedium, color = colors.textHigh, modifier = Modifier.weight(1f))
    }
}

/** A notification becomes a reminder. */
@Composable
internal fun DeadlineArt() = Scene { time ->
    val line = Tokito.colors.textMid
    Column(Modifier.widthIn(max = 400.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        SampleMessage(stringResource(R.string.ob_deadline_msg), AppleSymbols.Bell, Modifier.arrive(time, 0f, 0.3f, rise = -28f))
        Canvas(Modifier.size(2.dp, 44.dp)) {
            drawLine(
                line, Offset(1.dp.toPx(), 0f), Offset(1.dp.toPx(), size.height * time.step(0.3f, 0.55f)), 2.dp.toPx(),
                StrokeCap.Round, PathEffect.dashPathEffect(floatArrayOf(1f, 8.dp.toPx()))
            )
        }
        PastelCard(
            stringResource(R.string.ob_deadline_card), Pastel.Yellow, AppleSymbols.Alarm, Modifier.arrive(time, 0.5f, 0.85f, tilt = 2f),
            chip = stringResource(R.string.ob_deadline_chip), minHeight = 140.dp
        )
    }
}

/** A message with a bad link, and the warning that lands on it. */
@Composable
internal fun ScamArt() = Scene { time ->
    Column(Modifier.widthIn(max = 400.dp)) {
        SampleMessage(stringResource(R.string.ob_scam_msg), AppleSymbols.ChatBubble, Modifier.arrive(time, 0f, 0.3f, rise = -28f))
        PastelCard(
            stringResource(R.string.lg_unsafe), Pastel.Pink, AppleSymbols.ShieldAlert,
            Modifier.padding(start = Space.xxl).offset(y = (-10).dp).arrive(time, 0.45f, 0.8f, rise = 44f, tilt = -3f),
            chip = "kyc-update.example", minHeight = 150.dp
        )
    }
}

/** Everything inside the outline of one phone, and a ring that closes around it. */
@Composable
internal fun PrivateArt() = Scene { time ->
    val colors = Tokito.colors
    Canvas(Modifier.size(288.dp)) {
        drawCircle(colors.fill, style = Stroke(2.dp.toPx()))
        drawArc(colors.accent, -90f, 360f * time.step(0.5f, 1f), useCenter = false, style = Stroke(4.dp.toPx(), cap = StrokeCap.Round))
    }
    Box(Modifier.size(136.dp, 232.dp).clip(RoundedCornerShape(28.dp)).background(colors.surface).border(2.dp, colors.textLow, RoundedCornerShape(28.dp)).padding(10.dp)) {
        Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(Space.s)) {
            listOf(Pastel.Lavender to AppleSymbols.ChatBubble, Pastel.Yellow to AppleSymbols.Bell, Pastel.Mint to AppleSymbols.PersonCard).forEachIndexed { i, (tone, icon) ->
                Box(
                    Modifier.weight(1f).fillMaxWidth().arrive(time, 0.12f * i, 0.35f + 0.12f * i).clip(RoundedCornerShape(18.dp)).swirl(tone).padding(Space.s),
                    contentAlignment = Alignment.CenterStart
                ) {
                    Box(Modifier.size(32.dp).clip(CircleShape).background(androidx.compose.ui.graphics.Color.White), contentAlignment = Alignment.Center) {
                        Icon(icon, contentDescription = null, tint = Ink, modifier = Modifier.width(16.dp))
                    }
                }
            }
        }
    }
}
