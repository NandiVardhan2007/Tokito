package com.teamtokito.tokito.voice

import android.content.Context
import android.speech.SpeechRecognizer
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import com.teamtokito.tokito.R
import com.teamtokito.tokito.automation.AssistantIntentDispatcher
import com.teamtokito.tokito.db.CapturedEvent
import com.teamtokito.tokito.automation.ChatPreferences
import com.teamtokito.tokito.automation.ResponseStyle
import com.teamtokito.tokito.db.entities.ChatHistoryEntity
import com.teamtokito.tokito.db.entities.Memory
import com.teamtokito.tokito.ui.T
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.launch
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue

enum class VoicePhase { Idle, Listening, Thinking, Speaking }

/** One hands-free conversation: listen, answer with the assistant, speak the answer, listen again. */
class VoiceSession(
    private val context: Context,
    private val scope: CoroutineScope,
    private val dispatcher: AssistantIntentDispatcher,
    private val data: () -> Pair<List<CapturedEvent>, List<Memory>>
) {
    var phase by mutableStateOf(VoicePhase.Idle); private set
    var heard by mutableStateOf(""); private set
    var reply by mutableStateOf(""); private set
    var level by mutableFloatStateOf(0f); private set
    var note by mutableStateOf<String?>(null); private set
    var voice by mutableStateOf(VoiceCatalog.find(VoiceCatalog.spokenLang(context), VoiceCatalog.gender(context))); private set

    /** Earlier turns of this conversation, so follow-ups ("and tomorrow?") reach the LLM with context. */
    private val history = mutableListOf<ChatHistoryEntity>()

    private val tts = Speaker(context)
    private val input = SpeechInput(context, { heard = it }, ::onHeard, { level = it }, ::onSpeechError, { note = T.s(R.string.vm_may_go_online) })
    private var job: Job? = null
    private var open = true

    fun setGender(g: VoiceGender) {
        VoiceCatalog.setGender(context, g)
        voice = VoiceCatalog.find(voice.lang, g)
    }

    /** Picks the language to listen for and answer in, and with it the matching neural voice. An answer in the old language stops. */
    fun setLang(l: VoiceLang) {
        if (l == voice.lang) return
        useLang(l)
        if (phase != VoicePhase.Idle) listen()
    }

    private fun useLang(l: VoiceLang) {
        VoiceCatalog.setSpokenLang(context, l)
        voice = VoiceCatalog.find(l, voice.gender)
        // The small model goes on in the language of the earlier turns, whatever it is told: after Hindi, 4 of 12 answers were English; without them, 12.
        history.clear()
    }

    private var auto = false

    fun listen(automatic: Boolean = false) {
        auto = automatic
        if (!open) return
        tts.stop(); job?.cancel()
        if (!input.isAvailable()) { note = T.s(R.string.vm_no_stt); phase = VoicePhase.Idle; return }
        note = null; heard = ""; level = 0f
        phase = VoicePhase.Listening
        input.start(voice.lang)
    }

    private fun onSpeechError(code: Int) {
        if (!open) return
        phase = VoicePhase.Idle
        note = when (code) {
            // Silence after we re-opened the mic by ourselves is not an error worth showing.
            SpeechRecognizer.ERROR_NO_MATCH, SpeechRecognizer.ERROR_SPEECH_TIMEOUT -> if (auto) null else T.s(R.string.vm_didnt_catch)
            SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS -> T.s(R.string.vm_no_mic)
            SpeechRecognizer.ERROR_NETWORK, SpeechRecognizer.ERROR_NETWORK_TIMEOUT,
            SpeechRecognizer.ERROR_LANGUAGE_NOT_SUPPORTED, SpeechRecognizer.ERROR_LANGUAGE_UNAVAILABLE -> T.s(R.string.vm_network)
            else -> T.s(R.string.vm_didnt_catch)
        }
    }

    private fun onHeard(text: String) {
        heard = text
        VoiceCatalog.askedLang(text)?.let { if (it != voice.lang) useLang(it) }
        phase = VoicePhase.Thinking
        job = scope.launch {
            val (events, memories) = data()
            val base = ChatPreferences.load(context)
            val settings = base.copy(
                responseStyle = ResponseStyle.CONCISE,
                systemPrompt = "Spoken chat. Reply only in ${voice.lang.label}, 1-3 short plain sentences, no markdown, lists or emojis. " + base.systemPrompt
            )
            val answer = runCatching {
                dispatcher.processChatTurn(query = text, history = history.toList(), events = events, memories = memories, settings = settings).message
            }.getOrElse { T.s(R.string.vm_error) }
            ensureActive() // stopped or switched to another language meanwhile: this answer is not wanted any more
            history += ChatHistoryEntity(role = "user", message = text)
            history += ChatHistoryEntity(role = "assistant", message = answer)
            while (history.size > 12) history.removeAt(0)
            reply = answer
            speak(answer)
            if (open) listen(automatic = true)
        }
    }

    private suspend fun speak(text: String) {
        phase = VoicePhase.Speaking
        tts.speak(text, voice.gender)
        if (phase == VoicePhase.Speaking) phase = VoicePhase.Idle
    }

    fun interrupt() {
        tts.stop(); input.stop(); job?.cancel()
        phase = VoicePhase.Idle
    }

    fun close() {
        open = false
        interrupt()
        tts.release()
    }
}
