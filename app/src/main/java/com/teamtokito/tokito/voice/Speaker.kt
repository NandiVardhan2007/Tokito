package com.teamtokito.tokito.voice

import android.content.Context
import com.teamtokito.tokito.services.TtsEngine
import kotlinx.coroutines.delay
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlin.coroutines.resume

/** Reads text aloud in the language it is written in: with the natural voice once downloaded, with the phone's own voice until then. */
class Speaker(private val context: Context) {
    private val neural = NeuralTts(context)
    private var system: TtsEngine? = null

    suspend fun speak(text: String, gender: VoiceGender = VoiceCatalog.gender(context)) {
        val voice = VoiceCatalog.find(VoiceCatalog.langOfText(text), gender)
        if (neural.available(voice)) { neural.speak(text, voice); return }
        val engine = system ?: TtsEngine(context.applicationContext).also { system = it }
        // Android connects to its speech service in the background; speaking before that is silently dropped.
        repeat(40) { if (!engine.isReady) delay(50) }
        suspendCancellableCoroutine<Unit> { cont ->
            engine.speak(text, voice.lang, gender, onDone = { if (cont.isActive) cont.resume(Unit) })
            cont.invokeOnCancellation { engine.stop() }
        }
    }

    fun stop() { neural.stop(); system?.stop() }
    fun release() { neural.release(); system?.shutdown(); system = null }
}
