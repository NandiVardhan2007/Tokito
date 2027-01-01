package com.teamtokito.tokito.ui.screens

import android.content.Context
import android.provider.Settings
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.teamtokito.tokito.R
import com.teamtokito.tokito.security.Permission
import com.teamtokito.tokito.security.Rbac
import com.teamtokito.tokito.trace.Campaign
import com.teamtokito.tokito.trace.Indicator
import com.teamtokito.tokito.trace.LinkKind
import com.teamtokito.tokito.trace.Trace
import com.teamtokito.tokito.ui.components.AppleSymbols
import com.teamtokito.tokito.ui.components.PastelCard
import com.teamtokito.tokito.ui.components.Space
import com.teamtokito.tokito.ui.theme.Pastel
import androidx.compose.foundation.layout.padding
import androidx.compose.ui.Modifier
import com.teamtokito.tokito.ui.components.InsetRow
import com.teamtokito.tokito.ui.components.LargeTitleScaffold
import com.teamtokito.tokito.ui.components.LargeTitleSubtitle
import com.teamtokito.tokito.ui.components.LinkButton
import com.teamtokito.tokito.ui.components.Messages
import com.teamtokito.tokito.ui.components.insetSection
import com.teamtokito.tokito.ui.theme.Tokito
import kotlinx.coroutines.launch
import java.text.DateFormat
import java.util.Date

private fun sourceLabel(context: Context, source: String): String = when (source) {
    Trace.QR -> context.getString(R.string.tc_src_qr)
    Trace.LINK -> context.getString(R.string.tc_src_link)
    Trace.SHARED -> context.getString(R.string.tc_src_shared)
    else -> runCatching { context.packageManager.run { getApplicationLabel(getApplicationInfo(source, 0)).toString() } }.getOrDefault(source)
}

private fun evidenceText(context: Context, indicator: Indicator, count: Int) = context.getString(
    when (indicator.kind) {
        LinkKind.PHONE -> R.string.tc_same_phone
        LinkKind.SITE -> R.string.tc_same_site
        LinkKind.UPI -> R.string.tc_same_upi
    }, count
)

/** Tokito Trace: each scam campaign with its evidence and timeline, one block action, and live numbers for this phone. */
@Composable
fun TraceScreen(onBack: () -> Unit) {
    val context = LocalContext.current
    val colors = Tokito.colors
    val scope = rememberCoroutineScope()
    val state by remember { Trace.observe(context) }.collectAsStateWithLifecycle(initialValue = null)
    var blocking by remember { mutableStateOf<Campaign?>(null) }
    var busy by remember { mutableStateOf(false) }
    var load by remember { mutableStateOf<Trace.LoadResult?>(null) }
    fun airplaneOn() = Settings.Global.getInt(context.contentResolver, Settings.Global.AIRPLANE_MODE_ON, 0) == 1
    var airplane by remember { mutableStateOf(airplaneOn()) }
    LifecycleResumeEffect(context) { airplane = airplaneOn(); onPauseOrDispose { } }
    val canBlock = Rbac.can(context, Permission.ManageBlocklist)
    val time = remember { DateFormat.getDateTimeInstance(DateFormat.MEDIUM, DateFormat.SHORT) }
    fun work(job: suspend () -> Unit) { if (!busy) { busy = true; scope.launch { try { job() } finally { busy = false } } } }

    LargeTitleScaffold(
        title = context.getString(R.string.tc_title),
        subtitle = { LargeTitleSubtitle(context.getString(R.string.tc_sub)) },
        onBack = onBack
    ) {
        val s = state ?: return@LargeTitleScaffold
        if (s.campaigns.isEmpty()) {
            insetSection("empty", footer = context.getString(R.string.tc_empty_f)) {
                row("none") { InsetRow(title = context.getString(R.string.tc_empty), icon = AppleSymbols.ShieldCheck, iconTint = colors.success) }
            }
        }
        for (c in s.campaigns) {
            val key = "c${c.sightings.first().id}"
            val blocked = c.indicators.all { it in s.blocked }
            item(key = "$key-card") {
                PastelCard(
                    title = context.getString(R.string.tc_campaign, c.sightings.size), tone = if (blocked) Pastel.Mint else Pastel.Pink,
                    icon = if (blocked) AppleSymbols.ShieldCheck else AppleSymbols.ShieldAlert, chip = time.format(Date(c.lastSeen)),
                    modifier = Modifier.padding(horizontal = Space.gutter).padding(top = Space.l)
                )
            }
            insetSection(key, footer = context.getString(R.string.tc_block_f)) {
                c.evidence.forEach { (indicator, count) ->
                    row("e$indicator") {
                        InsetRow(
                            title = indicator.value, subtitle = evidenceText(context, indicator, count),
                            icon = when (indicator.kind) { LinkKind.PHONE -> AppleSymbols.ChatBubble; LinkKind.SITE -> AppleSymbols.Globe; LinkKind.UPI -> AppleSymbols.Bolt },
                            iconTint = colors.danger
                        )
                    }
                }
                c.sightings.takeLast(20).forEach { item ->
                    row("t${item.id}") {
                        InsetRow(
                            title = sourceLabel(context, item.source),
                            subtitle = time.format(Date(item.seenAt)) + " · " +
                                if (item.flagged) context.getString(R.string.tc_flagged, (item.score * 100).toInt()) else context.getString(R.string.tc_linked_only),
                            icon = AppleSymbols.ShieldAlert, iconTint = if (item.flagged) colors.warning else colors.textMid
                        )
                    }
                }
                row("range") { InsetRow(title = context.getString(R.string.tc_first), value = time.format(Date(c.firstSeen))) }
                row("last") { InsetRow(title = context.getString(R.string.tc_last), value = time.format(Date(c.lastSeen))) }
                if (canBlock) {
                    row("block") {
                        if (blocked) InsetRow(
                            title = context.getString(R.string.tc_blocked), icon = AppleSymbols.CheckCircle, iconTint = colors.success,
                            trailing = { LinkButton(text = context.getString(R.string.ds_unblock), onClick = { work { Trace.clearRules(context, c) } }) }
                        ) else InsetRow(title = context.getString(R.string.tc_block, c.indicators.size), icon = AppleSymbols.Block, destructive = true, onClick = { blocking = c })
                    }
                    if (!blocked) row("wrong") {
                        InsetRow(title = context.getString(R.string.tc_wrong), icon = AppleSymbols.CheckCircle, onClick = {
                            work { Trace.ignore(context, c) }
                            Messages.show(context.getString(R.string.tc_wrong_done), context.getString(R.string.c_undo) to { scope.launch { Trace.clearRules(context, c) } })
                        })
                    }
                }
            }
        }

        insetSection("live", header = context.getString(R.string.tc_live), footer = context.getString(R.string.tc_live_f)) {
            row("air") { InsetRow(title = context.getString(R.string.tc_air), value = context.getString(if (airplane) R.string.c_on else R.string.c_off)) }
            load?.let { r ->
                row("median") { InsetRow(title = context.getString(R.string.tc_median), value = "%.2f ms".format(r.medianMs), icon = AppleSymbols.Bolt) }
                row("slow") { InsetRow(title = context.getString(R.string.tc_slowest), value = "%.2f ms".format(r.slowestMs)) }
                row("total") { InsetRow(title = context.getString(R.string.tc_total, r.messages), value = "%.0f ms".format(r.totalMs)) }
                row("mem") { InsetRow(title = context.getString(R.string.tc_memory), value = "${r.memoryMb} MB") }
            }
            row("run") {
                InsetRow(
                    title = context.getString(if (busy) R.string.pr_running else R.string.tc_run), icon = AppleSymbols.ArrowCounterClockwise, enabled = !busy,
                    onClick = { work { load = Trace.loadTest(context) ?: run { Messages.show(context.getString(R.string.pr_no_model)); null } } }
                )
            }
        }
    }

    blocking?.let { c ->
        AlertDialog(
            onDismissRequest = { blocking = null },
            shape = MaterialTheme.shapes.extraLarge,
            containerColor = colors.surface,
            title = { Text(context.getString(R.string.tc_block_q), style = MaterialTheme.typography.titleLarge, color = colors.textHigh) },
            text = { Text(c.indicators.joinToString("\n") { it.value } + "\n\n" + context.getString(R.string.tc_block_d), style = MaterialTheme.typography.bodyMedium, color = colors.textMid) },
            confirmButton = { LinkButton(text = context.getString(R.string.tc_block_yes), color = colors.danger, onClick = { blocking = null; work { Trace.block(context, c) } }) },
            dismissButton = { LinkButton(text = context.getString(R.string.c_cancel), onClick = { blocking = null }) }
        )
    }
}
