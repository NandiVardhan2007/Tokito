package com.teamtokito.tokito

import com.teamtokito.tokito.voice.NeuralTts
import com.teamtokito.tokito.voice.Spoken
import com.teamtokito.tokito.voice.VoiceCatalog
import com.teamtokito.tokito.voice.VoiceGender
import com.teamtokito.tokito.voice.VoiceLang
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class VoiceCatalogTest {
    @Test fun everyLanguageHasAMaleAndAFemaleVoice() {
        for (l in VoiceLang.entries) for (g in VoiceGender.entries) assertEquals(l, VoiceCatalog.find(l, g).lang)
        assertEquals(6, VoiceCatalog.all.toSet().size)
    }

    @Test fun theScriptDecidesWhichLanguageReads() {
        assertEquals(VoiceLang.EN, VoiceCatalog.langOfText("Your account will be blocked today."))
        assertEquals(VoiceLang.HI, VoiceCatalog.langOfText("आपका खाता आज बंद हो जाएगा।"))
        assertEquals(VoiceLang.TE, VoiceCatalog.langOfText("మీ ఖాతా ఈ రోజు బ్లాక్ అవుతుంది."))
        assertEquals(VoiceLang.HI, VoiceCatalog.langOfText("आपका OTP 4821 है"))
        assertEquals(VoiceLang.EN, VoiceCatalog.langOfText("1234"))
    }

    /** Stands in for Android's number words: 1240 becomes "bcea". */
    private fun spoken(text: String, lang: VoiceLang) = Spoken.text(text, lang) { n, _ -> n.toString().map { 'a' + it.digitToInt() }.joinToString("") }

    @Test fun markdownAndLinksAreNotReadOut() =
        assertEquals("Hi there!. See link for code.", spoken("**Hi** there!\n\nSee https://example.com/x for `code`.", VoiceLang.EN))

    @Test fun theNameIsWrittenInTheLettersOfTheVoice() {
        assertEquals("मैं टोकीटो हूँ", spoken("मैं Tokito हूँ", VoiceLang.HI))
        assertEquals("నేను టోకిటో ని", spoken("నేను Tokito ని", VoiceLang.TE))
        assertEquals("I am Tokito", spoken("I am Tokito", VoiceLang.EN))
    }

    @Test fun initialsMoneyAndNumbersAreSpokenInFull() {
        assertEquals("आपका ओटीपी किसी को न दें", spoken("आपका OTP किसी को न दें", VoiceLang.HI))
        assertEquals("మీ కేవైసీ", spoken("మీ KYC", VoiceLang.TE))
        assertEquals("bcea रुपये", spoken("₹1,240", VoiceLang.HI))
        assertEquals("1240 రూపాయలు", spoken("Rs. 1,240", VoiceLang.TE))
        assertEquals("Call j a a a a now", spoken("Call 90000 now", VoiceLang.EN))
        assertEquals("Due at f:da PM", spoken("Due at 5:30 PM", VoiceLang.EN))
    }

    @Test fun longAnswersAreSpokenInPieces() {
        assertEquals(listOf("Hello.", "How are you?"), Spoken.sentences("Hello. How are you?"))
        assertEquals(listOf("नमस्ते।", "आप कैसे हैं?"), Spoken.sentences("नमस्ते। आप कैसे हैं?"))
        assertEquals(listOf("Version 1.4 is ready."), Spoken.sentences("Version 1.4 is ready. ."))
        val long = List(20) { "item number $it" }.joinToString(", ")
        assertTrue(Spoken.sentences(long).all { it.length <= 175 })
        assertEquals(long, Spoken.sentences(long).joinToString(" "))
    }

    @Test fun everyVoiceSpeaksAtOneLoudnessWithoutClipping() {
        fun tone(level: Float) = FloatArray(4000) { level * kotlin.math.sin(it * 0.1f) }
        fun rms(x: FloatArray) = kotlin.math.sqrt(x.sumOf { (it * it).toDouble() } / x.size)
        for (level in listOf(0.05f, 0.1f, 0.3f)) assertEquals(0.14, rms(tone(level).also(NeuralTts::evenLoudness)), 0.005)
        val spiky = tone(0.05f).also { it[100] = 0.6f }.also(NeuralTts::evenLoudness)
        assertTrue(spiky.maxOf { kotlin.math.abs(it) } <= 0.951f)
        assertEquals(0f, FloatArray(100).also(NeuralTts::evenLoudness).max(), 0f)
    }

    /** The Telugu pack names its speakers tef_... (0 to 23, women) and tem_... (24 to 38, men). */
    @Test fun teluguManAndWomanAreWhatTheySay() {
        assertTrue(VoiceCatalog.find(VoiceLang.TE, VoiceGender.Female).speaker in 0..23)
        assertTrue(VoiceCatalog.find(VoiceLang.TE, VoiceGender.Male).speaker in 24..38)
    }

    @Test fun askingForALanguageSwitchesToItAndAskingAboutOneDoesNot() {
        for (t in listOf("speak in English", "Can you talk in English please", "अंग्रेज़ी में बात करो", "स्पीक इन इंग्लिश", "switch to English", "ఇంగ్లీష్ లో మాట్లాడు")) assertEquals(t, VoiceLang.EN, VoiceCatalog.askedLang(t))
        for (t in listOf("हिंदी में बोलो", "speak Hindi", "హిందీలో మాట్లాడు", "Hindi mein baat karo")) assertEquals(t, VoiceLang.HI, VoiceCatalog.askedLang(t))
        for (t in listOf("తెలుగులో మాట్లాడు", "reply in Telugu", "तेलुगु में जवाब दो")) assertEquals(t, VoiceLang.TE, VoiceCatalog.askedLang(t))
        for (t in listOf("What is water called in Hindi?", "I have an English exam tomorrow", "answer", "change Hindi to English", "", "मेरी अंग्रेज़ी की किताब कहाँ है"))
            assertEquals(t, null, VoiceCatalog.askedLang(t))
    }
}
