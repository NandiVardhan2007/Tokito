package com.teamtokito.tokito

import com.teamtokito.tokito.trace.CampaignGraph
import com.teamtokito.tokito.trace.Indicator
import com.teamtokito.tokito.trace.LinkKind
import com.teamtokito.tokito.trace.Sighting
import com.teamtokito.tokito.trace.Trace
import com.teamtokito.tokito.trace.TraceExtractor
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class TraceTest {
    private fun phone(v: String) = Indicator(LinkKind.PHONE, v)
    private fun site(v: String) = Indicator(LinkKind.SITE, v)
    private fun upi(v: String) = Indicator(LinkKind.UPI, v)
    private fun of(text: String) = TraceExtractor.indicators(text)
    private var next = 0L
    private fun seen(text: String, flagged: Boolean = true) = (++next).let { Sighting(it, it, "test", 1f, flagged, of(text)) }

    // ---- the three messages from the pitch

    @Test fun threeMessagesBecomeOneCampaignWithEvidence() {
        val c = CampaignGraph.campaigns(listOf(
            seen("Your bank KYC expires today. Call 90000 00001."),
            seen("Parcel held at customs. Pay the fine at kyc-help.example."),
            seen("Refund ready. Opens kyc-help.example, support on +91-9000000001.")
        )).single()
        assertEquals(3, c.sightings.size)
        assertEquals(mapOf(phone("9000000001") to 2, site("kyc-help.example") to 2), c.evidence)
        assertEquals(1L to 3L, c.firstSeen to c.lastSeen)
    }

    // ---- linking must not add false alarms

    @Test fun innocentMessagesSharingANumberAreNotACampaign() =
        assertTrue(CampaignGraph.campaigns(listOf(seen("Call me on 9000000002", false), seen("Mum: 9000000002", false))).isEmpty())

    @Test fun anInnocentMessageJoinsOnlyThroughTheScamsOwnNumber() {
        val c = CampaignGraph.campaigns(listOf(
            seen("KYC blocked, call 9000000001"),
            seen("Is 9000000001 a scam? Ask Ravi on 9000000002", false),
            seen("Ravi here, 9000000002", false)
        )).single()
        assertEquals(listOf(1L, 2L), c.sightings.map { it.id })
        assertEquals(setOf(phone("9000000001")), c.indicators) // blocking must never reach Ravi
    }

    @Test fun unrelatedScamsStayApart() =
        assertEquals(2, CampaignGraph.campaigns(listOf(seen("9000000001"), seen("9000000002"), seen("9000000001"), seen("9000000002"))).size)

    @Test fun ignoredIndicatorsStopLinking() =
        assertTrue(CampaignGraph.campaigns(listOf(seen("9000000001"), seen("9000000001")), setOf(phone("9000000001"))).isEmpty())

    @Test fun tappingOrSharingAKnownMessageIsNotASecondMessage() {
        val message = setOf(phone("9000000001"), site("kyc.xyz")); val link = setOf(site("kyc.xyz"))
        assertTrue(Trace.isSameThing(Trace.LINK, link, "sms", message))
        assertTrue(Trace.isSameThing(Trace.SHARED, message, Trace.LINK, link))
        assertFalse(Trace.isSameThing(Trace.SHARED, message, "sms", link)) // a different message about the same site
        assertFalse(Trace.isSameThing("sms", link, "sms", link)) // the same text from two senders is two messages
    }

    // ---- extraction

    @Test fun phoneSpellingsMatch() {
        for (t in listOf("9000000001", "+91 90000 00001", "91-9000000001", "09000000001", "wa.me/919000000001", "https://wa.me/919000000001?text=hi", "९००००००००१", "౯౦౦౦౦౦౦౦౦౧"))
            assertEquals(t, setOf(phone("9000000001")), of(t))
        assertEquals(setOf(phone("18001234567")), of("Call 1800-123-4567"))
    }

    @Test fun otherNumbersAreNotPhones() {
        for (t in listOf("OTP 482913", "Rs 90,000.00 debited", "Ref 412345678901234", "Order https://shop.amazon.in/9000000001"))
            assertTrue(t, of(t).none { it.kind == LinkKind.PHONE })
    }

    @Test fun sitesMatchAcrossPagesAndSubdomains() {
        for (t in listOf("http://kyc-help.xyz/a", "https://www.kyc-help.xyz", "sbi.kyc-help.xyz/login?id=9000000001", "https://sbi.co.in@kyc-help.xyz/x"))
            assertEquals(t, setOf(site("kyc-help.xyz")), of(t))
    }

    @Test fun sharedHostsLinkOnlyByPage() {
        assertEquals(setOf(site("bit.ly/3xKyc9")), of("http://bit.ly/3xKyc9"))
        assertEquals(setOf(site("sbi-help.web.app")), of("https://sbi-help.web.app/x"))
        assertTrue(of("https://bit.ly/").isEmpty())
    }

    @Test fun wellKnownSitesAndProseAreNotSites() {
        for (t in listOf("https://www.amazon.in/orders/1", "https://meet.google.com/abc", "Expires today.Call us", "Pay now.Please", "mail me a@gmail.com"))
            assertTrue(t, of(t).isEmpty())
    }

    @Test fun upiIdsAreFoundInTextAndQrCodes() {
        assertEquals(setOf(upi("refund.help@ybl")), of("Pay to Refund.Help@ybl."))
        assertEquals(setOf(upi("refund.help@ybl")), of("upi://pay?pa=refund.help%40ybl&pn=X&am=10"))
    }

    @Test fun indicatorsSurviveStorage() {
        for (i in listOf(phone("9000000001"), site("bit.ly/a|b"), upi("a.b@ybl"))) assertEquals(i, Indicator.parse(i.toString()))
        assertEquals(null, Indicator.parse("garbage"))
    }
}
