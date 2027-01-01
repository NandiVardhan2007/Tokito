package com.teamtokito.tokito.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.res.imageResource
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.IntSize
import com.teamtokito.tokito.R
import com.teamtokito.tokito.ui.theme.Ink
import kotlinx.coroutines.delay
import kotlin.random.Random

/** The Tokito mark: a little guardian spirit. Decorative, because the name is always written next to it. */
@Composable
fun TokitoLogo(modifier: Modifier = Modifier) = Image(painterResource(R.drawable.tokito_mark), contentDescription = null, modifier = modifier)

/** One eye as shares of the picture's size: centre and radii of the white, radii of the pupil. */
private class Eye(val x: Float, val y: Float, val rx: Float, val ry: Float, val px: Float, val py: Float)

private val Eyes = listOf(Eye(0.445f, 0.581f, 0.089f, 0.142f, 0.037f, 0.07f), Eye(0.669f, 0.579f, 0.084f, 0.140f, 0.037f, 0.069f))

/** What the spirit feels: content, curious (the mark's own look), startled or half asleep. */
enum class Mood { Happy, Calm, Alert, Sleepy }

/**
 * The same spirit, alive. [look] is where the pupils point (-1 left to 1 right; the mark looks to 0.9) and
 * [open] how open the eyes are; both are read while drawing, so moving them costs no recomposition.
 */
@Composable
fun TokitoSpirit(modifier: Modifier = Modifier, mood: Mood = Mood.Calm, look: () -> Float = { 0.9f }, open: () -> Float = { 1f }) {
    val body = ImageBitmap.imageResource(R.drawable.tokito_body)
    Canvas(modifier) {
        val w = size.width
        val h = size.height
        drawImage(body, dstSize = IntSize(w.toInt(), h.toInt()))
        fun oval(x: Float, y: Float, rx: Float, ry: Float, color: Color) = drawOval(color, Offset((x - rx) * w, (y - ry) * h), Size(2 * rx * w, 2 * ry * h))
        for (e in Eyes) {
            if (mood == Mood.Happy) {
                // Smiling eyes: one thick arch each.
                drawArc(Color.White, 200f, 140f, useCenter = false, topLeft = Offset((e.x - e.rx) * w, (e.y - e.ry * 0.5f) * h), size = Size(2 * e.rx * w, 1.5f * e.ry * h), style = Stroke(0.042f * w, cap = StrokeCap.Round))
                continue
            }
            val wide = if (mood == Mood.Alert) 1.12f else 1f
            val lid = (open() * if (mood == Mood.Sleepy) 0.34f else 1f).coerceIn(0.06f, 1f)
            val y = if (mood == Mood.Sleepy) e.y + 0.05f else e.y
            oval(e.x, y, e.rx * wide, e.ry * lid * wide, Color.White)
            val pupil = if (mood == Mood.Alert) 0.72f else 1f
            if (lid > 0.2f) oval(e.x + look().coerceIn(-1f, 1f) * (e.rx - e.px) * 0.92f, y, e.px * pupil, minOf(e.py * pupil, e.ry * lid * 0.92f), Ink)
        }
    }
}

/** Eye openness that blinks every few seconds; stays open when animations are off. */
@Composable
fun rememberBlink(): () -> Float {
    val open = remember { Animatable(1f) }
    val reduce = rememberReducedMotion()
    LaunchedEffect(reduce) {
        while (!reduce) {
            delay(Random.nextLong(2200, 5200))
            open.animateTo(0f, tween(80))
            open.animateTo(1f, tween(140))
        }
    }
    return { open.value }
}
