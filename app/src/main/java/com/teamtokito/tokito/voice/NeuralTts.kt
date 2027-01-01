package com.teamtokito.tokito.voice

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFocusRequest
import android.media.AudioFormat
import android.media.AudioManager
import android.media.AudioTrack
import android.os.SystemClock
import android.util.Log
import com.k2fsa.sherpa.onnx.GenerationConfig
import com.k2fsa.sherpa.onnx.OfflineTts
import com.k2fsa.sherpa.onnx.OfflineTtsConfig
import com.k2fsa.sherpa.onnx.OfflineTtsModelConfig
import com.k2fsa.sherpa.onnx.OfflineTtsSupertonicModelConfig
import com.k2fsa.sherpa.onnx.OfflineTtsVitsModelConfig
import com.teamtokito.tokito.models.Downloads
import com.teamtokito.tokito.models.Pack
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.util.concurrent.atomic.AtomicInteger
import kotlin.math.abs
import kotlin.math.sqrt

/**
 * Speaks with the downloaded natural voices, entirely on the phone. One voice model is kept loaded at a time;
 * audio is played as it is generated, so the first words come out before the sentence is finished.
 */
class NeuralTts(context: Context) {
    private val app = context.applicationContext
    private var loaded: Pair<Pack, OfflineTts>? = null
    private val lock = Any()
    /** Goes up with every [speak] and [stop]; speech that no longer holds the latest number falls silent. */
    private val turn = AtomicInteger()
    private val audio = app.getSystemService(AudioManager::class.java)
    @Volatile private var track: AudioTrack? = null

    fun available(voice: NeuralVoice): Boolean = Downloads.isInstalled(app, voice.pack)

    private fun espeakData(): File {
        val dir = File(app.filesDir, "voices/espeak-ng-data")
        val marker = File(dir, ".copied-2")
        if (!marker.exists()) {
            dir.deleteRecursively()
            copyAssets("voices/espeak-ng-data", dir)
            copyAssets("voices/te/tokens.txt", File(dir, "te-tokens.txt"))
            marker.writeText("1")
        }
        return dir
    }

    private fun copyAssets(path: String, to: File) {
        val children = app.assets.list(path).orEmpty()
        if (children.isEmpty()) {
            to.parentFile?.mkdirs()
            app.assets.open(path).use { i -> to.outputStream().use { o -> i.copyTo(o, 1 shl 16) } }
        } else {
            to.mkdirs()
            for (c in children) copyAssets("$path/$c", File(to, c))
        }
    }

    private fun engineFor(pack: Pack): OfflineTts = synchronized(lock) {
        loaded?.takeIf { it.first == pack }?.let { return it.second }
        loaded?.second?.release()
        loaded = null
        fun path(name: String) = pack.file(app, name).absolutePath
        val model = if (pack == Pack.Telugu) OfflineTtsModelConfig(
            vits = OfflineTtsVitsModelConfig(model = path("model.onnx"), tokens = File(espeakData(), "te-tokens.txt").absolutePath, dataDir = espeakData().absolutePath, noiseScale = 0.5f, noiseScaleW = 0.333f)
        ) else OfflineTtsModelConfig(
            supertonic = OfflineTtsSupertonicModelConfig(
                durationPredictor = path("duration_predictor.onnx"), textEncoder = path("text_encoder.onnx"), vectorEstimator = path("vector_estimator.onnx"),
                vocoder = path("vocoder.onnx"), ttsJson = path("tts.json"), unicodeIndexer = path("unicode_indexer.bin"), voiceStyle = path("voice.bin")
            )
        )
        model.numThreads = 4
        OfflineTts(config = OfflineTtsConfig(model = model, maxNumSentences = 1)).also { loaded = pack to it }
    }

    /** Reads [text] aloud and returns when it has finished playing, or when [stop] or a newer [speak] ended it. */
    suspend fun speak(text: String, voice: NeuralVoice, speed: Float = 1.0f) = withContext(Dispatchers.Default) {
        val mine = turn.incrementAndGet()
        // Held for the whole generation: release() or a voice switch must never free the native engine mid-callback.
        synchronized(lock) { if (turn.get() == mine) speakLocked(text, voice, speed, mine) }
    }

    private fun speakLocked(text: String, voice: NeuralVoice, speed: Float, mine: Int) {
        val usage = AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_ASSISTANT).setContentType(AudioAttributes.CONTENT_TYPE_SPEECH).build()
        // Music gets quieter while Tokito talks.
        val focus = AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN_TRANSIENT_MAY_DUCK).setAudioAttributes(usage).build()
        var t: AudioTrack? = null
        try {
            val tts = engineFor(voice.pack)
            val rate = tts.sampleRate()
            val minBuf = AudioTrack.getMinBufferSize(rate, AudioFormat.CHANNEL_OUT_MONO, AudioFormat.ENCODING_PCM_FLOAT)
            val out = AudioTrack.Builder()
                .setAudioAttributes(usage)
                .setAudioFormat(AudioFormat.Builder().setEncoding(AudioFormat.ENCODING_PCM_FLOAT).setSampleRate(rate).setChannelMask(AudioFormat.CHANNEL_OUT_MONO).build())
                .setBufferSizeInBytes(maxOf(minBuf, rate * 4))
                .setTransferMode(AudioTrack.MODE_STREAM)
                .build()
            t = out
            track = out
            audio.requestAudioFocus(focus)
            out.play()
            var frames = 0
            // A named class, not a lambda: the engine's JNI code looks up invoke([F)Ljava/lang/Integer; by name,
            // which a desugared lambda does not have.
            val sink = object : Function1<FloatArray, Int> {
                override fun invoke(samples: FloatArray): Int {
                    if (turn.get() != mine) return 0
                    evenLoudness(samples)
                    frames += out.write(samples, 0, samples.size, AudioTrack.WRITE_BLOCKING).coerceAtLeast(0)
                    return 1
                }
            }
            // One sentence at a time: the first is heard sooner, and an interruption waits for one sentence at most.
            for (words in Spoken.sentences(Spoken.text(text, voice.lang))) {
                if (turn.get() != mine) return
                if (voice.pack == Pack.Telugu) tts.generateWithCallback(words, voice.speaker, speed, sink)
                else tts.generateWithConfigAndCallback(words, GenerationConfig(sid = voice.speaker, speed = speed, numSteps = STEPS, extra = mapOf("lang" to voice.lang.code)), sink)
            }
            if (frames == 0 || turn.get() != mine) return
            // Android starts playing only once the buffer is full, so a short "Yes." needs silence after it to be heard at all.
            val silence = FloatArray(out.bufferSizeInFrames)
            out.write(silence, 0, silence.size, AudioTrack.WRITE_BLOCKING)
            val deadline = SystemClock.elapsedRealtime() + out.bufferSizeInFrames * 1000L / rate + 2000
            while (turn.get() == mine && out.playbackHeadPosition < frames && SystemClock.elapsedRealtime() < deadline) Thread.sleep(25)
        } catch (e: Throwable) {
            Log.w("NeuralTts", "speech failed", e)
        } finally {
            audio.abandonAudioFocusRequest(focus)
            if (track === t) track = null
            t?.let { runCatching { it.pause(); it.flush() }; it.release() }
        }
    }

    fun stop() {
        turn.incrementAndGet()
        runCatching { track?.pause(); track?.flush() }
    }

    internal companion object {
        private const val LOUDNESS = 0.14f
        private const val CEILING = 0.95f
        /** Refinement steps: 5 was as clear as 12 in tests and takes less than half the time. */
        private const val STEPS = 5

        /** Brings a sentence to one loudness (the voices differ by up to 9 dB) without letting its peaks clip. */
        fun evenLoudness(samples: FloatArray) {
            var peak = 0f
            var sum = 0.0
            for (x in samples) { peak = maxOf(peak, abs(x)); sum += x * x }
            val rms = sqrt(sum / samples.size.coerceAtLeast(1)).toFloat()
            if (rms < 0.005f) return // silence stays silent
            val gain = minOf(LOUDNESS / rms, CEILING / peak)
            for (i in samples.indices) samples[i] *= gain
        }
    }

    /** Frees the loaded voice (about 100 MB of memory). */
    fun release() {
        stop()
        // Off the caller's thread: it may be the UI thread, and this waits for any speech still generating.
        Thread { synchronized(lock) { loaded?.second?.release(); loaded = null } }.start()
    }
}
