package com.teamtokito.tokito.voice

import android.content.Context
import com.teamtokito.tokito.models.Pack
import java.util.Locale

enum class VoiceLang(val code: String, val speechTag: String, val label: String) {
    EN("en", "en-IN", "English"), HI("hi", "hi-IN", "Hindi (Devanagari)"), TE("te", "te-IN", "Telugu (Telugu script)")
}

enum class VoiceGender(val key: String) { Female("f"), Male("m") }

/** One of six natural voices: a [speaker] inside a downloadable [pack]. */
data class NeuralVoice(val lang: VoiceLang, val gender: VoiceGender, val pack: Pack, val speaker: Int)

object VoiceCatalog {
    /** The speakers a speech recognizer misheard least, in each language. In the Telugu pack 0 to 23 are women and 24 to 38 men. */
    val all = listOf(
        NeuralVoice(VoiceLang.EN, VoiceGender.Female, Pack.Voices, 0),
        NeuralVoice(VoiceLang.EN, VoiceGender.Male, Pack.Voices, 5),
        NeuralVoice(VoiceLang.HI, VoiceGender.Female, Pack.Voices, 0),
        NeuralVoice(VoiceLang.HI, VoiceGender.Male, Pack.Voices, 5),
        NeuralVoice(VoiceLang.TE, VoiceGender.Female, Pack.Telugu, 11),
        NeuralVoice(VoiceLang.TE, VoiceGender.Male, Pack.Telugu, 37)
    )

    fun find(lang: VoiceLang, gender: VoiceGender): NeuralVoice = all.first { it.lang == lang && it.gender == gender }

    /** The script a text is written in decides which language voice reads it. */
    fun langOfText(text: String): VoiceLang {
        var te = 0; var hi = 0; var latin = 0
        for (c in text) when (c.code) {
            in 0x0C00..0x0C7F -> te++
            in 0x0900..0x097F -> hi++
            in 0x41..0x5A, in 0x61..0x7A -> latin++
        }
        return when {
            te > 0 && te >= hi && te * 2 >= latin -> VoiceLang.TE
            hi > 0 && hi * 2 >= latin -> VoiceLang.HI
            else -> VoiceLang.EN
        }
    }

    private val LANG_NAMES = mapOf(
        VoiceLang.EN to Regex("(?i)english|angrezi|इंग्लिश|अंग्रेज़ी|अंग्रेजी|अंग्रेज़ी|ఇంగ్లీష్|ఇంగ్లీషు|ఇంగ్లిష్|ఆంగ్ల"),
        VoiceLang.HI to Regex("(?i)hindi|हिंदी|हिन्दी|హిందీ|హింది"),
        VoiceLang.TE to Regex("(?i)telugu|तेलुगु|तेलुगू|తెలుగు")
    )
    // Also as a Hindi or Telugu recognizer writes down the English words.
    private val TALK = Regex("(?i)\\b(?:speak|talk|reply|respond|answer|switch|change|bolo|baat|jawab|matladu|cheppu)|स्पीक|टॉक|रिप्लाई|स्विच|चेंज|बोलो|बोलिए|बात कर|जवाब|बदल|స్పీక్|స్విచ్|మాట్లాడ|సమాధాన|జవాబ|మార్చ")

    /** The language someone asks to go on in ("speak in English", "हिंदी में बात करो"), or null. Asking about a language is not that. */
    fun askedLang(text: String): VoiceLang? {
        if (text.trim().split(' ').size > 8 || !TALK.containsMatchIn(text)) return null
        return LANG_NAMES.filterValues { it.containsMatchIn(text) }.keys.singleOrNull()
    }

    /** The language to listen for: the app's language, or the phone's when that is Telugu or Hindi, else English. */
    fun listeningLang(context: Context): VoiceLang {
        val chosen = com.teamtokito.tokito.ui.AppLanguage.current(context)
        val code = if (chosen == "system") Locale.getDefault().language else chosen
        return VoiceLang.entries.firstOrNull { it.code == code } ?: VoiceLang.EN
    }

    private const val PREFS = "tokito_prefs"

    /** The language last chosen in voice mode, else the one to expect. */
    fun spokenLang(context: Context): VoiceLang {
        val saved = context.getSharedPreferences(PREFS, 0).getString("voice_lang", null)
        return VoiceLang.entries.firstOrNull { it.code == saved } ?: listeningLang(context)
    }
    fun setSpokenLang(context: Context, l: VoiceLang) = context.getSharedPreferences(PREFS, 0).edit().putString("voice_lang", l.code).apply()
    fun gender(context: Context): VoiceGender =
        if (context.getSharedPreferences(PREFS, 0).getString("voice_gender", "f") == "m") VoiceGender.Male else VoiceGender.Female
    fun setGender(context: Context, g: VoiceGender) = context.getSharedPreferences(PREFS, 0).edit().putString("voice_gender", g.key).apply()

    /** The line a voice says when you tap it in Settings, in its own language. */
    fun sample(lang: VoiceLang): String = when (lang) {
        VoiceLang.EN -> "Hello, I am Tokito. How can I help you today?"
        VoiceLang.HI -> "नमस्ते, मैं Tokito हूँ। आज मैं आपकी क्या मदद कर सकता हूँ?"
        VoiceLang.TE -> "నమస్కారం, నేను Tokito ని. ఈ రోజు నేను మీకు ఎలా సహాయం చేయగలను?"
    }
}
