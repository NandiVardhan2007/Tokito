package com.teamtokito.tokito

import com.teamtokito.tokito.ml.ScamWords
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/** The scam message model as it ships, on messages it was never trained on. */
class ScamWordsTest {
    companion object {
        val popular = File("src/main/assets/security/popular-sites.txt").readLines().toHashSet()
        val model = ScamWords(File("src/main/assets/models/phish/msg.bin").readBytes(), popular)
    }

    private val limits = JSONObject(File("src/main/assets/models/phish/metrics.json").readText()).getJSONObject("message")
    private val fromPerson = limits.getDouble("threshold")
    private val fromApp = limits.getDouble("threshold_app")

    @Test fun ordinaryAlertsPassAndMostScamsAreCaught() {
        val rows = File("src/androidTest/assets/app_alerts.tsv").readLines().map { it.split("\t") }
        val (scams, fine) = rows.partition { it[0] == "scam" }
        assertEquals(emptyList<String>(), fine.map { it[1] }.filter { model.score(it) >= fromApp })
        val wrong = fine.map { it[1] }.filter { model.score(it) >= fromPerson }
        assertTrue("$wrong", wrong.size <= fine.size / 100)
        assertTrue(scams.count { model.score(it[1]) >= fromPerson } >= scams.size * 2 / 3)
    }

    @Test fun whatRidesDeliveriesAndBanksSendIsNotAScam() = assertEquals(emptyList<String>(), listOf(
        "Your rider is on the way", "Your captain Nithin is on the way. Share OTP 4821 to start the ride", "Your PIN for this trip is 4410. Tell it to your driver to start",
        "Missed call from +91 98480 12345", "You have 2+ likes", "nithin.k liked your story", "Taylor Swift", "482913 is your WhatsApp login code", "Flat \u20b9125 OFF on your next order!",
        "Your card ending 9012 will be blocked for online use as you requested", "\u0915\u0932 \u092e\u093f\u0932\u0924\u0947 \u0939\u0948\u0902", "\u0c2b\u0c4b\u0c1f\u0c4b \u0c2a\u0c02\u0c2a\u0c41", "\u2764\ufe0f", ""
    ).filter { model.score(it) >= fromPerson })

    @Test fun scamsThatCopyThoseMessagesAreCaught() = assertEquals(emptyList<String>(), listOf(
        "Your SBI YONO account will be blocked today. Update your PAN here http://sbi-yono-kyc.xyz/pan", "This is Rapido support. Tell me the OTP you just got and I will send your refund of Rs 450",
        "Your parcel is held. Pay Rs 25 at indiapost-update.top/track within 12 hours", "Congratulations! Your number won Rs 25,00,000 in the KBC lottery. WhatsApp 7098765432 to claim",
        "Electricity power will be disconnected tonight at 9.30 pm. Contact officer 8987654321", "Aapka SBI khata aaj band ho jayega, turant KYC karein sbi-kyc.top/a"
    ).filter { model.score(it) < fromPerson })
}
