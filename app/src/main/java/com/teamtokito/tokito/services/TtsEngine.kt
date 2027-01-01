package com.teamtokito.tokito.services

import android.content.Context
import android.os.Handler
import android.os.Looper
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import android.util.Log
import com.teamtokito.tokito.voice.VoiceGender
import com.teamtokito.tokito.voice.VoiceLang
import java.util.Locale

class TtsEngine(private val context: Context) : TextToSpeech.OnInitListener {
    private val tag = "TokitoTTS"
    private var tts: TextToSpeech? = null

    var isReady = false
        private set

    /** Called once when the current speech ends, is stopped or is replaced. */
    @Volatile
    private var onSpeechDoneCallback: (() -> Unit)? = null

    private val mainHandler = Handler(Looper.getMainLooper())

    /** Id of the utterance we currently care about; callbacks for older (flushed) ones are ignored. */
    @Volatile
    private var currentUtteranceId: String? = null

    init {
        tts = TextToSpeech(context.applicationContext, this)
    }

    override fun onInit(status: Int) {
        if (status == TextToSpeech.SUCCESS) {
            val result = tts?.setLanguage(Locale.US)
            if (result == TextToSpeech.LANG_MISSING_DATA || result == TextToSpeech.LANG_NOT_SUPPORTED) {
                Log.e(tag, "Language US is not supported, falling back to default locale")
                tts?.setLanguage(Locale.getDefault())
            }

            tts?.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
                override fun onStart(utteranceId: String?) = Unit

                override fun onDone(utteranceId: String?) {
                    if (utteranceId == currentUtteranceId) finished()
                }

                @Deprecated("Deprecated in Java")
                override fun onError(utteranceId: String?) {
                    if (utteranceId == currentUtteranceId) finished()
                }

                override fun onError(utteranceId: String?, errorCode: Int) {
                    if (utteranceId == currentUtteranceId) finished()
                }

                override fun onStop(utteranceId: String?, interrupted: Boolean) {
                    if (utteranceId == currentUtteranceId) finished()
                }
            })

            isReady = true
            Log.d(tag, "TTS Engine ready")
        } else {
            Log.e(tag, "Initialization of TTS failed!")
        }
    }

    /**
     * The phone's voice for [lang]. Android does not say whether a voice is a man or a woman, and the usual Indian ones are
     * women, so a man is the same voice set lower.
     * shortcut: a lowered voice sounds less natural, gone once the person downloads Tokito's own voices.
     */
    private fun applyVoice(lang: VoiceLang, gender: VoiceGender) {
        val t = tts ?: return
        try {
            val locale = Locale.forLanguageTag(lang.speechTag)
            val result = t.setLanguage(locale)
            if (result == TextToSpeech.LANG_MISSING_DATA || result == TextToSpeech.LANG_NOT_SUPPORTED) t.setLanguage(Locale.US)
            else t.voices?.firstOrNull { it.locale.language == locale.language && it.locale.country == locale.country && !it.isNetworkConnectionRequired }?.let { t.voice = it }
            // After the voice: choosing one resets these.
            t.setPitch(if (gender == VoiceGender.Male) 0.68f else 1f)
            t.setSpeechRate(1f)
        } catch (e: Exception) {
            Log.w(tag, "Could not set the phone's ${lang.code} voice: ${e.message}")
        }
    }

    private fun finished() {
        val done = onSpeechDoneCallback ?: return
        onSpeechDoneCallback = null
        mainHandler.post(done)
    }

    fun speak(text: String, lang: VoiceLang, gender: VoiceGender, onDone: (() -> Unit)? = null) {
        finished()
        onSpeechDoneCallback = onDone
        val t = tts
        if (isReady && t != null) {
            applyVoice(lang, gender)
            val cleanText = text
                .replace(Regex("[*#_`~•]"), "")
                .replace(Regex("https?://\\S+"), "link")
                .trim()

            val utteranceId = "TokitoResponse_${System.nanoTime()}"
            currentUtteranceId = utteranceId
            val result = tts?.speak(cleanText, TextToSpeech.QUEUE_FLUSH, null, utteranceId)
            if (result != TextToSpeech.SUCCESS) {
                Log.e(tag, "TTS speak() failed with $result")
                finished()
            } else {
                Log.d(tag, "Speaking ${cleanText.length} chars")
            }
        } else {
            Log.e(tag, "TTS not ready yet")
            finished()
        }
    }

    fun stop() {
        currentUtteranceId = null
        tts?.stop()
        finished()
    }

    fun shutdown() {
        stop()
        tts?.shutdown()
        tts = null
        isReady = false
    }
}
