package com.teamtokito.tokito.ml

import android.content.Context
import com.teamtokito.tokito.security.LinkChecker
import com.teamtokito.tokito.security.LinkScanner
import com.teamtokito.tokito.trace.LinkKind
import com.teamtokito.tokito.trace.TraceExtractor
import org.json.JSONObject
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.util.Locale
import kotlin.math.exp
import kotlin.math.ln
import kotlin.math.sqrt

/**
 * Hashed pieces of text, identical to ml/features.py, so the models need no vocabulary file.
 * PhishTokensTest replays what Python computed to prove the two sides agree.
 */
object PhishTokens {
    const val URL_BUCKETS = 1 shl 20
    const val MSG_BUCKETS = 1 shl 18

    private val WORD = Regex("[a-z0-9\\u0900-\\u097f\\u0c00-\\u0c7f]+")
    private val DIGIT = Regex("\\p{Nd}")
    private val SCHEME = Regex("^https?://")
    /** Dates and times are left out: the scams people reported have theirs blanked, so a date would seem to prove honesty. */
    private val GAP = Regex("""(?<!\p{L})(?:today|tonight|tomorrow|yesterday|(?:mon|tues|wednes|thurs|fri|satur|sun)day|(?:jan|febr)uary|march|april|june|july|august|(?:sept|nov|dec)ember|october|jan|feb|mar|apr|may|jun|jul|aug|sep|sept|oct|nov|dec|am|pm|hours?|hrs?|minutes?|mins?|days?)(?!\p{L})""")

    fun fnv1a(bytes: ByteArray): Long {
        var h = 0x811C9DC5L
        for (b in bytes) h = ((h xor (b.toLong() and 0xFF)) * 0x01000193L) and 0xFFFFFFFFL
        return h
    }

    private fun address(url: String) = url.trim().lowercase(Locale.ROOT).replace(SCHEME, "")
    private fun grams(mark: Char, text: String, n: Int) = (0..text.length - n).map { mark + text.substring(it, it + n) }

    /** Pieces of the host and of the path, the domain itself, and the shape of the address; see features.py. */
    private fun urlTokens(url: String): List<String> {
        val s = address(url)
        val cut = s.indexOfAny(charArrayOf('/', '?', '#')).let { if (it < 0) s.length else it }
        val host = s.substring(0, cut).substringAfterLast('@').substringBefore(':').removePrefix("www.").take(60)
        val rest = s.substring(cut).trimEnd('/').take(120)
        val labels = host.split('.')
        val framed = "^$host$"
        return (3..5).flatMap { grams('h', framed, it) } + (3..4).flatMap { grams('p', rest, it) } + listOf(
            "t" + labels.last(), "d" + labels.takeLast(2).joinToString("."), "e" + labels.takeLast(3).joinToString("."),
            "xl" + minOf(host.length / 5, 9), "xd" + minOf(host.count { it in '0'..'9' }, 9), "xh" + minOf(host.count { it == '-' }, 5),
            "xs" + minOf(labels.size, 6), "xp" + minOf(rest.count { it == '/' }, 8), "xr" + minOf(rest.length / 12, 10), "xq" + if ('?' in rest) 1 else 0
        )
    }

    fun urlCounts(url: String): Map<Int, Int> = urlTokens(url).associate { (fnv1a(it.toByteArray()) % URL_BUCKETS).toInt() to 1 }

    /** Words, word pairs, pieces of words, and where the message sends the reader. */
    private fun messageTokens(text: String, popular: Set<String>): List<String> {
        // Digits become 0, so the model learns "a phone number", never one particular number.
        val plain = text.lowercase(Locale.ROOT).take(600).replace(DIGIT, "0")
        return plain.split(GAP).flatMap { part ->
            val words = WORD.findAll(part).map { it.value }.toList()
            // Pieces of words, so inflected Hindi and Telugu and misspelt lures still match.
            val pieces = words.map { "<$it>" }.filter { it.length > 4 }.flatMap { w -> (0..w.length - 4).map { "~" + w.substring(it, it + 4) } }
            words + words.zipWithNext { a, b -> "$a $b" } + pieces
        } + signs(text, popular)
    }

    private fun signs(text: String, popular: Set<String>): Set<String> =
        TraceExtractor.links(text).mapTo(HashSet()) { linkKind(it, popular) } + TraceExtractor.indicators(text).mapNotNull {
            when (it.kind) {
                LinkKind.PHONE -> if (it.value.startsWith('1')) "@tollfree" else "@mobile"
                LinkKind.UPI -> "@upi"
                LinkKind.SITE -> null
            }
        }

    private val OFFICIAL = listOf(".gov.in", ".nic.in", ".ac.in", ".edu.in")

    private fun linkKind(link: String, popular: Set<String>): String {
        val host = LinkScanner.normalizeHost(link.substringAfter("://").takeWhile { it !in "/?#" }.substringAfterLast('@').substringBefore(':'))
        return when {
            host in LinkScanner.userContentHosts -> "@anyone"
            LinkScanner.isTrusted(host) -> "@known"
            LinkScanner.parents(host).any { it in LinkScanner.shortenerDomains } -> "@anyone"
            LinkScanner.parents(host).any { it in popular } || OFFICIAL.any(host::endsWith) -> "@known"
            else -> "@stranger"
        }
    }

    /** How often each piece of [text] occurs, by hashed number. */
    fun messageCounts(text: String, popular: Set<String>): Map<Int, Int> =
        messageTokens(text, popular).groupingBy { (fnv1a(it.toByteArray()) % MSG_BUCKETS).toInt() }.eachCount()
}

/** A scam model: one weight per hashed piece of the text. [packed] is written by ml/hashed.py: bias, scale, then a byte per piece. */
class HashedModel(packed: ByteArray, buckets: Int) {
    private val weights = packed.copyOfRange(8, packed.size)
    private val bias: Float
    private val scale: Float

    init {
        require(weights.size == buckets) { "Not a scam model" }
        ByteBuffer.wrap(packed).order(ByteOrder.LITTLE_ENDIAN).let { bias = it.getFloat(); scale = it.getFloat() }
    }

    /** From 0 to 1, how much something made of these [pieces] looks like a scam. */
    fun score(pieces: Map<Int, Int>): Float {
        var sum = 0.0
        var squares = 0.0
        for ((piece, n) in pieces) {
            val v = 1 + ln(n.toDouble())
            sum += v * weights[piece]
            squares += v * v
        }
        return if (squares == 0.0) 0f else (1 / (1 + exp(-(bias + scale * sum / sqrt(squares))))).toFloat()
    }
}

/** The two on-device models: phishing links and scam messages. */
class PhishModel private constructor(private val url: HashedModel, private val msg: HashedModel, private val popular: Set<String>, val metrics: JSONObject) {
    fun urlScore(u: String): Float = url.score(PhishTokens.urlCounts(u))
    fun messageScore(t: String): Float = msg.score(PhishTokens.messageCounts(t, popular))

    /** Median milliseconds per call over [n] runs, measured here on this phone. */
    fun benchmark(n: Int = 200): Pair<Double, Double> {
        fun median(f: () -> Unit): Double {
            repeat(10) { f() }
            val t = DoubleArray(n) { val s = System.nanoTime(); f(); (System.nanoTime() - s) / 1e6 }
            t.sort(); return t[n / 2]
        }
        val sampleUrl = "http://secure-login.example-bank.verify-account.xyz/signin?id=48213"
        val sampleMsg = "Dear customer your account will be blocked today. Update KYC now at bit.ly/3xKyc9"
        return median { urlScore(sampleUrl) } to median { messageScore(sampleMsg) }
    }

    val urlThreshold: Float get() = metrics.getJSONObject("url").getDouble("threshold").toFloat()
    val messageThreshold: Float get() = metrics.getJSONObject("message").getDouble("threshold").toFloat()
    /** For what a company, an app or a saved contact sends. Of 4,912 reported Indian scams whose sender is known, 4,911 came from a phone number. */
    val knownSenderThreshold: Float get() = metrics.getJSONObject("message").getDouble("threshold_known").toFloat()

    companion object {
        @Volatile private var instance: PhishModel? = null

        fun get(context: Context): PhishModel? = instance ?: synchronized(this) {
            instance ?: runCatching {
                fun model(name: String, buckets: Int) = HashedModel(context.assets.open("models/phish/$name").use { it.readBytes() }, buckets)
                PhishModel(
                    model("url.bin", PhishTokens.URL_BUCKETS), model("msg.bin", PhishTokens.MSG_BUCKETS), LinkChecker.popularSites(context),
                    JSONObject(context.assets.open("models/phish/metrics.json").bufferedReader().readText())
                )
            }.getOrNull()?.also { instance = it }
        }
    }
}
