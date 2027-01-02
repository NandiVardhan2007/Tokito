package com.teamtokito.tokito.ml

import android.content.Context
import com.teamtokito.tokito.trace.TraceExtractor
import org.json.JSONObject
import org.tensorflow.lite.Interpreter
import java.io.FileInputStream
import java.nio.channels.FileChannel
import java.util.Locale

/**
 * Hashed n-gram ids, identical to ml/features.py, so the TFLite models need no vocabulary file.
 * The unit test replays ml/out/golden.json to prove the two sides agree.
 */
object PhishTokens {
    const val URL_BUCKETS = 65536
    const val URL_LEN = 448
    const val CHAR_LEN = 160
    const val MSG_BUCKETS = 16384
    const val MSG_LEN = 384

    private val WORD = Regex("[a-z0-9\\u0900-\\u097f\\u0c00-\\u0c7f]+")
    private val DIGIT = Regex("[0-9]")
    private val SCHEME = Regex("^https?://")

    fun fnv1a(bytes: ByteArray): Long {
        var h = 0x811C9DC5L
        for (b in bytes) h = ((h xor (b.toLong() and 0xFF)) * 0x01000193L) and 0xFFFFFFFFL
        return h
    }

    private fun pad(ids: List<Int>, len: Int) = IntArray(len) { ids.getOrElse(it) { 0 } }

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

    fun urlIds(url: String): IntArray = pad(urlTokens(url).map { (fnv1a(it.toByteArray()) % URL_BUCKETS + 1).toInt() }, URL_LEN)

    /** The address letter by letter: 1 to 94 for printable ASCII, 95 for anything else. */
    fun urlChars(url: String): IntArray =
        pad(address(url).removePrefix("www.").trimEnd('/').take(CHAR_LEN).map { if (it in '!'..'~') it.code - 32 else 95 }, CHAR_LEN)

    fun msgIds(text: String): IntArray {
        // Digits become 0, so the model learns "a phone number", never one particular number.
        val words = WORD.findAll(text.lowercase().take(600).replace(DIGIT, "0")).map { it.value }.toList()
        // The "~" pieces of longer words let inflected Hindi and Telugu and misspelt lures still match.
        val grams = words + (0 until maxOf(0, words.size - 1)).map { words[it] + " " + words[it + 1] } +
            words.filter { it.length > 4 }.flatMap { w -> (0..w.length - 4).map { "~" + w.substring(it, it + 4) } }
        return pad(grams.map { (fnv1a(it.toByteArray()) % MSG_BUCKETS + 1).toInt() }, MSG_LEN)
    }
}

/**
 * A scam has to want something, and on a few harmless words ("2 new messages", a song title) the model only guesses. So it
 * is asked about a message only if that has a link, a phone number or UPI ID, asks for money or a code, or threatens.
 * Same rule as worth_judging in ml/features.py; PhishTokensTest checks that they agree.
 */
object SecondSign {
    private val NUMBER = Regex("""\p{Nd}(?:[\s-]?\p{Nd}){7,}""")
    private val SECRET = Regex("""(?i)(?<![a-z])(?:otp|pin|cvv|password)(?![a-z])|ओटीपी|सीवीवी|पासवर्ड|(?<![\p{L}\p{M}])पिन(?![\p{L}\p{M}])|ఓటీపీ|ఓటిపి|సీవీవీ|పాస్\u200c?వర్డ్|(?<![\p{L}\p{M}])పిన్(?![\p{L}\p{M}])""")
    private val MONEY = Regex("""(?i)₹|(?<![a-z])(?:rs|inr)(?![a-z])|रुपय|रुपए|(?<![\p{L}\p{M}])रु(?![\p{L}\p{M}])|पैसे|पैसा|फीस|फ़ीस|शुल्क|जुर्माना|డబ్బు|రూపాయ|(?<![\p{L}\p{M}])రూ(?![\p{L}\p{M}])|ఫీజు|రుసుము|జరిమానా""")
    private val PAY = Regex("""(?i)(?<![a-z])(?:pay|send|transfer)(?![a-z])|भेज|भुगतान|जमा कर|ट्रांसफर|చెల్లించ|పంపం|పంపు|పంపించ|ట్రాన్స్\u200c?ఫర్""")
    private val PAGE = Regex("""(?i)[a-z0-9-]\.[a-z]{2,}/\w""")
    private val CODE = Regex("""(?i)(?<![a-z])(?:otp|pin|cvv|password|code)(?![a-z])""")
    private val ASK = Regex("""(?i)(?<![a-z])(?<!not |never |n't |n’t )(?:pay|send|transfer|tell|share|give|enter|type|read|confirm|reply|scan|claim|redeem|invest|deposit|install|download|click|join|contact|call|message|earn|batao|bataye|bhej\w*|kamao|kamaye|cheppandi|cheppu|pampandi|pampu)(?![a-z])""")
    private val THREAT = Regex("""(?i)(?<![a-z])(?:kyc|arrest|lottery|prize|bank details|(?:your|aapka|aapki|mee)(?![a-z]).{0,60}(?<![a-z])(?:block|blocked|suspended|deactivated|disconnected|band ho))(?![a-z])""")

    fun enoughToJudge(text: String): Boolean =
        TraceExtractor.links(text).isNotEmpty() || TraceExtractor.indicators(text).isNotEmpty() || NUMBER.containsMatchIn(text) || PAGE.containsMatchIn(text) ||
            THREAT.containsMatchIn(text) || (ASK.containsMatchIn(text) && (MONEY.containsMatchIn(text) || CODE.containsMatchIn(text))) ||
            // Hindi and Telugu, also mixed with English words
            (text.any { it in '\u0900'..'\u097f' || it in '\u0c00'..'\u0c7f' } && (SECRET.containsMatchIn(text) || (MONEY.containsMatchIn(text) && PAY.containsMatchIn(text))))
}

/** The two on-device models: phishing URLs and scam messages. Both run in a few milliseconds at most. */
class PhishModel private constructor(private val url: Interpreter, private val msg: Interpreter, val metrics: JSONObject) {
    // The converter may order the two inputs either way, so each is recognised by its length.
    private val lettersFirst = url.getInputTensor(0).shape()[1] == PhishTokens.CHAR_LEN

    @Synchronized fun urlScore(u: String): Float {
        val letters = arrayOf(PhishTokens.urlChars(u)); val pieces = arrayOf(PhishTokens.urlIds(u))
        val out = Array(1) { FloatArray(1) }
        url.runForMultipleInputsOutputs(if (lettersFirst) arrayOf(letters, pieces) else arrayOf(pieces, letters), mapOf(0 to out))
        return out[0][0]
    }
    /** 0 when [SecondSign] finds too little to judge. */
    @Synchronized fun messageScore(t: String): Float = if (SecondSign.enoughToJudge(t)) run(msg, PhishTokens.msgIds(t)) else 0f

    private fun run(i: Interpreter, ids: IntArray): Float {
        val out = Array(1) { FloatArray(1) }
        i.run(arrayOf(ids), out)
        return out[0][0]
    }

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

    companion object {
        @Volatile private var instance: PhishModel? = null
        private fun map(context: Context, path: String) = context.assets.openFd(path).use {
            FileInputStream(it.fileDescriptor).channel.map(FileChannel.MapMode.READ_ONLY, it.startOffset, it.declaredLength)
        }

        fun get(context: Context): PhishModel? = instance ?: synchronized(this) {
            instance ?: runCatching {
                val opts = { Interpreter.Options().setNumThreads(1) }
                PhishModel(
                    Interpreter(map(context, "models/phish/url.tflite"), opts()),
                    Interpreter(map(context, "models/phish/msg.tflite"), opts()),
                    JSONObject(context.assets.open("models/phish/metrics.json").bufferedReader().readText())
                )
            }.getOrNull()?.also { instance = it }
        }
    }
}
