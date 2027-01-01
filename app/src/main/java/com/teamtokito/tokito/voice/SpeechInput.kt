package com.teamtokito.tokito.voice

import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.Bundle
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer

/**
 * Listens once for what the user says, in English, Hindi or Telugu. Use from the main thread only.
 * The on-device recognizer is used where Android has one for that language. Google offers none for Telugu, so there the
 * phone's default recognizer listens, which needs the internet; the person is told.
 */
class SpeechInput(
    private val context: Context,
    private val onPartial: (String) -> Unit,
    private val onFinal: (String) -> Unit,
    private val onLevel: (Float) -> Unit,
    private val onError: (Int) -> Unit,
    /** The offline pack for this language is missing, so a recognizer that may go online has taken over. */
    private val onMayGoOnline: () -> Unit
) {
    private var recognizer: SpeechRecognizer? = null

    fun isAvailable() = SpeechRecognizer.isRecognitionAvailable(context)

    fun start(lang: VoiceLang) = start(lang, tryOnDevice = true)

    private fun start(lang: VoiceLang, tryOnDevice: Boolean) {
        stop()
        val onDevice = tryOnDevice && Build.VERSION.SDK_INT >= 31 && SpeechRecognizer.isOnDeviceRecognitionAvailable(context)
        val r = if (onDevice) SpeechRecognizer.createOnDeviceSpeechRecognizer(context) else SpeechRecognizer.createSpeechRecognizer(context)
        val request = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH)
            .putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            .putExtra(RecognizerIntent.EXTRA_LANGUAGE, lang.speechTag)
            .putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
            .putExtra(RecognizerIntent.EXTRA_PREFER_OFFLINE, onDevice) // the default recognizer fails on Telugu when held offline
            .putExtra(RecognizerIntent.EXTRA_CALLING_PACKAGE, context.packageName)
        recognizer = r
        r.setRecognitionListener(object : RecognitionListener {
            private var lastPartial = ""
            override fun onReadyForSpeech(params: Bundle?) {}
            override fun onBeginningOfSpeech() {}
            override fun onRmsChanged(rmsdB: Float) = onLevel(((rmsdB + 2f) / 12f).coerceIn(0f, 1f))
            override fun onBufferReceived(buffer: ByteArray?) {}
            override fun onEndOfSpeech() {}
            override fun onEvent(eventType: Int, params: Bundle?) {}
            override fun onPartialResults(partialResults: Bundle?) {
                lastPartial = partialResults?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)?.firstOrNull().orEmpty()
                if (lastPartial.isNotBlank()) onPartial(lastPartial)
            }
            override fun onResults(results: Bundle?) {
                // Some recognizers return an empty final list after partials: fall back to the last partial.
                val text = results?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)?.firstOrNull().orEmpty().ifBlank { lastPartial }
                if (text.isBlank()) onError(SpeechRecognizer.ERROR_NO_MATCH) else onFinal(text)
            }
            override fun onError(error: Int) {
                if (recognizer !== r) return // stopped or replaced meanwhile
                if (onDevice && (error == SpeechRecognizer.ERROR_LANGUAGE_UNAVAILABLE || error == SpeechRecognizer.ERROR_LANGUAGE_NOT_SUPPORTED)) {
                    // Android offers the missing language pack for next time; this time the default recognizer listens.
                    if (Build.VERSION.SDK_INT >= 33 && error == SpeechRecognizer.ERROR_LANGUAGE_UNAVAILABLE) r.triggerModelDownload(request)
                    start(lang, tryOnDevice = false)
                    onMayGoOnline()
                } else this@SpeechInput.onError(error)
            }
        })
        r.startListening(request)
    }

    fun stop() {
        recognizer?.let { runCatching { it.cancel(); it.destroy() } }
        recognizer = null
    }
}
