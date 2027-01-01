package com.teamtokito.tokito.ui.screens

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.unit.dp
import com.teamtokito.tokito.ui.components.Motion
import com.teamtokito.tokito.ui.components.TokitoSpirit
import com.teamtokito.tokito.ui.components.pageGlow
import com.teamtokito.tokito.ui.components.rememberReducedMotion
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.hypot

/**
 * The spirit hops up with its eyes shut, wakes, looks both ways, and the page opens from behind it onto the app.
 * A tap skips it, and without animations the spirit is simply shown for a moment.
 */
@Composable
fun TokitoSplash(onReadyForContent: () -> Unit, onFinished: () -> Unit) {
    val reduce = rememberReducedMotion()
    val hop = remember { Animatable(if (reduce) 1f else 0f) }
    val eyes = remember { Animatable(if (reduce) 1f else 0f) }
    val look = remember { Animatable(if (reduce) 0.9f else 0f) }
    val open = remember { Animatable(0f) }
    var skipped by remember { mutableStateOf(false) }

    LaunchedEffect(skipped) {
        onReadyForContent()
        if (!skipped && reduce) delay(400)
        else if (!skipped) {
            repeat(3) { withFrameNanos { } } // let the app behind compose before anything moves
            launch { hop.animateTo(1f, spring(dampingRatio = 0.5f, stiffness = 260f)) }
            delay(260)
            eyes.animateTo(1f, tween(150))
            look.animateTo(-0.9f, tween(170))
            look.animateTo(0.9f, tween(260))
            delay(120)
        }
        open.animateTo(1f, if (reduce) Motion.fade(200) else tween(if (skipped) 240 else 420, easing = CubicBezierEasing(0.5f, 0f, 0.3f, 1f)))
        onFinished()
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .graphicsLayer {
                compositingStrategy = CompositingStrategy.Offscreen
                if (reduce) alpha = 1f - open.value
            }
            .drawWithContent {
                drawContent()
                if (!reduce && open.value > 0f) drawCircle(Color.Black, radius = hypot(size.width, size.height) / 2 * open.value, blendMode = BlendMode.Clear)
            }
            .pageGlow()
            .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) { skipped = true }
            .clearAndSetSemantics { contentDescription = "Tokito" },
        contentAlignment = Alignment.Center
    ) {
        TokitoSpirit(
            Modifier.size(168.dp).graphicsLayer {
                // The spring overshoots: past 1 the spirit stretches, below 1 it is squashed, from its base.
                transformOrigin = TransformOrigin(0.5f, 1f)
                alpha = (hop.value * 4f).coerceIn(0f, 1f)
                scaleY = hop.value.coerceAtLeast(0f)
                scaleX = 2f - scaleY.coerceIn(0.7f, 1.3f)
            },
            look = { look.value }, open = { eyes.value }
        )
    }
}
