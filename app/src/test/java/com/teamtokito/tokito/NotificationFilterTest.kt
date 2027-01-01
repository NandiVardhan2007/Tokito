package com.teamtokito.tokito

import com.teamtokito.tokito.services.NotificationFilter
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class NotificationFilterTest {

    @Test
    fun testKeywords() {
        // English
        assertTrue(NotificationFilter.shouldProcess("Don't forget to submit the assignment."))
        assertTrue(NotificationFilter.shouldProcess("The due date is near."))
        assertTrue(NotificationFilter.shouldProcess("Reminder: pay the fee."))
        
        // Hindi
        assertTrue(NotificationFilter.shouldProcess("kal meeting hai"))
        assertTrue(NotificationFilter.shouldProcess("aaj bhej dena"))
        
        // Telugu
        assertTrue(NotificationFilter.shouldProcess("repu class unda?"))
        assertTrue(NotificationFilter.shouldProcess("ivala fee kattu"))
    }

    @Test
    fun testTimePatterns() {
        assertTrue(NotificationFilter.shouldProcess("Let's talk at 10am."))
        assertTrue(NotificationFilter.shouldProcess("Flight is at 14:00."))
        assertTrue(NotificationFilter.shouldProcess("Call me around 2:30 PM"))
    }

    @Test
    fun testDatePatterns() {
        assertTrue(NotificationFilter.shouldProcess("Party on Oct 23"))
        assertTrue(NotificationFilter.shouldProcess("See you on Monday"))
        assertTrue(NotificationFilter.shouldProcess("Deadline is 12/05/2026"))
    }

    @Test
    fun testNegativeCases() {
        assertFalse(NotificationFilter.shouldProcess("hey what's up?"))
        assertFalse(NotificationFilter.shouldProcess("lol that is so funny"))
        assertFalse(NotificationFilter.shouldProcess("how are you doing?"))
        assertFalse(NotificationFilter.shouldProcess("call me later")) // 'later' isn't in keywords right now
        assertFalse(NotificationFilter.shouldProcess("")) // empty string
    }

    @Test
    fun hindiAndTeluguInTheirOwnScripts() {
        listOf("कल सुबह 10 बजे ऑफिस में मीटिंग है", "शुक्रवार को बच्चों की फीस भरनी है", "रिपोर्ट भेज देना", "రేపటిలోగా అద్దె పంపించు", "శుక్రవారం లోపు కాలేజీ ఫీజు కట్టాలి", "అమ్మకి రాత్రి ఫోన్ చెయ్యి", "ghar aate waqt doodh le aana", "repu 11 gantalaki doctor")
            .forEach { assertTrue(it, NotificationFilter.shouldProcess(it)) }
        listOf("मैं घर पहुँच गया हूँ", "कला बहुत अच्छी है", "నేను ఇంటికి చేరుకున్నాను", "పుట్టినరోజు శుభాకాంక్షలు", "nenu intiki vachesanu")
            .forEach { assertFalse(it, NotificationFilter.shouldProcess(it)) }
    }
}
