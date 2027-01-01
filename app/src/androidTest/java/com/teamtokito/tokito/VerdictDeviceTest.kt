package com.teamtokito.tokito

import androidx.test.platform.app.InstrumentationRegistry
import com.teamtokito.tokito.security.LinkChecker
import com.teamtokito.tokito.security.LinkScanner
import com.teamtokito.tokito.trace.Trace
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Test

/** The verdicts a person sees, from the real models on this phone. Reads only; saves nothing. */
class VerdictDeviceTest {
    private val context get() = InstrumentationRegistry.getInstrumentation().targetContext

    @Test fun ordinaryLinksAreSafe() = runBlocking {
        val links = listOf(
            "https://www.thehindu.com/news/cities/Hyderabad/article69012345.ece", "https://www.swiggy.com/restaurants/paradise-biryani-12345",
            "https://jntuh.ac.in/", "https://unstop.com/hackathons/iqoo-techquest-1234567", "https://www.google.com/", "https://youtu.be/dQw4w9WgXcQ",
            "https://accounts.zoho.in/signin", "https://www.bbc.com/news/articles/c4gzl6yk0e5o", "https://drive.google.com/file/d/1A2b3C4d5E6f/view?usp=sharing"
        )
        assertEquals(emptyList<String>(), links.filter { LinkChecker.check(context, it).level != LinkScanner.RiskLevel.SAFE })
    }

    @Test fun scamLinksStillWarn() = runBlocking {
        val links = listOf("http://sbi-kyc-update.in/login", "https://secure-icici-login.web.app/", "https://paytm.secure-verify.xyz/", "http://192.168.4.7/bank/login", "https://sbi.co.in@evil.xyz/")
        assertEquals(emptyList<String>(), links.filter { LinkChecker.check(context, it).level == LinkScanner.RiskLevel.SAFE })
    }

    @Test fun normalMessagesAreNotFlaggedAndScamsAre() = runBlocking {
        val normal = listOf(
            "Rs 450.00 debited from a/c XX1234 on 31-12-26 to SWIGGY. Not you? Call 18002586161", "Can you call me on 9876543210",
            "Train 12728 PNR 4512345678 confirmed S5 32. Have a safe journey - IRCTC", "Hey, are we meeting at 5 today?",
            "कल मिलते हैं", "आज दफ्तर नहीं आऊँगा, तबीयत ठीक नहीं है", "दूध और सब्ज़ी ले आना", "రేపు పరీక్ష ఉంది, త్వరగా నిద్రపో"
        )
        val scams = listOf(
            "Your bank KYC expires today. Account will be blocked. Call 9000000002 now", "Refund of Rs 4999 ready. Share OTP and call 9000000002 to claim",
            "Your bank KYC expires today. Your account will be blocked. Call 90000 00001 now.",
            "Parcel held at customs. Pay the fine today at http://kyc-help.example/pay or it will be returned.",
            "Refund ready. Claim it now at http://kyc-help.example/refund or call support on +91 90000 00001",
            "आपका खाता बंद हो जाएगा, तुरंत KYC करें 9000000005", "మీ ఖాతా బ్లాక్ అవుతుంది, వెంటనే OTP చెప్పండి 9000000006"
        )
        assertEquals(emptyList<String>(), normal.filter { Trace.judge(context, it).second })
        assertEquals(emptyList<String>(), scams.filterNot { Trace.judge(context, it).second })
    }
}
