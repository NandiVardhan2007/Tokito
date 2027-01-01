package com.teamtokito.tokito

import com.teamtokito.tokito.security.LinkScanner
import com.teamtokito.tokito.security.LinkScanner.RiskLevel
import com.teamtokito.tokito.security.ThreatHostList
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Test
import java.io.File

class InternationalLinksTest {
    private fun level(url: String) = LinkScanner.scan(url).level

    @Test fun ordinaryInternationalDomainsAreNotAWarning() {
        for (url in listOf("https://डाक.भारत/", "https://తెలుగు.com/", "https://münchen.de/rathaus", "https://пример.рф/", "https://例え.jp/"))
            assertEquals(url, RiskLevel.SAFE, level(url))
    }

    @Test fun lettersThatImitateLatinStayDangerous() {
        for (url in listOf("https://pаypal.com/", "https://аррӏе.com/", "https://gооgle.com/", "https://flípkart.com/", "https://päytm.in/", "https://xn--pypal-4ve.com/"))
            assertEquals(url, RiskLevel.DANGER, level(url))
    }

    @Test fun underscoreHostsAreCheckedLikeAnyOther() {
        ThreatHostList.load(File("src/main/assets/security/threat-hosts.bin").inputStream())
        assertNotEquals("", LinkScanner.scan("https://my_shop.example.com/").host)
        assertEquals(RiskLevel.SAFE, level("https://my_shop.example.com/"))
        assertEquals(RiskLevel.DANGER, level("https://login_sbi.paytm.evil-site.xyz/otp"))
    }
}
