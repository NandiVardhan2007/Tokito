package com.teamtokito.tokito.voice

import android.icu.text.MessageFormat
import java.util.Locale

/** Rewrites an answer the way a person would read it out, in the language of the voice. */
object Spoken {
    private val LINK = Regex("https?://\\S+")
    private val MARKS = Regex("[`*_#>|~]+")
    private val MONEY = Regex("(?:₹|\\bRs\\.?|\\bINR)\\s*(\\d[\\d,]*(?:\\.\\d+)?)", RegexOption.IGNORE_CASE)
    private val GROUPED = Regex("(?<=\\d),(?=\\d)")
    private val CODE = Regex("(?<![\\d.])\\d{5,}(?![\\d.])")
    private val NUMBER = Regex("(?<![\\d.])\\d{1,4}(?![\\d])")
    private val NAME = Regex("\\bTokito\\b", RegexOption.IGNORE_CASE)
    private val INITIALS = Regex("(?<![A-Za-z])[A-Z]{2,5}(?![A-Za-z])")

    private val HINDI = "ए बी सी डी ई एफ़ जी एच आई जे के एल एम एन ओ पी क्यू आर एस टी यू वी डब्ल्यू एक्स वाई ज़ेड".split(' ')
    private val TELUGU = "ఏ బీ సీ డీ ఈ ఎఫ్ జీ హెచ్ ఐ జే కే ఎల్ ఎమ్ ఎన్ ఓ పీ క్యూ ఆర్ ఎస్ టీ యూ వీ డబ్ల్యూ ఎక్స్ వై జెడ్".split(' ')

    /** [number] spells out a number in a language; it is a parameter only so that tests can run without Android. */
    fun text(raw: String, lang: VoiceLang, number: (Long, VoiceLang) -> String = ::inWords): String {
        var s = raw.replace(LINK, " link ").replace(MARKS, "").replace(Regex("\\s*\\n+\\s*"), ". ")
        s = s.replace(MONEY) { it.groupValues[1] + when (lang) { VoiceLang.EN -> " rupees"; VoiceLang.HI -> " रुपये"; VoiceLang.TE -> " రూపాయలు" } }
        s = s.replace(GROUPED, "")
        if (lang != VoiceLang.EN) {
            // These voices know no English spelling: names and initials are given in their own letters.
            s = s.replace(NAME, if (lang == VoiceLang.HI) "टोकीटो" else "టోకిటో")
            val letters = if (lang == VoiceLang.HI) HINDI else TELUGU
            s = s.replace(INITIALS) { m -> m.value.map { letters[it - 'A'] }.joinToString("") }
        }
        if (lang != VoiceLang.TE) { // the Telugu voice reads figures correctly by itself
            s = s.replace(CODE) { m -> m.value.map { number(it.digitToInt().toLong(), lang) }.joinToString(" ") } // phone numbers and codes, digit by digit
            s = s.replace(NUMBER) { number(it.value.toLong(), lang) }
        }
        return s.replace(Regex("\\s{2,}"), " ").trim().take(1200)
    }

    private val END = Regex("(?<=[.!?।])\\s+")
    private val PAUSE = Regex("(?<=[,;:])\\s+")

    /** [text] in pieces to speak one after another: sentences, with very long ones divided at their commas. */
    fun sentences(text: String): List<String> = text.split(END).flatMap { sentence ->
        if (sentence.length <= 160) listOf(sentence)
        else sentence.split(PAUSE).fold(emptyList()) { parts, next ->
            val last = parts.lastOrNull()
            if (last != null && last.length + next.length < 160) parts.dropLast(1) + "$last $next" else parts + next
        }
    }.filter { piece -> piece.any(Char::isLetterOrDigit) }

    private fun inWords(n: Long, lang: VoiceLang): String =
        runCatching { MessageFormat("{0,spellout}", Locale.forLanguageTag(lang.code)).format(arrayOf(n)) }.getOrDefault(n.toString())
}
