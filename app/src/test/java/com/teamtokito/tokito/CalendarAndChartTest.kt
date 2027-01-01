package com.teamtokito.tokito

import com.teamtokito.tokito.ui.screens.alertsPerDay
import com.teamtokito.tokito.ui.screens.monthDays
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.YearMonth
import java.time.ZoneId

class CalendarAndChartTest {
    @Test
    fun everyMonthIsWholeWeeksFromTheRightDay() {
        for (first in listOf(DayOfWeek.SUNDAY, DayOfWeek.MONDAY, DayOfWeek.SATURDAY)) for (m in 1..12) for (year in listOf(2027, 2028)) {
            val month = YearMonth.of(year, m)
            val days = monthDays(month, first)
            assertEquals(0, days.size % 7)
            assertEquals(first, days.first().dayOfWeek)
            assertTrue((1..month.lengthOfMonth()).all { month.atDay(it) in days })
            assertTrue("no empty week", YearMonth.from(days[6]) == month && YearMonth.from(days[days.size - 7]) == month)
        }
    }

    @Test
    fun alertsAreCountedOnTheirLocalDay() {
        val zone = ZoneId.of("Asia/Kolkata")
        val today = LocalDate.of(2027, 1, 1)
        fun at(d: LocalDate, h: Int) = d.atTime(h, 30).atZone(zone).toInstant().toEpochMilli()
        val counts = alertsPerDay(listOf(at(today, 0), at(today, 23), at(today.minusDays(7), 5), at(today.minusDays(8), 5)), today, zone)
        assertEquals(listOf(1, 0, 0, 0, 0, 0, 0, 2), counts)
    }
}
