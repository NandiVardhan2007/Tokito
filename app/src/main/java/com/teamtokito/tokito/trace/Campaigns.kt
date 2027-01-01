package com.teamtokito.tokito.trace

import com.teamtokito.tokito.security.LinkScanner

/** Something a scammer has to reuse: where the victim is told to call, click or pay. */
enum class LinkKind { PHONE, SITE, UPI }

data class Indicator(val kind: LinkKind, val value: String) {
    override fun toString() = "$kind|$value"

    companion object {
        fun parse(s: String): Indicator? {
            val kind = LinkKind.entries.firstOrNull { it.name == s.substringBefore('|') } ?: return null
            return Indicator(kind, s.substringAfter('|', "").ifEmpty { return null })
        }
    }
}

/** Finds phone numbers, sites and UPI IDs in a message, in one normal form so different spellings match. */
object TraceExtractor {
    private val PHONE = Regex("""(?<![\d.])(?:\+91[\s-]?|91[\s-]|wa\.me/\+?91|phone=(?:\+|%2b)?91|0)?([6-9](?:[\s-]?\d){9})(?!\d)""")
    private val TOLL_FREE = Regex("""(?<![\d.])(1[89]00(?:[\s-]?\d){6,7})(?!\d)""")
    private val UPI = Regex("""(?<![\w.@-])([a-z0-9][\w.-]+@[a-z][a-z0-9]+)(?![\w@-]|\.\w)""")
    // Bare addresses need a known ending, or "today.Call" in a badly spaced SMS would count as a site.
    private val BARE_SITE = Regex(
        """(?<![\w@./-])(?:[a-zA-Z0-9](?:[a-zA-Z0-9-]*[a-zA-Z0-9])?\.)+(?:com|in|co|org|net|info|xyz|top|online|site|shop|club|live|app|link|click|icu|vip|ly|gl|gd|cc|tk|ml|ga|cf|gq|buzz|store|web|dev|io|biz|example)(?![\w@-]|\.\w)(?:[/?][^\s<>"')\]]*)?"""
    )

    /** Every link in [text], including ones typed without http://. */
    fun links(text: String): List<String> {
        val full = LinkScanner.extractUrls(text)
        val bare = BARE_SITE.findAll(text).map { "https://" + it.value.trimEnd('.', ',', ';', '!', '?') }
        return (full + bare).distinct()
    }

    fun indicators(text: String): Set<Indicator> {
        // Hindi and Telugu digits become 0-9.
        val plain = text.map { if (it.isDigit()) '0' + Character.digit(it, 10) else it }.joinToString("").replace("%40", "@")
        val lower = plain.lowercase()
        val out = LinkedHashSet<Indicator>()
        val links = links(plain)
        links.mapNotNull(::site).forEach { out += Indicator(LinkKind.SITE, it) }
        // Digits inside an ordinary link are ids, not phone numbers; WhatsApp links do carry the number.
        val spoken = links.filterNot { "wa.me" in it.lowercase() || "phone=" in it.lowercase() }
            .fold(lower) { t, l -> t.replace(l.lowercase().removePrefix("https://"), " ") }
        (PHONE.findAll(spoken) + TOLL_FREE.findAll(spoken)).forEach { m -> out += Indicator(LinkKind.PHONE, m.groupValues[1].filter(Char::isDigit)) }
        UPI.findAll(lower).forEach { out += Indicator(LinkKind.UPI, it.groupValues[1]) }
        return out
    }

    /** What identifies the site's owner, or null for a well-known site that anyone may mention. */
    private fun site(url: String): String? {
        val rest = url.substringAfter("://")
        val host = LinkScanner.normalizeHost(rest.takeWhile { it !in "/?#" }.substringAfterLast('@').substringBefore(':'))
        if (host.isBlank() || host == "wa.me") return null
        val domain = LinkScanner.registrableDomain(host)
        // On a shared host only the page belongs to the scammer: bit.ly/a and bit.ly/b are unrelated.
        if (host in LinkScanner.shortenerDomains || host in LinkScanner.userContentHosts) {
            val path = rest.substringAfter('/', "").takeWhile { it !in "?#" }.trimEnd('/')
            return if (path.isEmpty()) null else "$host/$path"
        }
        if (domain in LinkScanner.freeHostingDomains) return host
        return if (host in LinkScanner.trustedDomains || domain in LinkScanner.trustedDomains) null else domain
    }
}

/** One message, link or QR code as the graph remembers it: never its text. */
data class Sighting(val id: Long, val seenAt: Long, val source: String, val score: Float, val flagged: Boolean, val indicators: Set<Indicator>)

data class Campaign(val sightings: List<Sighting>, val evidence: Map<Indicator, Int>, val indicators: Set<Indicator>) {
    val firstSeen get() = sightings.first().seenAt
    val lastSeen get() = sightings.last().seenAt
}

/** Groups sightings that share a number, site or UPI ID. */
object CampaignGraph {
    /**
     * Only what appeared in at least one flagged sighting can link anything, so a friend's number in an
     * innocent message never pulls that message, or the friend's others, into a scam campaign.
     */
    fun campaigns(sightings: List<Sighting>, ignored: Set<Indicator> = emptySet()): List<Campaign> {
        val ids = HashMap<Indicator, Int>()
        for (s in sightings) if (s.flagged) for (i in s.indicators) if (i !in ignored) ids.getOrPut(i) { ids.size }
        val parent = IntArray(ids.size) { it }
        fun root(i: Int): Int { var r = i; while (parent[r] != r) { parent[r] = parent[parent[r]]; r = parent[r] }; return r }
        val linked = sightings.mapNotNull { s -> s.indicators.filter { it in ids }.takeIf { it.isNotEmpty() }?.let { s to it } }
        for ((_, keys) in linked) for (k in 1 until keys.size) parent[root(ids.getValue(keys[k]))] = root(ids.getValue(keys[0]))
        return linked.groupBy { (_, keys) -> root(ids.getValue(keys[0])) }.values.filter { it.size > 1 }.map { group ->
            val counts = group.flatMap { it.second }.groupingBy { it }.eachCount()
            Campaign(group.map { it.first }.sortedBy { it.seenAt }, counts.filterValues { it > 1 }, counts.keys)
        }.sortedByDescending { it.lastSeen }
    }
}
