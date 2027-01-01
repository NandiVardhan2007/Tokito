package com.teamtokito.tokito.security

import android.content.Context
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * One verdict for a link, decided entirely on the phone: no network request is made for any link, so
 * checking works in airplane mode and nothing about what you open leaves the device. The verdict comes from
 * [LinkScanner] (address, domain and scam-pattern checks) and [ThreatHostList] (known phishing hosts).
 */
object LinkChecker {

    /** The most popular sites with no known phishing on them (built by ml/popular_sites.py from the Tranco list). */
    @Volatile private var popularSites: Set<String>? = null

    private fun isPopular(context: Context, domain: String): Boolean {
        val sites = popularSites ?: runCatching {
            context.assets.open("security/popular-sites.txt").bufferedReader().useLines { it.toHashSet() }
        }.getOrDefault(emptySet()).also { popularSites = it }
        return domain in sites
    }

    data class Verdict(
        val url: String,
        val host: String,
        val level: LinkScanner.RiskLevel,
        val localScore: Int,
        val reasons: List<String>
    )

    suspend fun check(context: Context, url: String): Verdict = verdict(context, url).also {
        if (it.level != LinkScanner.RiskLevel.SAFE) com.teamtokito.tokito.sync.ThreatSync.noteSeen(context, it.host, it.level == LinkScanner.RiskLevel.DANGER)
    }

    private suspend fun verdict(context: Context, url: String): Verdict {
        withContext(Dispatchers.IO) { ThreatHostList.ensureLoaded(context) }
        val v = LinkScanner.scan(url)
        if (com.teamtokito.tokito.sync.ThreatSync.isBlocked(context, v.host) || com.teamtokito.tokito.trace.Trace.isBlocked(context, url)) {
            return Verdict(v.url, v.host, LinkScanner.RiskLevel.DANGER, 100,
                listOf(context.getString(com.teamtokito.tokito.R.string.lg_on_blocklist)) + v.reasons.map(ReasonText::localize))
        }
        // The trained URL model can raise a clean-looking link to CAUTION, never to DANGER on its own. It does not
        // judge known sites: a shared Drive or Maps link looks as random as a phishing one.
        val domain = LinkScanner.registrableDomain(v.host)
        if (v.level == LinkScanner.RiskLevel.SAFE && domain !in LinkScanner.trustedDomains && !withContext(Dispatchers.IO) { isPopular(context, domain) }) {
            val model = com.teamtokito.tokito.ml.PhishModel.get(context)
            val p = model?.urlScore(url) ?: 0f
            if (model != null && p >= model.urlThreshold) {
                return Verdict(v.url, v.host, LinkScanner.RiskLevel.CAUTION, (p * 100).toInt(),
                    listOf(context.getString(com.teamtokito.tokito.R.string.lg_model_flag, (p * 100).toInt())))
            }
        }
        return Verdict(v.url, v.host, v.level, v.score, v.reasons.map(ReasonText::localize))
    }
}
