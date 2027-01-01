package com.teamtokito.tokito.ui.components

import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.teamtokito.tokito.ui.theme.Ink
import com.teamtokito.tokito.ui.theme.Pastel
import kotlinx.coroutines.launch

private val Mood.tone
    get() = when (this) {
        Mood.Happy -> Pastel.Mint
        Mood.Calm -> Pastel.Lavender
        Mood.Alert -> Pastel.Yellow
        Mood.Sleepy -> Pastel.Peach
    }

/**
 * The top of the home screen and of a link's verdict: the spirit peeks over the edge of a coloured stage and [says] how things are.
 * Its eyes follow a finger, and a touch makes it hop. The words carry the meaning; the mood only underlines it.
 */
@Composable
fun SpiritStage(mood: Mood, says: String?, modifier: Modifier = Modifier, tone: Pastel = mood.tone, height: Dp = 336.dp, bubbleTop: Dp = 68.dp) {
    val reduce = rememberReducedMotion()
    val haptics = rememberHaptics()
    val scope = rememberCoroutineScope()
    val blink = rememberBlink()
    val hop = remember { Animatable(if (reduce) 1f else 0f) }
    var aim by remember { mutableFloatStateOf(0.5f) }
    val look by animateFloatAsState(aim, Motion.snappy(), label = "look")
    LaunchedEffect(mood) { hop.animateTo(1f, spring(dampingRatio = 0.55f, stiffness = 220f)) }

    Box(
        modifier
            .fillMaxWidth()
            .height(WindowInsets.statusBars.asPaddingValues().calculateTopPadding() + height)
            .clip(RoundedCornerShape(bottomStart = 44.dp, bottomEnd = 44.dp))
            .pointerInput(reduce) {
                awaitEachGesture {
                    // Only watches: scrolling still belongs to the page.
                    val down = awaitFirstDown(requireUnconsumed = false)
                    aim = down.position.x / size.width * 2 - 1
                    if (!reduce) scope.launch { haptics.tick(); hop.snapTo(0.86f); hop.animateTo(1f, spring(dampingRatio = 0.4f, stiffness = 300f)) }
                    do {
                        val event = awaitPointerEvent()
                        event.changes.firstOrNull()?.let { aim = (it.position.x / size.width * 2 - 1).coerceIn(-1f, 1f) }
                    } while (event.changes.any { it.pressed })
                }
            }
    ) {
        Crossfade(tone, animationSpec = Motion.fade(500), label = "stage") { Box(Modifier.fillMaxSize().swirl(it)) }
        TokitoSpirit(
            Modifier.align(Alignment.BottomCenter).offset(y = 72.dp).size(264.dp).graphicsLayer {
                transformOrigin = TransformOrigin(0.5f, 1f)
                scaleY = hop.value
                scaleX = 2f - hop.value.coerceIn(0.7f, 1.3f)
            },
            mood = mood, look = { look }, open = blink
        )
        if (says != null) Text(
            says,
            style = MaterialTheme.typography.titleSmall,
            color = Ink,
            modifier = Modifier
                .align(Alignment.TopEnd)
                .padding(top = WindowInsets.statusBars.asPaddingValues().calculateTopPadding() + bubbleTop, end = Space.gutter)
                .widthIn(max = 190.dp)
                .clip(RoundedCornerShape(topStart = 22.dp, topEnd = 22.dp, bottomEnd = 22.dp, bottomStart = 5.dp))
                .background(Color.White)
                .padding(horizontal = Space.l, vertical = Space.m)
                .semantics { liveRegion = LiveRegionMode.Polite }
        )
    }
}
