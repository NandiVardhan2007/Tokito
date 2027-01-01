package com.teamtokito.tokito.ui.screens

import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.LifecycleResumeEffect
import com.teamtokito.tokito.R
import com.teamtokito.tokito.automation.PermissionChecker
import com.teamtokito.tokito.db.CapturedEvent
import com.teamtokito.tokito.models.Downloads
import com.teamtokito.tokito.net.DnsGuardService
import com.teamtokito.tokito.ui.components.PackRow
import com.teamtokito.tokito.trace.Trace
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.teamtokito.tokito.security.BrowserRouter
import com.teamtokito.tokito.ui.T
import com.teamtokito.tokito.ui.components.AppleSymbols
import com.teamtokito.tokito.ui.components.CommitmentRow
import com.teamtokito.tokito.ui.components.HeaderStyle
import com.teamtokito.tokito.ui.components.IconWell
import com.teamtokito.tokito.ui.components.LargeTitleScaffold
import com.teamtokito.tokito.ui.components.PrimaryButton
import com.teamtokito.tokito.ui.components.Space
import com.teamtokito.tokito.ui.components.SwipeAction
import com.teamtokito.tokito.ui.components.SwipeActionBox
import com.teamtokito.tokito.ui.components.TranslucentCard
import com.teamtokito.tokito.ui.components.insetSection
import com.teamtokito.tokito.ui.components.skeletonSection
import com.teamtokito.tokito.ui.components.PastelCard
import com.teamtokito.tokito.ui.components.BentoRow
import com.teamtokito.tokito.ui.components.Mood
import com.teamtokito.tokito.ui.components.SpiritStage
import com.teamtokito.tokito.ui.components.appear
import com.teamtokito.tokito.ui.components.headline
import com.teamtokito.tokito.ui.theme.Pastel
import com.teamtokito.tokito.ui.theme.Tokito
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.size
import androidx.compose.ui.graphics.vector.ImageVector
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/** Today: what needs you, then whether this phone is protected. */
@Composable
fun TodayScreen(
    events: List<CapturedEvent>,
    onDone: (CapturedEvent) -> Unit,
    onOpenUrgent: () -> Unit = {},
    onOpenProtection: () -> Unit = {},
    onOpenTrace: () -> Unit = {},
    onOpenAsk: () -> Unit = {},
    onOpenSettings: () -> Unit = {},
    loading: Boolean = false
) {
    val context = LocalContext.current
    val (capture, access) = rememberCaptureHealth()
    val now = rememberMinute()
    val downloads by Downloads.state.collectAsStateWithLifecycle()
    val traceOrNull by remember { Trace.observe(context) }.collectAsStateWithLifecycle(initialValue = null)
    val trace = traceOrNull ?: Trace.State()
    val knowing = loading || traceOrNull == null // say nothing about the day before it has been read
    val today = remember(now) { SimpleDateFormat("EEEE d MMMM", Locale.getDefault()).format(Date()) }
    val (urgent, rest) = remember(events) { partitionUrgentEvents(events) }
    val sourceNames = rememberSourceAppNames(events)
    var checksLinks by remember { mutableStateOf(BrowserRouter.isLinkOpener(context)) }
    var webOn by remember { mutableStateOf(DnsGuardService.isOn(context)) }
    val prefs = remember { context.getSharedPreferences("tokito_prefs", 0) }
    fun mayAlert() = androidx.core.app.NotificationManagerCompat.from(context).areNotificationsEnabled()
    var canAlert by remember { mutableStateOf(mayAlert()) }
    var checksMessages by remember { mutableStateOf(prefs.getBoolean("check_notification_links", true)) }
    LifecycleResumeEffect(context) {
        checksLinks = BrowserRouter.isLinkOpener(context)
        webOn = DnsGuardService.isOn(context)
        canAlert = mayAlert()
        checksMessages = prefs.getBoolean("check_notification_links", true)
        onPauseOrDispose { }
    }
    val linkRole = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) {
        checksLinks = BrowserRouter.isLinkOpener(context)
    }

    val sUrgent = stringResource(R.string.c_urgent)
    val sComing = stringResource(R.string.td_coming)
    val sNeeds = stringResource(R.string.td_needs)
    val sSeeAll = stringResource(R.string.lb_see_all)
    val sOn = stringResource(R.string.c_on)
    val sOff = stringResource(R.string.c_off)
    val open = trace.campaigns.count { c -> c.indicators.any { it !in trace.blocked } }
    val warnsMessages = checksMessages && access && canAlert // an alert Android will not show protects nobody
    val protections = listOf(checksLinks, webOn, warnsMessages)
    LargeTitleScaffold(
        title = stringResource(R.string.tab_today),
        hero = {
            val sleepy = !capture || !access
            SpiritStage(
                mood = if (knowing) Mood.Calm else if (sleepy) Mood.Sleepy else if (open > 0 || urgent.isNotEmpty()) Mood.Alert else if (protections.all { it } && events.isEmpty()) Mood.Happy else Mood.Calm,
                says = if (knowing) null else stringResource(if (sleepy) R.string.sp_asleep else if (open > 0) R.string.sp_scam else if (events.isNotEmpty()) R.string.sp_alert else R.string.sp_quiet)
            )
        },
        headline = headline(
            today,
            when {
                knowing -> ""
                events.isNotEmpty() -> stringResource(R.string.td_need_you, events.size)
                !capture -> stringResource(R.string.td_paused)
                !access -> stringResource(R.string.td_access_off) // never claim all is clear while nothing is being read
                open > 0 -> stringResource(R.string.td_scams)
                else -> stringResource(R.string.td_caught_up)
            }
        )
    ) {
        if (loading) {
            skeletonSection("today-loading", rows = 3)
            return@LargeTitleScaffold
        }

        if (!capture || !access) {
            item(key = "setup") {
                TodayCard(
                    icon = AppleSymbols.Bell,
                    title = stringResource(if (!capture) R.string.td_resume else R.string.td_find),
                    message = stringResource(if (!capture) R.string.td_m_resume else R.string.td_m_access)
                ) {
                    PrimaryButton(
                        text = stringResource(if (!capture) R.string.td_open_settings else R.string.td_allow_access),
                        onClick = {
                            if (!capture) onOpenSettings()
                            else PermissionChecker.openSettingsSafely(context, Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS)
                        }
                    )
                }
            }
        }

        item(key = "update") { com.teamtokito.tokito.ui.components.UpdateCard() }

        if (downloads.isNotEmpty()) insetSection(key = "downloads") { rows(downloads.keys.toList(), key = { it.name }) { PackRow(it) } }

        commitmentSection("urgent", sUrgent, urgent, sourceNames, onDone, headerAction = sSeeAll to onOpenUrgent)
        commitmentSection("coming-up", if (urgent.isEmpty()) sNeeds else sComing, rest, sourceNames, onDone)

        item(key = "bento") {
            Column(Modifier.padding(top = Space.l)) {
                BentoRow(
                    1.35f to { m ->
                        PastelCard(
                            stringResource(if (protections.all { it }) R.string.td_protect_ok else R.string.td_protect_more), Pastel.Lavender, AppleSymbols.Shield, m.appear(0),
                            big = "${protections.count { it }}/${protections.size}", minHeight = 190.dp, onClick = onOpenProtection
                        )
                    },
                    1f to { m -> PastelCard(stringResource(R.string.tc_title), Pastel.Pink, AppleSymbols.ShieldAlert, m.appear(1), big = open.toString(), onClick = onOpenTrace) }
                )
                BentoRow(
                    1f to { m ->
                        PastelCard(stringResource(R.string.pm_links), Pastel.Yellow, AppleSymbols.OpenExternal, m.appear(2), chip = if (checksLinks) sOn else sOff) {
                            linkRole.launch(if (checksLinks) BrowserRouter.defaultAppsSettingsIntent() else BrowserRouter.becomeLinkOpenerIntent(context))
                        }
                    },
                    1.35f to { m -> PastelCard(stringResource(R.string.dns_title), Pastel.Mint, AppleSymbols.Globe, m.appear(3), chip = if (webOn) sOn else sOff, onClick = onOpenSettings) }
                )
                BentoRow(
                    1.35f to { m ->
                        PastelCard(stringResource(R.string.td_scam), Pastel.Peach, AppleSymbols.ChatBubble, m.appear(4), chip = if (warnsMessages) sOn else sOff) {
                            when {
                                !access -> PermissionChecker.openSettingsSafely(context, Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS)
                                !checksMessages -> onOpenSettings()
                                !canAlert -> context.startActivity(android.content.Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName))
                                else -> onOpenProtection()
                            }
                        }
                    },
                    1f to { m -> PastelCard(stringResource(R.string.tb_scan_cd), Pastel.Lavender, AppleSymbols.QrCode, m.appear(5)) { com.teamtokito.tokito.security.ScanGuardActivity.open(context) } }
                )
            }
        }
    }
}

/** The one thing Today has to say when there is no list to show. */
@Composable
private fun TodayCard(icon: ImageVector, title: String, message: String, action: @Composable () -> Unit) {
    val colors = Tokito.colors
    TranslucentCard(modifier = Modifier.padding(horizontal = Space.gutter).padding(top = Space.s), padding = PaddingValues(Space.xl)) {
        IconWell(icon, colors.accent, size = 48.dp)
        Spacer(Modifier.height(Space.l))
        Text(title, style = MaterialTheme.typography.headlineSmall, color = colors.textHigh)
        Spacer(Modifier.height(Space.xs))
        Text(message, style = MaterialTheme.typography.bodyMedium, color = colors.textMid)
        Spacer(Modifier.height(Space.l))
        action()
    }
}

internal fun LazyListScope.commitmentSection(
    key: String,
    header: String,
    events: List<CapturedEvent>,
    sourceNames: Map<Int, String>,
    onDone: (CapturedEvent) -> Unit,
    headerStyle: HeaderStyle = HeaderStyle.Prominent,
    headerAction: Pair<String, () -> Unit>? = null
) {
    insetSection(key = key, header = header, headerStyle = headerStyle, headerAction = headerAction) {
        rows(events, key = { it.id }) { event ->
            SwipeActionBox(
                startAction = SwipeAction(
                    label = T.s(R.string.c_done),
                    icon = AppleSymbols.CheckCircle,
                    tint = Tokito.colors.success,
                    removes = true,
                    onCommit = { onDone(event) }
                )
            ) {
                CommitmentRow(event = event, sourceName = sourceNames[event.id].orEmpty(), onDone = { onDone(event) })
            }
        }
    }
}

internal fun partitionUrgentEvents(events: List<CapturedEvent>): Pair<List<CapturedEvent>, List<CapturedEvent>> =
    events.partition { it.urgency.equals("high", ignoreCase = true) }

internal fun filterUrgentEvents(
    events: List<CapturedEvent>,
    query: String,
    sourceNames: Map<Int, String>
): List<CapturedEvent> {
    val q = query.trim()
    if (q.isEmpty()) return events
    return events.filter { event ->
        listOfNotNull(
            event.extractedWhat,
            event.extractedWho,
            event.extractedWhen,
            event.category,
            event.rawText,
            sourceNames[event.id]
        ).any { field -> field.contains(q, ignoreCase = true) }
    }
}

@Composable
internal fun rememberCaptureHealth(): Pair<Boolean, Boolean> {
    val context = LocalContext.current
    var capture by remember {
        androidx.compose.runtime.mutableStateOf(
            context.getSharedPreferences("tokito_prefs", 0).getBoolean("watch_deadlines", true)
        )
    }
    var access by remember {
        androidx.compose.runtime.mutableStateOf(
            com.teamtokito.tokito.automation.PermissionChecker.hasNotificationListenerPermission(context)
        )
    }
    androidx.lifecycle.compose.LifecycleResumeEffect(context) {
        capture = context.getSharedPreferences("tokito_prefs", 0).getBoolean("watch_deadlines", true)
        access = com.teamtokito.tokito.automation.PermissionChecker.hasNotificationListenerPermission(context)
        onPauseOrDispose { }
    }
    return capture to access
}

@Composable
internal fun rememberSourceAppNames(events: List<CapturedEvent>): Map<Int, String> {
    val context = LocalContext.current
    val initial = remember(events) {
        buildMap {
            events.forEach { e ->
                cachedAppLabel(e.sourceApp)?.let { put(e.id, it) }
            }
        }
    }
    val resolved by androidx.compose.runtime.produceState(initial, events) {
        val uncached = events.any { cachedAppLabel(it.sourceApp) == null }
        if (!uncached) {
            value = initial
            return@produceState
        }
        value = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
            val names = events.map { it.sourceApp }.distinct().associateWith { appLabel(context, it) }
            events.associate { it.id to names.getValue(it.sourceApp) }
        }
    }
    return resolved
}
