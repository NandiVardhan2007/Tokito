package com.teamtokito.tokito.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.teamtokito.tokito.R
import com.teamtokito.tokito.db.AppDatabase
import com.teamtokito.tokito.ui.components.AppleSymbols
import com.teamtokito.tokito.ui.components.BarIconButton
import com.teamtokito.tokito.ui.components.InsetRow
import com.teamtokito.tokito.ui.components.LargeTitleScaffold
import com.teamtokito.tokito.ui.components.PastelCard
import com.teamtokito.tokito.ui.components.Space
import com.teamtokito.tokito.ui.components.insetSection
import com.teamtokito.tokito.ui.theme.Ink
import com.teamtokito.tokito.ui.theme.Pastel
import com.teamtokito.tokito.ui.theme.Tokito
import java.time.DayOfWeek
import java.time.Instant
import java.time.LocalDate
import java.time.YearMonth
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle
import java.time.format.TextStyle
import java.time.temporal.WeekFields
import java.util.Locale

/** The weeks a month needs, starting on [first]; the days around it belong to the neighbouring months. */
internal fun monthDays(month: YearMonth, first: DayOfWeek): List<LocalDate> {
    val start = month.atDay(1).let { it.minusDays(((it.dayOfWeek.value - first.value + 7) % 7).toLong()) }
    val weeks = (java.time.temporal.ChronoUnit.DAYS.between(start, month.atEndOfMonth()).toInt() + 7) / 7
    return List(weeks * 7) { start.plusDays(it.toLong()) }
}

/** The reminders Tokito set, on a month calendar; tapping a day lists that day's. */
@Composable
fun RemindersScreen(onBack: () -> Unit) {
    val context = LocalContext.current
    val zone = remember { ZoneId.systemDefault() }
    val locale = Locale.getDefault()
    var day by rememberSaveable { mutableStateOf(LocalDate.now()) }
    val month = YearMonth.from(day)
    val days = remember(month, locale) { monthDays(month, WeekFields.of(locale).firstDayOfWeek) }
    val reminders by remember(month) {
        fun at(d: LocalDate) = d.atStartOfDay(zone).toInstant().toEpochMilli()
        AppDatabase.getDatabase(context).reminderDao().observeBetween(at(days.first()), at(days.last().plusDays(1)))
    }.collectAsStateWithLifecycle(initialValue = emptyList())
    val byDay = remember(reminders) { reminders.groupBy { Instant.ofEpochMilli(it.time).atZone(zone).toLocalDate() } }
    val time = remember(locale) { DateTimeFormatter.ofLocalizedTime(FormatStyle.SHORT).withLocale(locale) }
    fun goTo(m: YearMonth) { day = if (m == YearMonth.now()) LocalDate.now() else m.atDay(1) }

    LargeTitleScaffold(title = stringResource(R.string.cal_title), onBack = onBack) {
        item(key = "month") {
            Row(Modifier.fillMaxWidth().padding(start = Space.gutter, end = Space.s), verticalAlignment = Alignment.CenterVertically) {
                Text(
                    month.format(DateTimeFormatter.ofPattern("LLLL yyyy", locale)),
                    style = MaterialTheme.typography.headlineSmall, color = Tokito.colors.textHigh, modifier = Modifier.weight(1f)
                )
                BarIconButton(AppleSymbols.ChevronLeft, stringResource(R.string.cal_prev), { goTo(month.minusMonths(1)) })
                BarIconButton(AppleSymbols.ChevronRight, stringResource(R.string.cal_next), { goTo(month.plusMonths(1)) }, Modifier.padding(start = Space.xs))
            }
        }
        item(key = "days") {
            Column(Modifier.fillMaxWidth().padding(horizontal = Space.m, vertical = Space.m), horizontalAlignment = Alignment.CenterHorizontally) {
                Row(Modifier.widthIn(max = 480.dp)) {
                    days.take(7).forEach {
                        Text(
                            it.dayOfWeek.getDisplayName(TextStyle.SHORT, locale), style = MaterialTheme.typography.labelSmall,
                            color = Tokito.colors.textMid, textAlign = TextAlign.Center, maxLines = 1, modifier = Modifier.weight(1f).padding(bottom = Space.xs)
                        )
                    }
                }
                days.chunked(7).forEach { week ->
                    Row(Modifier.widthIn(max = 480.dp)) {
                        week.forEach { d -> DayCell(d, d == day, YearMonth.from(d) == month, d in byDay, Modifier.weight(1f)) { day = d } }
                    }
                }
            }
        }
        val today = byDay[day].orEmpty()
        today.firstOrNull()?.let { next ->
            item(key = "first") {
                PastelCard(
                    title = next.title, tone = Pastel.Lavender, icon = AppleSymbols.Alarm,
                    chip = Instant.ofEpochMilli(next.time).atZone(zone).format(time), modifier = Modifier.padding(horizontal = Space.gutter)
                )
            }
        }
        insetSection(key = "day") {
            if (today.isEmpty()) row("none") { InsetRow(title = stringResource(R.string.cal_none), icon = AppleSymbols.Calendar, iconTint = Tokito.colors.textMid) }
            today.drop(1).forEach { r ->
                row(r.taskId) { InsetRow(title = r.title, icon = AppleSymbols.Alarm, value = Instant.ofEpochMilli(r.time).atZone(zone).format(time)) }
            }
        }
    }
}

@Composable
private fun DayCell(date: LocalDate, chosen: Boolean, inMonth: Boolean, marked: Boolean, modifier: Modifier, onClick: () -> Unit) {
    val colors = Tokito.colors
    val spoken = date.format(DateTimeFormatter.ofLocalizedDate(FormatStyle.FULL))
    Box(
        modifier = modifier
            .aspectRatio(1f)
            .padding(3.dp)
            .clip(CircleShape)
            .background(if (chosen) Pastel.Lavender.base else Color.Transparent)
            .then(if (marked && !chosen) Modifier.border(1.5.dp, colors.accent, CircleShape) else Modifier)
            .clickable(role = Role.Button, onClick = onClick)
            .semantics { contentDescription = spoken; selected = chosen },
        contentAlignment = Alignment.Center
    ) {
        Text(
            date.dayOfMonth.toString(), style = MaterialTheme.typography.titleSmall, maxLines = 1, softWrap = false,
            color = if (chosen) Ink else if (inMonth) colors.textHigh else colors.textLow
        )
    }
}
