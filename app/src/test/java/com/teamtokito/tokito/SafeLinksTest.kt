package com.teamtokito.tokito

import com.teamtokito.tokito.security.LinkScanner
import com.teamtokito.tokito.security.ThreatHostList
import org.junit.Assert.assertEquals
import org.junit.Test
import java.io.File

/** Ordinary links must pass the rules and the phishing list. VerdictDeviceTest checks the link model, which needs a phone. */
class SafeLinksTest {
    private val safe = """
        https://www.thehindu.com/news/cities/Hyderabad/article69012345.ece
        https://timesofindia.indiatimes.com/city/hyderabad/metro-phase-2/articleshow/116712345.cms
        https://stackoverflow.com/questions/11227809/why-is-processing-a-sorted-array-faster
        https://www.swiggy.com/restaurants/paradise-biryani-secunderabad-12345
        https://www.zomato.com/hyderabad/bawarchi-rtc-x-roads/order
        https://unstop.com/hackathons/iqoo-techquest-1234567
        https://jntuh.ac.in/
        https://www.jiomart.com/p/groceries/aashirvaad-atta-5kg/490000041
        https://www.bbc.com/news/articles/c4gzl6yk0e5o
        https://www.nptel.ac.in/courses/106105166
        https://developer.android.com/reference/android/net/Uri
        https://drive.google.com/file/d/1A2b3C4d5E6f/view?usp=sharing
        https://www.bookmyshow.com/explore/home/hyderabad
        https://medium.com/@someone/my-first-app-3f2a9c1b7e44
        https://www.mygov.in/
        https://www.google.com/maps/place/Charminar/@17.3615,78.4747,17z
        https://youtu.be/dQw4w9WgXcQ
        https://amzn.in/d/abc123
        https://www.myntra.com/login
        https://accounts.zoho.in/signin
        https://me-qr.com/a1B2c3
        https://www.iqoo.com/in/products/iqoo13
        https://chatgpt.com/
        https://www.ajio.com/shop/men
        http://www.osmania.ac.in/
    """.trim().lines().map(String::trim)

    @Test fun ordinaryLinksAreNotFlagged() {
        File("src/main/assets/security/threat-hosts.bin").inputStream().use(ThreatHostList::load)
        val flagged = safe.map(LinkScanner::scan).filter { it.level != LinkScanner.RiskLevel.SAFE }
        assertEquals(emptyList<String>(), flagged.map { "${it.url} ${it.score} ${it.reasons}" })
    }

    @Test fun popularSitesLeaveOutPlacesWhereAnyoneCanPublish() {
        val popular = File("src/main/assets/security/popular-sites.txt").readLines().toHashSet()
        assertEquals(setOf("zoho.in", "myntra.com"), popular intersect setOf("zoho.in", "myntra.com", "web.app", "blogspot.com", "weebly.com", "github.io"))
    }
}
