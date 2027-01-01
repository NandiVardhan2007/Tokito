package com.teamtokito.tokito.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import com.teamtokito.tokito.ui.components.BarIconButton
import com.teamtokito.tokito.ui.components.pageGlow
import com.teamtokito.tokito.ui.components.pressScale
import com.teamtokito.tokito.ui.theme.Ink
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.teamtokito.tokito.R
import com.teamtokito.tokito.models.Downloads
import com.teamtokito.tokito.models.Pack
import com.teamtokito.tokito.ui.components.InsetGroup
import com.teamtokito.tokito.ui.components.PackRow
import com.teamtokito.tokito.ui.components.packSize
import com.teamtokito.tokito.ui.T
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import com.teamtokito.tokito.db.AppDatabase
import com.teamtokito.tokito.db.entities.UserProfile
import com.teamtokito.tokito.ui.components.AppleSymbols
import com.teamtokito.tokito.ui.components.LinkButton
import com.teamtokito.tokito.ui.components.Motion
import com.teamtokito.tokito.ui.components.PrimaryButton
import com.teamtokito.tokito.ui.components.Space
import com.teamtokito.tokito.ui.components.SquishSwitch
import com.teamtokito.tokito.ui.components.TokitoTextField
import com.teamtokito.tokito.ui.components.appear
import com.teamtokito.tokito.ui.components.rememberHaptics
import com.teamtokito.tokito.ui.components.rememberReducedMotion
import com.teamtokito.tokito.ui.theme.Tokito
import kotlinx.coroutines.launch
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue

private const val STEP_COUNT = 6

/** First-run setup: what Tokito does, one page each, then the choices that are yours; the ring around the arrow shows how far along you are. */
@Composable
fun OnboardingStepperScreen(onFinished: () -> Unit) {
    val context = LocalContext.current
    val colors = Tokito.colors
    val scope = rememberCoroutineScope()
    val haptics = rememberHaptics()
    val focus = LocalFocusManager.current
    val reduced = rememberReducedMotion()

    var step by rememberSaveable { mutableIntStateOf(0) }
    var displayName by rememberSaveable { mutableStateOf("") }
    var watchDeadlines by rememberSaveable { mutableStateOf(true) }
    var guardLinks by rememberSaveable { mutableStateOf(true) }
    val downloads by Downloads.state.collectAsStateWithLifecycle()
    // Telugu is offered switched on only to those who use it, so nobody downloads a voice they never hear.
    var picked by remember { mutableStateOf(setOfNotNull(Pack.Ai, Pack.Voices, Pack.Telugu.takeIf { java.util.Locale.getDefault().language == "te" })) }
    var saving by remember { mutableStateOf(false) }
    var saveError by remember { mutableStateOf<String?>(null) }

    fun finish() {
        if (saving) return
        saving = true
        saveError = null
        scope.launch {
            try {
                val trimmed = displayName.trim()
                if (trimmed.isNotBlank()) {
                    val dao = AppDatabase.getDatabase(context).userProfileDao()
                    val existing = dao.getUserProfileSync() ?: UserProfile()
                    if (existing.firstName.isBlank()) dao.insertOrUpdateProfile(existing.copy(id = 1, firstName = trimmed))
                }
                context.getSharedPreferences("tokito_prefs", 0).edit()
                    .putBoolean("watch_deadlines", watchDeadlines)
                    .putBoolean("check_notification_links", guardLinks).apply()
                haptics.confirm()
                onFinished()
            } catch (e: kotlinx.coroutines.CancellationException) {
                throw e
            } catch (_: Exception) {
                saveError = T.s(R.string.ob_save_err)
            } finally {
                saving = false
            }
        }
    }

    fun go(to: Int) {
        saveError = null
        step = to.coerceIn(0, STEP_COUNT - 1)
    }

    Box(Modifier.fillMaxSize().pageGlow()) {
        AnimatedVisibility(step == 0, Modifier.align(Alignment.TopEnd), enter = fadeIn(Motion.fade(Motion.Standard)), exit = fadeOut(Motion.fade(Motion.Fast))) {
            Image(
                painterResource(R.drawable.art_welcome), contentDescription = null, alignment = Alignment.TopEnd, contentScale = ContentScale.Fit,
                modifier = Modifier.fillMaxWidth().fillMaxHeight(0.5f)
            )
        }
        Column(
            modifier = Modifier.align(Alignment.TopCenter).widthIn(max = 560.dp).fillMaxSize().systemBarsPadding().imePadding(),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Row(
                modifier = Modifier.fillMaxWidth().height(64.dp).padding(horizontal = Space.m),
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (step > 0) BarIconButton(AppleSymbols.ChevronLeft, stringResource(R.string.c_back), { if (!saving) go(step - 1) })
                Spacer(Modifier.weight(1f))
                // On the first page Skip sits over the artwork, so it gets its own dark backing.
                LinkButton(
                    text = stringResource(R.string.c_skip), enabled = !saving, color = if (step == 0) Color.White else colors.textHigh, style = MaterialTheme.typography.titleSmall, onClick = onFinished,
                    modifier = Modifier.clip(CircleShape).background(if (step == 0) Ink.copy(alpha = 0.55f) else colors.fill).padding(horizontal = Space.s)
                )
            }

            AnimatedContent(
                targetState = step,
                modifier = Modifier.weight(1f).fillMaxWidth(),
                transitionSpec = {
                    val dir = if (targetState > initialState) 1 else -1
                    if (reduced) {
                        fadeIn(Motion.fade(Motion.Standard)) togetherWith fadeOut(Motion.fade(Motion.Fast))
                    } else {
                        (slideInHorizontally(Motion.standard<IntOffset>()) { it / 5 * dir } + fadeIn(Motion.fade(Motion.Standard, delayMs = 60))) togetherWith
                            (slideOutHorizontally(Motion.standard<IntOffset>()) { -it / 5 * dir } + fadeOut(Motion.fade(Motion.Fast)))
                    }.using(SizeTransform(clip = false))
                },
                label = "onboardingPage"
            ) { page ->
                Column(
                    modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = Space.xxl, vertical = Space.l),
                    verticalArrangement = if (page < 4) Arrangement.Bottom else Arrangement.Top
                ) {
                    when (page) {
                        0 -> PageText(stringResource(R.string.ob_welcome_t), stringResource(R.string.ob_welcome_d))
                        1 -> { DeadlineArt(); PageText(stringResource(R.string.ob_deadline_t), stringResource(R.string.ob_deadline_d)) }
                        2 -> { ScamArt(); PageText(stringResource(R.string.ob_scam_t), stringResource(R.string.ob_scam_d)) }
                        3 -> { PrivateArt(); PageText(stringResource(R.string.ob_private_t), stringResource(R.string.ob_private_d)) }
                        4 -> {
                            PageText(stringResource(R.string.ob_yours_t), stringResource(R.string.ob_watch_d))
                            Column(Modifier.appear(2).fillMaxWidth().padding(top = Space.xxl), verticalArrangement = Arrangement.spacedBy(Space.s)) {
                                TokitoTextField(
                                    value = displayName,
                                    onValueChange = { displayName = it },
                                    placeholder = stringResource(R.string.ob_name_ph),
                                    label = stringResource(R.string.ob_name_label),
                                    modifier = Modifier.padding(bottom = Space.s),
                                    imeAction = ImeAction.Done,
                                    onImeAction = { focus.clearFocus() }
                                )
                                ToggleCard(stringResource(R.string.ob_commit_t), stringResource(R.string.ob_commit_d), watchDeadlines) { watchDeadlines = it; haptics.tick() }
                                ToggleCard(stringResource(R.string.ob_links_t), stringResource(R.string.ob_links_d), guardLinks) { guardLinks = it; haptics.tick() }
                            }
                        }
                        else -> {
                            PageText(stringResource(R.string.pk_title), stringResource(R.string.pk_sub))
                            Column(Modifier.appear(2).fillMaxWidth().padding(top = Space.xl)) {
                                InsetGroup(edgeToEdge = true) {
                                    rows(Pack.entries - Pack.AiPlus, key = { it.name }) { pack ->
                                        PackRow(pack, chosen = pack in picked, onChoose = { on -> haptics.tick(); picked = if (on) picked + pack else picked - pack })
                                    }
                                }
                            }
                        }
                    }
                }
            }

            saveError?.let {
                Text(
                    it,
                    style = MaterialTheme.typography.bodyMedium,
                    color = colors.danger,
                    modifier = Modifier.padding(horizontal = Space.xxl, vertical = Space.s).semantics { liveRegion = LiveRegionMode.Polite }
                )
            }
            Box(Modifier.fillMaxWidth().padding(horizontal = Space.xxl, vertical = Space.xl), contentAlignment = Alignment.Center) {
                if (step == STEP_COUNT - 1) {
                    val waiting = (picked - downloads.keys).filterNot { Downloads.isInstalled(context, it) }
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        if (waiting.isNotEmpty()) PrimaryButton(
                            stringResource(R.string.pk_get, packSize(waiting.sumOf { it.bytes })), icon = AppleSymbols.CloudDownload,
                            onClick = { haptics.confirm(); waiting.forEach { Downloads.start(context, it) } }
                        ) else PrimaryButton(
                            stringResource(if (saving) R.string.ob_saving else if (downloads.isNotEmpty()) R.string.pk_go_on else R.string.ob_get_started), onClick = { finish() }, enabled = !saving
                        )
                        if (waiting.isNotEmpty()) LinkButton(stringResource(R.string.pk_later), onClick = { finish() }, enabled = !saving)
                    }
                }
                else NextButton((step + 1f) / STEP_COUNT) { go(step + 1) }
            }
        }
    }
}

/** A round arrow inside a ring that fills as the setup goes on. */
@Composable
private fun NextButton(progress: Float, onClick: () -> Unit) {
    val colors = Tokito.colors
    val interaction = remember { MutableInteractionSource() }
    val sweep by animateFloatAsState(360f * progress, Motion.standard(), label = "setup")
    val label = stringResource(R.string.c_continue)
    Box(
        Modifier
            .size(100.dp)
            .pressScale(interaction, 0.95f)
            .drawBehind { drawArc(colors.accentFill, -90f, sweep, useCenter = false, topLeft = Offset(2.dp.toPx(), 2.dp.toPx()), size = Size(size.width - 4.dp.toPx(), size.height - 4.dp.toPx()), style = Stroke(3.dp.toPx(), cap = StrokeCap.Round)) }
            .padding(13.dp)
            .clip(CircleShape)
            .background(colors.accentFill)
            .clickable(interactionSource = interaction, indication = null, role = Role.Button, onClick = onClick)
            .semantics { contentDescription = label },
        contentAlignment = Alignment.Center
    ) { Icon(AppleSymbols.ArrowUp, contentDescription = null, tint = colors.onAccent, modifier = Modifier.size(24.dp).rotate(90f)) }
}

@Composable
private fun PageText(title: String, body: String) {
    val colors = Tokito.colors
    Column(Modifier.appear(1), verticalArrangement = Arrangement.spacedBy(Space.m)) {
        Text(title, style = MaterialTheme.typography.displayLarge, color = colors.textHigh, modifier = Modifier.semantics { heading() })
        Text(body, style = MaterialTheme.typography.bodyLarge, color = colors.textMid)
    }
}

@Composable
private fun ToggleCard(title: String, subtitle: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    val colors = Tokito.colors
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(Space.cardRadius))
            .background(colors.card)
            .padding(horizontal = Space.xl, vertical = Space.l),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(Modifier.weight(1f).padding(end = Space.m)) {
            Text(title, style = MaterialTheme.typography.titleMedium, color = colors.textHigh)
            Text(subtitle, style = MaterialTheme.typography.bodyMedium, color = colors.textMid)
        }
        SquishSwitch(checked = checked, onCheckedChange = onChange)
    }
}
