package com.teamtokito.tokito.ui.screens

import android.content.Intent
import androidx.compose.runtime.Composable
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.platform.LocalContext
import com.teamtokito.tokito.R
import com.teamtokito.tokito.ml.PhishModel
import com.teamtokito.tokito.security.Permission
import com.teamtokito.tokito.security.Rbac
import com.teamtokito.tokito.security.ThreatReview
import com.teamtokito.tokito.ui.components.AppleSymbols
import com.teamtokito.tokito.ui.components.InsetRow
import com.teamtokito.tokito.ui.components.LargeTitleScaffold
import com.teamtokito.tokito.ui.components.LargeTitleSubtitle
import com.teamtokito.tokito.ui.components.LinkButton
import com.teamtokito.tokito.ui.components.insetSection
import com.teamtokito.tokito.ui.components.Space
import com.teamtokito.tokito.ui.components.SquishSwitch
import com.teamtokito.tokito.ui.theme.Pastel
import com.teamtokito.tokito.ui.theme.Tokito
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.text.DateFormat
import java.util.Date
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue

/** The scam models' measured results and speed on this phone, and the false-positive review with trusted senders. */
@Composable
fun ProtectionScreen(onBack: () -> Unit) {
    val context = LocalContext.current
    val colors = Tokito.colors
    val scope = rememberCoroutineScope()
    var tick by remember { mutableIntStateOf(0) }
    var speed by remember { mutableStateOf<Pair<Double, Double>?>(null) }
    var running by remember { mutableStateOf(false) }
    val model = remember { PhishModel.get(context) }
    val flags = remember(tick) { ThreatReview.flags(context) }
    val trusted = remember(tick) { ThreatReview.trusted(context) }
    val blocked = remember(tick) { ThreatReview.blocked(context) }
    val saved = remember(tick) { if (Rbac.can(context, Permission.ViewPersonalData)) ThreatReview.saved(context) else emptyList() }
    val saves = remember(tick) { ThreatReview.saves(context) }
    val canTrust = Rbac.can(context, Permission.ManageBlocklist)
    fun pct(x: Double) = "%.1f%%".format(x * 100)
    fun assetKb(path: String, fallback: Double): Double =
        runCatching { context.assets.openFd(path).use { it.declaredLength / 1024.0 } }.getOrDefault(fallback)

    LargeTitleScaffold(
        title = context.getString(R.string.pr_title),
        subtitle = { LargeTitleSubtitle(context.getString(R.string.pr_sub)) },
        onBack = onBack
    ) {
        item(key = "week") { AlertsChart(alertsPerDay(flags.map { it.ts }, LocalDate.now(), ZoneId.systemDefault())) }
        if (model != null) {
            for ((key, label) in listOf("url" to R.string.pr_url, "message" to R.string.pr_msg)) {
                val m = model.metrics.getJSONObject(key)
                val trainedDate = m.optString("trained").ifBlank { model.metrics.optString("trained") }
                val bySource = m.optJSONObject("by_source")
                val sizeKb = assetKb(
                    if (key == "url") "models/phish/url.tflite" else "models/phish/msg.bin",
                    m.getDouble("model_kb")
                )
                val footer = if (key == "url") {
                    buildString {
                        append(context.getString(R.string.pr_data_url))
                        if (trainedDate.isNotBlank()) append(" · ").append(context.getString(R.string.pr_trained, trainedDate))
                    }
                } else {
                    buildString {
                        append(context.getString(R.string.pr_data_msg))
                        val india = bySource?.optJSONObject("real_india")
                        val written = bySource?.optJSONObject("written_india")
                        if (india != null && written != null) {
                            val scams = india.getInt("scams")
                            append("\n")
                            append(context.getString(R.string.pr_source_breakdown, Math.round(india.getDouble("recall") * scams).toInt(), scams,
                                pct(india.getDouble("false_positive_rate")), pct(written.getDouble("recall"))))
                            append(" ").append(context.getString(R.string.pr_model_caveat))
                        }
                        if (trainedDate.isNotBlank()) append(" · ").append(context.getString(R.string.pr_trained, trainedDate))
                    }
                }
                insetSection("m-$key", header = context.getString(label), footer = footer) {
                    row("acc") { InsetRow(title = context.getString(R.string.pr_accuracy), subtitle = context.getString(R.string.pr_heldout, m.getInt("test_size")), value = pct(m.getDouble("accuracy")), icon = AppleSymbols.CheckCircle, iconTint = colors.success) }
                    row("prec") { InsetRow(title = context.getString(R.string.pr_precision), value = pct(m.getDouble("precision"))) }
                    row("rec") { InsetRow(title = context.getString(R.string.pr_recall), value = pct(m.getDouble("recall"))) }
                    row("fpr") { InsetRow(title = context.getString(R.string.pr_fpr), value = pct(m.getDouble("false_positive_rate"))) }
                    row("size") { InsetRow(title = context.getString(R.string.pr_size), value = "%.0f KB".format(sizeKb)) }
                }
            }
            insetSection("speed", header = context.getString(R.string.pr_speed_h), footer = context.getString(R.string.pr_speed_f)) {
                speed?.let { (u, mm) ->
                    row("us") { InsetRow(title = context.getString(R.string.pr_url), value = "%.3f ms".format(u), icon = AppleSymbols.Bolt) }
                    row("ms") { InsetRow(title = context.getString(R.string.pr_msg), value = "%.3f ms".format(mm), icon = AppleSymbols.Bolt) }
                }
                row("run") {
                    InsetRow(
                        title = context.getString(if (running) R.string.pr_running else R.string.pr_run), icon = AppleSymbols.ArrowCounterClockwise, enabled = !running,
                        onClick = { running = true; scope.launch { speed = withContext(Dispatchers.Default) { model.benchmark() }; running = false } }
                    )
                }
            }
        } else {
            insetSection("nomodel") { row("x") { InsetRow(title = context.getString(R.string.pr_no_model)) } }
        }

        insetSection("review", header = context.getString(R.string.pr_review_h), footer = context.getString(R.string.pr_review_f)) {
            if (flags.isEmpty()) row("none") { InsetRow(title = context.getString(R.string.ds_history_none)) }
            flags.take(30).forEachIndexed { i, f ->
                row("f$i-${f.ts}") {
                    InsetRow(
                        title = f.sender,
                        subtitle = "${context.getString(if (f.kind == "link") R.string.pr_kind_link else R.string.pr_kind_msg)} · ${f.score}% · ${DateFormat.getDateTimeInstance(DateFormat.SHORT, DateFormat.SHORT).format(Date(f.ts))}",
                        icon = AppleSymbols.ShieldAlert, iconTint = colors.warning,
                        trailing = {
                            if (canTrust) LinkButton(text = context.getString(R.string.pr_trust), onClick = { ThreatReview.trust(context, f.senderKey); tick++ })
                        }
                    )
                }
            }
        }
        insetSection("trusted", header = context.getString(R.string.pr_trusted_h)) {
            if (trusted.isEmpty()) row("none") { InsetRow(title = context.getString(R.string.ds_history_none)) }
            trusted.forEach { key ->
                row("t-$key") {
                    InsetRow(
                        title = key.substringAfter('|').ifBlank { key.substringBefore('|') },
                        subtitle = key.substringBefore('|'),
                        icon = AppleSymbols.CheckCircle, iconTint = colors.success,
                        trailing = { if (canTrust) LinkButton(text = context.getString(R.string.pr_untrust), onClick = { ThreatReview.untrust(context, key); tick++ }) }
                    )
                }
            }
        }
        insetSection("blocked", header = context.getString(R.string.pr_blocked_h), footer = context.getString(R.string.pr_blocked_f)) {
            if (blocked.isEmpty()) row("none") { InsetRow(title = context.getString(R.string.ds_history_none)) }
            blocked.forEach { key ->
                row("b-$key") {
                    InsetRow(
                        title = key.substringAfter('|').ifBlank { key.substringBefore('|') },
                        subtitle = key.substringBefore('|'),
                        icon = AppleSymbols.ShieldAlert, iconTint = colors.warning,
                        trailing = { if (canTrust) LinkButton(text = context.getString(R.string.dns_unblock), onClick = { ThreatReview.unblockSender(context, key); tick++ }) }
                    )
                }
            }
        }
        insetSection("saved", header = context.getString(R.string.pr_saved_h), footer = context.getString(R.string.pr_saved_f)) {
            row("switch") {
                InsetRow(title = context.getString(R.string.pr_saved_on), trailing = {
                    SquishSwitch(checked = saves, enabled = canTrust, onCheckedChange = { ThreatReview.setSaves(context, it); tick++ })
                })
            }
            saved.forEach { text ->
                row("s-$text") {
                    InsetRow(title = text, trailing = { LinkButton(text = context.getString(R.string.c_delete), onClick = { ThreatReview.deleteSaved(context, text); tick++ }) })
                }
            }
            if (saved.isNotEmpty()) row("share") {
                InsetRow(title = context.getString(R.string.pr_saved_share, saved.size), icon = AppleSymbols.Paperplane, onClick = {
                    // The lines of ml's test list: "ok", a tab, the message.
                    val send = Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, saved.joinToString("\n") { "ok\t$it" })
                    context.startActivity(Intent.createChooser(send, null))
                })
            }
        }
    }
}

/** How many of [times] fall on each of the last [days] days, oldest first. */
internal fun alertsPerDay(times: List<Long>, today: LocalDate, zone: ZoneId, days: Int = 8): List<Int> {
    val counts = times.groupingBy { Instant.ofEpochMilli(it).atZone(zone).toLocalDate() }.eachCount()
    return List(days) { counts[today.minusDays((days - 1 - it).toLong())] ?: 0 }
}

/** The total in large figures over one step per day; a taller step is a day with more alerts. */
@Composable
private fun AlertsChart(perDay: List<Int>) {
    val colors = Tokito.colors
    val tone = if (colors.isDark) Pastel.Pink.base else colors.accent
    Column(Modifier.padding(horizontal = Space.gutter, vertical = Space.m)) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Space.m)) {
            Text(perDay.sum().toString(), style = MaterialTheme.typography.displayMedium, color = colors.textHigh)
            Text(stringResource(R.string.pr_week), style = MaterialTheme.typography.bodyMedium, color = colors.textMid, modifier = Modifier.weight(1f))
        }
        Canvas(Modifier.fillMaxWidth().height(120.dp).padding(top = Space.m)) {
            val w = size.width / perDay.size
            val most = perDay.max().coerceAtLeast(1)
            perDay.forEachIndexed { i, n ->
                val top = size.height * (0.85f - 0.8f * n / most)
                drawRect(Brush.verticalGradient(listOf(tone.copy(alpha = 0.35f), Color.Transparent), top, size.height), Offset(i * w, top), Size(w - 1.dp.toPx(), size.height - top))
                drawLine(tone, Offset(i * w, top), Offset((i + 1) * w - 1.dp.toPx(), top), 2.dp.toPx())
            }
        }
    }
}
