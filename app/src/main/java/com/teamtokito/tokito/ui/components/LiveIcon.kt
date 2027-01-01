package com.teamtokito.tokito.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.Path
import androidx.compose.ui.graphics.vector.VectorPath
import androidx.compose.ui.graphics.vector.rememberVectorPainter

/**
 * An icon that draws itself like a pen stroke: when it first appears and again whenever [play] changes. Filled parts fade in
 * and the whole icon settles with a small pop. Plays once, never loops, and stays still when the phone has animations off.
 */
@Composable
fun LiveIcon(icon: ImageVector, contentDescription: String?, tint: Color, modifier: Modifier = Modifier, play: Any = Unit) {
    val still = rememberReducedMotion()
    // Saved, so an icon that scrolls off and back, or a screen that is turned, does not draw itself again.
    var drawn by rememberSaveable { mutableStateOf("") }
    val now = "${icon.name} $play"
    val progress = remember { Animatable(if (drawn == now || still) 1f else START) }
    LaunchedEffect(now, still) {
        if (drawn != now && !still) {
            progress.snapTo(START)
            progress.animateTo(1f, tween(DRAW_MS, easing = FastOutSlowInEasing))
        }
        progress.snapTo(1f)
        drawn = now
    }
    val painter = rememberVectorPainter(icon.defaultWidth, icon.defaultHeight, icon.viewportWidth, icon.viewportHeight, "live ${icon.name}", autoMirror = icon.autoMirror) { _, _ ->
        // Every AppleSymbols icon is a flat list of paths.
        icon.root.filterIsInstance<VectorPath>().forEach { p ->
            Path(
                pathData = p.pathData, pathFillType = p.pathFillType, name = p.name, fill = p.fill, fillAlpha = p.fillAlpha * progress.value,
                stroke = p.stroke, strokeAlpha = p.strokeAlpha, strokeLineWidth = p.strokeLineWidth, strokeLineCap = p.strokeLineCap,
                strokeLineJoin = p.strokeLineJoin, strokeLineMiter = p.strokeLineMiter, trimPathEnd = progress.value
            )
        }
    }
    Icon(painter, contentDescription, modifier.graphicsLayer {
        val s = 0.8f + 0.2f * progress.value
        scaleX = s; scaleY = s
    }, tint)
}

private const val DRAW_MS = 520
private const val START = 0.3f // never blank, even while a busy screen is loading
