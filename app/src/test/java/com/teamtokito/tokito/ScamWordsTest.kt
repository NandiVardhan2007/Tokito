package com.teamtokito.tokito

import com.teamtokito.tokito.ml.HashedModel
import com.teamtokito.tokito.ml.PhishTokens
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/** Both scam models as they ship, on messages and links they were never trained on. */
class ScamWordsTest {
    companion object {
        val popular = File("src/main/assets/security/popular-sites.txt").readLines().toHashSet()
        val model = HashedModel(File("src/main/assets/models/phish/msg.bin").readBytes(), PhishTokens.MSG_BUCKETS)
        fun score(text: String) = model.score(PhishTokens.messageCounts(text, popular))
    }

    private val metrics = JSONObject(File("src/main/assets/models/phish/metrics.json").readText())
    private val fromStranger = metrics.getJSONObject("message").getDouble("threshold")
    private val fromKnown = metrics.getJSONObject("message").getDouble("threshold_known")

    @Test fun whatAppsAndCompaniesSendIsAlmostNeverFlagged() {
        val fine = File("src/androidTest/assets/app_alerts.tsv").readLines().map { it.split("\t") }.filter { it[0] == "ok" }.map { it[1] }
        val wrong = fine.filter { score(it) >= fromKnown }
        assertTrue("$wrong", wrong.size <= fine.size / 100)
    }

    @Test fun whatRidesDeliveriesAndBanksSendIsNotAScam() = assertEquals(emptyList<String>(), listOf(
        "Your rider is on the way", "Your captain Nithin is on the way. Share OTP 4821 to start the ride", "Your PIN for this trip is 4410. Tell it to your driver to start",
        "Missed call from +91 98480 12345", "You have 2+ likes", "nithin.k liked your story", "Taylor Swift", "482913 is your WhatsApp login code", "Flat \u20b9125 OFF on your next order!",
        "\u2764\ufe0f", ""
    ).filter { score(it) >= fromKnown })

    @Test fun everydayChatIsFineEvenFromAStranger() = assertEquals(emptyList<String>(), listOf(
        "Are you coming to college tomorrow?", "call me when you are free", "bro where are you", "Happy birthday!", "reached home", "\u0915\u0932 \u092e\u093f\u0932\u0924\u0947 \u0939\u0948\u0902", "\u0c2b\u0c4b\u0c1f\u0c4b \u0c2a\u0c02\u0c2a\u0c41"
    ).filter { score(it) >= fromStranger })

    @Test fun commonIndianScamsFromAStrangerAreCaught() = assertEquals(emptyList<String>(), listOf(
        "Dear customer your SBI YONO account will be blocked today. Please update your PAN card http://sbi-yono-kyc.xyz/pan", "Dear HDFC user your net banking will be suspended today, click the link and update your KYC hdfc-kyc.top/u",
        "Dear consumer your electricity power will be disconnected tonight at 9.30 pm because your previous month bill was not updated. Please contact our officer 8987654321",
        "Congratulations! Your number won Rs 25,00,000 in the KBC lottery. WhatsApp 7098765432 to claim"
    ).filter { score(it) < fromStranger })

    @Test fun honestPagesOnFreeHostingAreNotPhishing() {
        val links = HashedModel(File("src/main/assets/models/phish/url.bin").readBytes(), PhishTokens.URL_BUCKETS)
        val limit = metrics.getJSONObject("url").getDouble("threshold")
        fun flagged(u: String) = links.score(PhishTokens.urlCounts(u)) >= limit
        assertEquals(emptyList<String>(), listOf("https://nithinportfolio.vercel.app", "https://kiran-dev.github.io/todo-app/", "https://college-fest-2027.netlify.app/events", "https://bit.ly/3kluDkv").filter(::flagged))
        assertEquals(emptyList<String>(), listOf("https://secure-icici-login.web.app/", "http://sbi-kyc-update.in/login").filterNot(::flagged))
    }
}
