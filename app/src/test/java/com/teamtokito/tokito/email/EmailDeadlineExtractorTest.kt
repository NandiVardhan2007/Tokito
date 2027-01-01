package com.teamtokito.tokito.email

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.ZoneId

class EmailDeadlineExtractorTest {

    @Test
    fun parsesRelativeDeadlines() {
        val now = 1_700_000_000_000L
        val in2Hours = EmailDeadlineExtractor.parseDeadlineTriggerTime("in 2 hours", now)
        assertNotNull(in2Hours)
        assertTrue(in2Hours!! == now + 2 * 3_600_000L)
    }

    @Test
    fun parsesTomorrowWithTime() {
        val now = System.currentTimeMillis()
        val tomorrow = EmailDeadlineExtractor.parseDeadlineTriggerTime("tomorrow 10am", now)
        assertNotNull(tomorrow)
        assertTrue(tomorrow!! > now)
    }

    @Test
    fun parsesFutureIsoDate() {
        val now = System.currentTimeMillis()
        val futureDate = LocalDate.now(ZoneId.systemDefault()).plusDays(5).toString()
        val parsed = EmailDeadlineExtractor.parseDeadlineTriggerTime(futureDate, now)
        assertNotNull(parsed)
        assertTrue(parsed!! > now)
    }

    @Test
    fun weekdayMeansThatDayNotTheNextSuchHour() {
        val zone = ZoneId.systemDefault()
        val wednesdayNoon = LocalDate.of(2026, 12, 30).atTime(12, 0).atZone(zone)
        fun read(text: String) = java.time.Instant.ofEpochMilli(EmailDeadlineExtractor.parseDeadlineTriggerTime(text, wednesdayNoon.toInstant().toEpochMilli())!!).atZone(zone).toLocalDateTime().toString()
        assertEquals("2027-01-01T11:00", read("Friday 11 AM"))
        assertEquals("2027-01-04T09:00", read("Monday"))
        assertEquals("2026-12-30T17:00", read("Wednesday 5 PM"))
        assertEquals("2027-01-06T10:00", read("wednesday 10am"))
    }

    @Test
    fun returnsNullForBlankOrPastDate() {
        val now = System.currentTimeMillis()
        assertNull(EmailDeadlineExtractor.parseDeadlineTriggerTime("", now))
        assertNull(EmailDeadlineExtractor.parseDeadlineTriggerTime("2020-01-01", now))
    }
}
