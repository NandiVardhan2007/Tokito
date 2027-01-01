@file:OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)
package com.teamtokito.tokito.ui.components

import com.teamtokito.tokito.R
import com.teamtokito.tokito.ui.T
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.awaitHorizontalTouchSlopOrCancellation
import androidx.compose.foundation.gestures.horizontalDrag
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathMeasure
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.input.pointer.util.VelocityTracker
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.semantics.toggleableState
import androidx.compose.ui.state.ToggleableState
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.teamtokito.tokito.ui.theme.Tokito
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.ln
import kotlin.math.sign
import kotlin.math.sqrt
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue

// =============================================================================
// SpringCheck (ported from React Bits <SpringCheck />)
// =============================================================================

private fun springCheckZeta(bounce: Float): Float =
    if (bounce <= 0f) 1f
    else (-ln(bounce.toDouble()) / sqrt(PI * PI + ln(bounce.toDouble()) * ln(bounce.toDouble()))).toFloat()

/**
 * Animated checkbox indicator from React Bits `<SpringCheck />`:
 * center-outward fill swell, overshoot box bounce, and progressive tick path draw.
 */
@Composable
fun SpringCheckBox(
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
    disabled: Boolean = false,
    color: Color = Tokito.colors.textLow,
    fillColor: Color = Tokito.colors.accentFill,
    checkColor: Color = Tokito.colors.onAccent,
    boxSize: Dp = 26.dp,
    boxRadius: Dp = 9.dp,
    bounce: Float = 0.2f,
    progressOut: ((Float) -> Unit)? = null
) {
    val reduce = rememberReducedMotion()
    val haptics = rememberHaptics()
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val pressScale by animateFloatAsState(
        targetValue = if (pressed && !reduce && !disabled) 0.92f else 1f,
        animationSpec = tween(160),
        label = "scPress"
    )

    val t = remember { Animatable(if (checked) 1f else 0f) }
    val damping = (1f - springCheckZeta(bounce.coerceIn(0f, 0.5f))).coerceIn(0.35f, 1f)
    LaunchedEffect(checked, reduce) {
        val target = if (checked) 1f else 0f
        if (reduce) {
            t.snapTo(target)
        } else {
            t.animateTo(
                target,
                spring(dampingRatio = damping, stiffness = Spring.StiffnessMediumLow)
            )
        }
    }
    progressOut?.invoke(t.value)

    val ringWidth = if (boxSize >= 24.dp) 2.dp else 1.5.dp
    val boxShape = RoundedCornerShape(boxRadius)
    val tickPath = remember { Path() }
    val tickMeasure = remember { PathMeasure() }
    val tickSegment = remember { Path() }

    Box(
        modifier = modifier
            .size(48.dp)
            .clickable(
                interactionSource = interaction,
                indication = null,
                enabled = !disabled,
                role = Role.Checkbox,
                onClick = {
                    haptics.confirm()
                    onCheckedChange(!checked)
                }
            )
            .semantics {
                stateDescription = if (checked) "Checked" else "Unchecked"
            },
        contentAlignment = Alignment.Center
    ) {
        val v = t.value
        val held = v.coerceIn(0f, 1f)
        val boxSwell = 1f + 0.35f * (v - 1f).coerceAtLeast(0f)
        val fillScale = v.coerceAtLeast(0f)

        Box(
            modifier = Modifier
                .size(boxSize)
                .graphicsLayer {
                    scaleX = pressScale * boxSwell
                    scaleY = pressScale * boxSwell
                }
                .clip(boxShape)
        ) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val rPx = boxRadius.toPx()
                val ringPx = ringWidth.toPx()
                drawRoundRect(
                    color = color.copy(alpha = 0.34f),
                    topLeft = Offset(ringPx / 2f, ringPx / 2f),
                    size = Size(size.width - ringPx, size.height - ringPx),
                    cornerRadius = CornerRadius(rPx, rPx),
                    style = Stroke(width = ringPx)
                )
                if (fillScale > 0.001f) {
                    val w = size.width * fillScale
                    val h = size.height * fillScale
                    val left = (size.width - w) / 2f
                    val top = (size.height - h) / 2f
                    drawRoundRect(
                        color = fillColor,
                        topLeft = Offset(left, top),
                        size = Size(w, h),
                        cornerRadius = CornerRadius(rPx * fillScale, rPx * fillScale)
                    )
                }
                if (held > 0.02f) {
                    tickPath.reset()
                    tickPath.moveTo(size.width * 0.25f, size.height * 0.53f)
                    tickPath.lineTo(size.width * 0.43f, size.height * 0.70f)
                    tickPath.lineTo(size.width * 0.76f, size.height * 0.33f)
                    tickMeasure.setPath(tickPath, false)
                    tickSegment.reset()
                    tickMeasure.getSegment(0f, tickMeasure.length * held, tickSegment, true)
                    drawPath(
                        path = tickSegment,
                        color = checkColor,
                        style = Stroke(
                            width = (size.width * 0.11f).coerceAtLeast(2f),
                            cap = StrokeCap.Round,
                            join = StrokeJoin.Round
                        )
                    )
                }
            }
        }
    }
}

// =============================================================================
// SquishSwitch (ported from React Bits <SquishSwitch />)
// =============================================================================

/**
 * Precision Apple-style toggle switch with a pure circular thumb, GPU sub-pixel glide,
 * position-locked track color morphing, and momentum-preserving spring physics.
 */
@Composable
fun SquishSwitch(
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    trackColor: Color = Tokito.colors.fill,
    trackOnColor: Color = Tokito.colors.accentFill,
    thumbColor: Color = Color.Unspecified,
    thumbOnColor: Color = Color.Unspecified,
    width: Dp = 51.dp,
    height: Dp = 31.dp,
    radius: Dp = 16.dp,
    @Suppress("UNUSED_PARAMETER") speed: Float = 50f,
    @Suppress("UNUSED_PARAMETER") stretch: Float = 0f,
    @Suppress("UNUSED_PARAMETER") colorDurationMs: Int = 220
) {
    val reduce = rememberReducedMotion()
    val haptics = rememberHaptics()
    val density = LocalDensity.current
    val scope = rememberCoroutineScope()

    val insetPx = with(density) { 2.dp.toPx() }
    val widthPx = with(density) { width.toPx() }
    val heightPx = with(density) { height.toPx() }
    val thumbPx = (heightPx - insetPx * 2f).coerceAtLeast(4f)
    val minX = insetPx
    val maxX = (widthPx - insetPx - thumbPx).coerceAtLeast(minX)
    val midX = (minX + maxX) / 2f

    val trackRadius = radius.coerceAtMost(height / 2)
    val appleSpring = remember {
        spring(dampingRatio = 0.82f, stiffness = 780f, visibilityThreshold = 0.05f)
    }

    val x = remember { Animatable(if (checked) maxX else minX) }
    var dragging by remember { mutableStateOf(false) }
    val checkedLatest by rememberUpdatedState(checked)
    val onCheckedLatest by rememberUpdatedState(onCheckedChange)

    LaunchedEffect(checked, dragging, minX, maxX, reduce) {
        if (dragging) return@LaunchedEffect
        val target = if (checked) maxX else minX
        if (reduce) {
            x.snapTo(target)
        } else {
            x.animateTo(targetValue = target, animationSpec = appleSpring)
        }
    }

    val progress = if (maxX > minX) {
        ((x.value - minX) / (maxX - minX)).coerceIn(0f, 1f)
    } else if (checked) {
        1f
    } else {
        0f
    }

    val resolvedThumbOff = if (thumbColor != Color.Unspecified) thumbColor else Color.White
    val resolvedThumbOn = if (thumbOnColor != Color.Unspecified) thumbOnColor else Color.White
    val resolvedTrackColor = lerp(trackColor, trackOnColor, progress)
    val resolvedThumbColor = lerp(resolvedThumbOff, resolvedThumbOn, progress)
    val rimAlpha = 0.14f * (1f - progress)

    Box(
        modifier = modifier
            .size(width, height)
            .alpha(if (enabled) 1f else 0.45f)
            .clip(RoundedCornerShape(trackRadius))
            .background(resolvedTrackColor)
            .border(0.65.dp, Color.White.copy(alpha = rimAlpha), RoundedCornerShape(trackRadius))
            .semantics {
                role = Role.Switch
                toggleableState = if (checked) ToggleableState.On else ToggleableState.Off
                stateDescription = if (checked) com.teamtokito.tokito.ui.T.s(com.teamtokito.tokito.R.string.c_on) else com.teamtokito.tokito.ui.T.s(com.teamtokito.tokito.R.string.c_off)
                if (enabled) {
                    onClick {
                        haptics.tick()
                        onCheckedLatest(!checkedLatest)
                        true
                    }
                }
            }
            .pointerInput(enabled, minX, maxX, reduce) {
                if (!enabled) return@pointerInput
                val tracker = VelocityTracker()
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false)
                    tracker.resetTracking()
                    tracker.addPosition(down.uptimeMillis, down.position)

                    var isHorizontalDrag = false
                    var dragStartThresholdCrossed = checkedLatest

                    val dragChange = awaitHorizontalTouchSlopOrCancellation(down.id) { change, overSlop ->
                        change.consume()
                        isHorizontalDrag = true
                        dragging = true
                        tracker.addPosition(change.uptimeMillis, change.position)
                        scope.launch(start = CoroutineStart.UNDISPATCHED) {
                            x.stop()
                            val nx = (x.value + overSlop).coerceIn(minX, maxX)
                            x.snapTo(nx)
                        }
                    }

                    if (isHorizontalDrag && dragChange != null) {
                        dragStartThresholdCrossed = x.value > midX
                        val completed = horizontalDrag(dragChange.id) { change ->
                            val delta = change.positionChange().x
                            change.consume()
                            tracker.addPosition(change.uptimeMillis, change.position)
                            val nx = (x.value + delta).coerceIn(minX, maxX)
                            scope.launch(start = CoroutineStart.UNDISPATCHED) {
                                x.snapTo(nx)
                            }
                            val overMid = nx > midX
                            if (overMid != dragStartThresholdCrossed) {
                                dragStartThresholdCrossed = overMid
                                haptics.tick()
                            }
                        }

                        val vx = if (completed) tracker.calculateVelocity().x else 0f
                        val projected = x.value + vx * 0.06f
                        val finalChecked = projected > midX
                        dragging = false
                        if (finalChecked != checkedLatest) {
                            if (!completed) haptics.tick()
                            onCheckedLatest(finalChecked)
                        }
                        scope.launch(start = CoroutineStart.UNDISPATCHED) {
                            val target = if (finalChecked) maxX else minX
                            if (reduce) {
                                x.snapTo(target)
                            } else {
                                x.animateTo(
                                    targetValue = target,
                                    animationSpec = appleSpring,
                                    initialVelocity = vx
                                )
                            }
                        }
                    } else if (!isHorizontalDrag) {
                        // Wait cleanly for release without consuming vertical scroll
                        val upOrCancel = currentEvent.changes.firstOrNull { it.id == down.id }
                        if (upOrCancel == null || (!upOrCancel.isConsumed && !upOrCancel.pressed)) {
                            haptics.tick()
                            onCheckedLatest(!checkedLatest)
                        } else {
                            while (true) {
                                val event = awaitPointerEvent()
                                val ptr = event.changes.firstOrNull { it.id == down.id } ?: break
                                if (ptr.isConsumed) break
                                if (!ptr.pressed) {
                                    ptr.consume()
                                    haptics.tick()
                                    onCheckedLatest(!checkedLatest)
                                    break
                                }
                            }
                        }
                    }
                }
            }
    ) {
        val thumbDp = with(density) { thumbPx.toDp() }
        Box(
            modifier = Modifier
                .graphicsLayer {
                    translationX = x.value
                    translationY = insetPx
                }
                .size(thumbDp)
                .shadow(
                    elevation = 3.dp,
                    shape = CircleShape,
                    ambientColor = Color.Black.copy(alpha = 0.45f),
                    spotColor = Color.Black.copy(alpha = 0.45f)
                )
                .clip(CircleShape)
                .background(resolvedThumbColor)
                .border(0.5.dp, Color.Black.copy(alpha = 0.08f), CircleShape)
        )
    }
}

// =============================================================================
// JellyRadio (ported from React Bits <JellyRadio />)
// =============================================================================

enum class JellyRadioSize(val height: Dp, val fontSize: TextUnit, val horizontalPadding: Dp) {
    Sm(28.dp, 12.sp, 12.dp),
    Md(36.dp, 13.sp, 16.dp),
    Lg(44.dp, 14.sp, 20.dp)
}

data class JellyRadioItem(
    val value: String,
    val label: String = value,
    val icon: ImageVector? = null,
    val disabled: Boolean = false
)

/**
 * Tactile radio chip group ported from React Bits `<JellyRadio />`.
 *
 * The selected chip swells with a wide-before-tall jelly spring while neighboring chips barge
 * outward and shrink slightly, staggered by distance from the active chip.
 */
@Composable
fun JellyRadio(
    items: List<JellyRadioItem>,
    selectedValue: String,
    onSelect: (value: String, index: Int) -> Unit,
    modifier: Modifier = Modifier,
    chipColor: Color = Tokito.colors.card,
    activeColor: Color = Tokito.colors.accentFill,
    textColor: Color = Tokito.colors.textHigh,
    activeTextColor: Color = Tokito.colors.onAccent,
    size: JellyRadioSize = JellyRadioSize.Md,
    gap: Dp = 8.dp,
    radius: Dp = 18.dp,
    swell: Float = 0.2f,
    barge: Dp = 6.dp,
    shrink: Float = 0.05f,
    jelly: Float = 1f,
    bounce: Float = 0.25f,
    staggerMs: Long = 22L,
    stiffness: Float = 580f,
    disabled: Boolean = false
) {
    if (items.isEmpty()) return

    val colors = Tokito.colors
    val reduce = rememberReducedMotion()
    val haptics = rememberHaptics()
    val density = LocalDensity.current

    val at = items.indexOfFirst { it.value == selectedValue }.coerceAtLeast(0)
    val itemsKey = remember(items) { items.joinToString("|") { it.value } }
    val widthsPx = remember(itemsKey) { MutableList(items.size) { 0 } }
    val anims = remember(itemsKey) {
        List(items.size) {
            Triple(Animatable(0f), Animatable(1f), Animatable(1f))
        }
    }
    var measuredCount by remember(itemsKey) { mutableIntStateOf(0) }

    val bargePx = with(density) { barge.toPx() }
    val chipHeightPx = with(density) { size.height.toPx() }
    val maxWidthPx = widthsPx.maxOrNull()?.toFloat() ?: 0f
    val padXDp = with(density) { (ceil((maxWidthPx * swell * 1.3f) / 2f + bargePx) + 2f).toDp() }
    val padYDp = with(density) { (ceil((chipHeightPx * swell) / 2f) + 2f).toDp() }

    LaunchedEffect(at, measuredCount, itemsKey, swell, barge, shrink, jelly, bounce, staggerMs, stiffness, reduce) {
        val selW = widthsPx.getOrElse(at) { 0 }.toFloat()
        val push = (selW * swell) / 2f + bargePx
        anims.forEachIndexed { i, (xAnim, sxAnim, syAnim) ->
            val on = i == at
            val far = abs(i - at)
            val dir = (i - at).sign.toFloat()
            val targetX = dir * push
            val targetScale = if (on) 1f + swell else 1f - shrink

            if (reduce || measuredCount == 0) {
                xAnim.snapTo(targetX)
                sxAnim.snapTo(targetScale)
                syAnim.snapTo(targetScale)
            } else {
                val k = (stiffness * (1f - 0.12f * minOf(far, 3))).coerceAtLeast(80f)
                val baseDamping = (1f - bounce).coerceIn(0.25f, 1f)
                val sxDamping = (1f - minOf(0.85f, bounce + 0.3f * jelly)).coerceIn(0.15f, 1f)
                val delayMs = far * staggerMs

                launch {
                    if (delayMs > 0) delay(delayMs)
                    xAnim.animateTo(targetX, spring(dampingRatio = baseDamping, stiffness = k))
                }
                launch {
                    if (delayMs > 0) delay(delayMs)
                    sxAnim.animateTo(targetScale, spring(dampingRatio = sxDamping, stiffness = k * (1f + 0.24f * jelly)))
                }
                launch {
                    val syDelay = delayMs + (50f * jelly).toLong().coerceAtLeast(0L)
                    if (syDelay > 0) delay(syDelay)
                    syAnim.animateTo(targetScale, spring(dampingRatio = baseDamping, stiffness = k * (1f - 0.14f * jelly)))
                }
            }
        }
    }

    val chipShape = RoundedCornerShape(radius)

    androidx.compose.foundation.layout.FlowRow(
        modifier = modifier
            .alpha(if (disabled) 0.5f else 1f)
            .padding(horizontal = padXDp, vertical = padYDp),
        horizontalArrangement = Arrangement.spacedBy(gap),
        verticalArrangement = Arrangement.spacedBy(gap),
        itemVerticalAlignment = Alignment.CenterVertically
    ) {
        items.forEachIndexed { i, item ->
            val isSelected = i == at
            val isEnabled = !disabled && !item.disabled
            val (xAnim, sxAnim, syAnim) = anims[i]
            val interaction = remember { MutableInteractionSource() }
            val pressed by interaction.collectIsPressedAsState()

            val bg by animateColorAsState(
                targetValue = if (isSelected) activeColor else chipColor,
                animationSpec = tween(200),
                label = "jrBg"
            )
            val fg by animateColorAsState(
                targetValue = if (isSelected) activeTextColor else textColor,
                animationSpec = tween(200),
                label = "jrFg"
            )
            val pressScale by animateFloatAsState(
                targetValue = if (pressed && !reduce && isEnabled) 0.97f else 1f,
                animationSpec = tween(160),
                label = "jrPress"
            )

            Row(
                modifier = Modifier
                    .onSizeChanged { sz ->
                        if (widthsPx[i] != sz.width) {
                            widthsPx[i] = sz.width
                            measuredCount++
                        }
                    }
                    .graphicsLayer {
                        translationX = xAnim.value
                        scaleX = sxAnim.value * pressScale
                        scaleY = syAnim.value * pressScale
                    }
                    .height(size.height)
                    .alpha(if (!disabled && item.disabled) 0.4f else 1f)
                    .clip(chipShape)
                    .background(bg)
                    .then(
                        if (!isSelected) Modifier.border(0.5.dp, colors.cardBorder, chipShape)
                        else Modifier
                    )
                    .clickable(
                        interactionSource = interaction,
                        indication = null,
                        enabled = isEnabled && !isSelected,
                        role = Role.RadioButton
                    ) {
                        haptics.tick()
                        onSelect(item.value, i)
                    }
                    .padding(horizontal = size.horizontalPadding),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                if (item.icon != null) {
                    Icon(
                        imageVector = item.icon,
                        contentDescription = null,
                        tint = fg,
                        modifier = Modifier.size((size.fontSize.value + 2f).dp)
                    )
                }
                Text(
                    text = item.label,
                    style = MaterialTheme.typography.labelLarge.copy(
                        fontSize = size.fontSize,
                        fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Medium
                    ),
                    color = fg,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

/**
 * Official 4-color Google "G" mark drawn with Compose Canvas.
 */
@Composable
fun GoogleLogo(modifier: Modifier = Modifier) {
    Canvas(modifier = modifier.size(20.dp)) {
        val w = size.width
        val h = size.height
        val strokeW = w * 0.18f
        val pad = strokeW / 2f + w * 0.04f
        val arcSize = Size(w - pad * 2f, h - pad * 2f)
        val topLeft = Offset(pad, pad)

        // Red (top-left to top-right)
        drawArc(
            color = Color(0xFFEA4335),
            startAngle = 212f,
            sweepAngle = 104f,
            useCenter = false,
            topLeft = topLeft,
            size = arcSize,
            style = Stroke(width = strokeW, cap = StrokeCap.Butt)
        )
        // Yellow (left)
        drawArc(
            color = Color(0xFFFBBC05),
            startAngle = 148f,
            sweepAngle = 66f,
            useCenter = false,
            topLeft = topLeft,
            size = arcSize,
            style = Stroke(width = strokeW, cap = StrokeCap.Butt)
        )
        // Green (bottom)
        drawArc(
            color = Color(0xFF34A853),
            startAngle = 42f,
            sweepAngle = 108f,
            useCenter = false,
            topLeft = topLeft,
            size = arcSize,
            style = Stroke(width = strokeW, cap = StrokeCap.Butt)
        )
        // Blue (right arc + horizontal bar)
        drawArc(
            color = Color(0xFF4285F4),
            startAngle = -10f,
            sweepAngle = 54f,
            useCenter = false,
            topLeft = topLeft,
            size = arcSize,
            style = Stroke(width = strokeW, cap = StrokeCap.Butt)
        )
        val barY = h * 0.5f
        drawLine(
            color = Color(0xFF4285F4),
            start = Offset(w * 0.50f, barY),
            end = Offset(w - pad + strokeW * 0.42f, barY),
            strokeWidth = strokeW,
            cap = StrokeCap.Butt
        )
    }
}

