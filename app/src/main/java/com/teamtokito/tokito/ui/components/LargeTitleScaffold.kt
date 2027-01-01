package com.teamtokito.tokito.ui.components

import android.app.Activity
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.core.view.WindowCompat
import com.teamtokito.tokito.R
import com.teamtokito.tokito.ui.theme.Tokito

/** Height of what floats over the bottom of a tab: the tab bar and the system navigation bar. */
val LocalBottomChrome = staticCompositionLocalOf { 0.dp }

private val TopBarHeight = 64.dp

/** A two-line headline: the first line light, the second in the title weight. */
fun headline(light: String, strong: String): AnnotatedString = buildAnnotatedString {
    withStyle(SpanStyle(fontWeight = FontWeight.Light)) { append(light) }
    append("\n")
    append(strong)
}

/**
 * The frame of every screen: round buttons on top, a large title under them that moves into the
 * top bar as you scroll, then the content.
 *  - A tab ([onBack] is null) shows who is using Tokito on the left; that is also the menu.
 *  - A pushed screen shows the back button there, and has no tab bar under it.
 *  - A [hero] fills the top of the page, behind the buttons and the status bar.
 */
@Composable
fun LargeTitleScaffold(
    title: String,
    modifier: Modifier = Modifier,
    headline: AnnotatedString = AnnotatedString(title),
    hero: (@Composable () -> Unit)? = null,
    subtitle: (@Composable () -> Unit)? = null,
    listState: LazyListState = rememberLazyListState(),
    onBack: (() -> Unit)? = null,
    backLabel: String = stringResource(R.string.c_back),
    actions: @Composable RowScope.() -> Unit = {},
    bottomBar: (@Composable () -> Unit)? = null,
    content: LazyListScope.() -> Unit
) {
    val colors = Tokito.colors
    val density = LocalDensity.current
    val statusTop = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
    val bottomChrome = if (onBack == null) LocalBottomChrome.current else WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
    var titleHeight by remember { mutableIntStateOf(1) }
    var bottomBarHeight by remember { mutableIntStateOf(0) }
    // 0 with the large title in view, 1 once it has scrolled under the top bar.
    val progress by remember(listState) {
        derivedStateOf {
            if (listState.firstVisibleItemIndex > 0) 1f
            else (listState.firstVisibleItemScrollOffset / titleHeight.toFloat()).coerceIn(0f, 1f)
        }
    }

    // Under a hero the title sits lower, so everything that reacts to scrolling starts later.
    val late = hero != null
    val barShown = { smoothStep(if (late) 0.55f else 0f, if (late) 0.75f else 0.4f, progress) }
    if (late) {
        // The hero is pastel in both themes: dark status icons while it is behind them.
        val view = LocalView.current
        val overHero by remember { derivedStateOf { progress < 0.65f } }
        DisposableEffect(overHero, colors.isDark) {
            val bars = (view.context as? Activity)?.window?.let { WindowCompat.getInsetsController(it, view) }
            bars?.isAppearanceLightStatusBars = overHero || !colors.isDark
            onDispose { bars?.isAppearanceLightStatusBars = !colors.isDark }
        }
    }

    Box(modifier.fillMaxSize().pageGlow().windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Horizontal))) {
        LazyColumn(
            state = listState,
            modifier = Modifier
                .align(Alignment.TopCenter)
                .widthIn(max = 760.dp)
                .fillMaxSize()
                .then(if (bottomBar == null) Modifier.imePadding() else Modifier),
            contentPadding = PaddingValues(
                top = if (hero != null) 0.dp else statusTop + TopBarHeight,
                bottom = (if (bottomBar != null) with(density) { bottomBarHeight.toDp() } else bottomChrome) + Space.xxl
            )
        ) {
            item(key = "large-title") {
                Column(Modifier.fillMaxWidth().onSizeChanged { titleHeight = it.height.coerceAtLeast(1) }) {
                hero?.invoke()
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .graphicsLayer { alpha = 1f - smoothStep(if (late) 0.8f else 0.35f, if (late) 1f else 0.8f, progress) }
                        .padding(horizontal = Space.gutter)
                        .padding(top = Space.l, bottom = Space.s)
                ) {
                    Text(headline, style = MaterialTheme.typography.displayLarge, color = colors.textHigh, modifier = Modifier.semantics { heading() })
                    if (subtitle != null) Box(Modifier.padding(top = Space.xs)) { subtitle() }
                }
                }
            }
            content()
        }

        // Content fades out under the top bar instead of meeting a hard edge.
        Box(
            Modifier.fillMaxWidth().drawBehind {
                drawRect(
                    Brush.verticalGradient(0f to colors.background, 0.75f to colors.background.copy(alpha = 0.92f), 1f to colors.background.copy(alpha = 0f)),
                    alpha = barShown()
                )
            },
            contentAlignment = Alignment.TopCenter
        ) {
            Row(
                modifier = Modifier.widthIn(max = 760.dp).fillMaxWidth().padding(top = statusTop).heightIn(min = TopBarHeight).padding(horizontal = Space.m),
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (onBack != null) BarIconButton(AppleSymbols.ChevronLeft, backLabel, onBack)
                else AppMenuButton(nameAlpha = { 1f - smoothStep(0.5f, if (late) 0.6f else 0.9f, progress) }, onPastel = late)
                Spacer(Modifier.weight(1f))
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Space.xs), content = actions)
            }
        }

        Text(
            title,
            style = MaterialTheme.typography.titleMedium,
            color = colors.textHigh,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            textAlign = TextAlign.Center,
            modifier = Modifier
                .align(Alignment.TopCenter)
                .padding(top = statusTop)
                .height(TopBarHeight)
                .wrapContentHeight()
                .padding(horizontal = 76.dp)
                .clearAndSetSemantics { }
                .graphicsLayer { alpha = smoothStep(0.8f, 1f, progress) }
        )

        if (bottomBar != null) Box(
            Modifier.align(Alignment.BottomCenter).fillMaxWidth().onSizeChanged { bottomBarHeight = it.height }
        ) { bottomBar() }
    }
}

/** The page: near-black (or pale) with a soft plum and a soft blue light. */
@Composable
fun Modifier.pageGlow(): Modifier {
    val colors = Tokito.colors
    return drawWithCache {
        fun glow(color: Color, x: Float, y: Float, r: Float) =
            Brush.radialGradient(listOf(color, color.copy(alpha = 0f)), Offset(size.width * x, size.height * y), size.maxDimension * r)
        val lights = listOf(glow(colors.glowWarm, 0.55f, 0.12f, 0.42f), glow(colors.glowCool, 0.15f, 0.62f, 0.38f), glow(colors.glowWarm, 0.95f, 0.85f, 0.34f))
        onDrawBehind {
            drawRect(colors.background)
            lights.forEach { drawRect(it) }
        }
    }
}

@Composable
fun LargeTitleSubtitle(text: String) {
    Text(text, style = MaterialTheme.typography.bodyMedium, color = Tokito.colors.textMid)
}
