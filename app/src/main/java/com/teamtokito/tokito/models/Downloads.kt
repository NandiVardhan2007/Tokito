package com.teamtokito.tokito.models

import android.content.Context
import android.util.Log
import androidx.annotation.StringRes
import androidx.work.BackoffPolicy
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import androidx.work.workDataOf
import com.teamtokito.tokito.R
import com.teamtokito.tokito.TokitoApp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
import java.security.MessageDigest
import java.util.concurrent.TimeUnit

/** One file of a [Pack]: an address pinned to one version, and the SHA-256 its bytes must have. [tail] is added after checking. */
class RemoteFile(val name: String, val url: String, val bytes: Long, val sha256: String, val tail: ByteArray = ByteArray(0)) {
    val finalBytes get() = bytes + tail.size
}

private const val HF = "https://huggingface.co"
private const val SUPERTONIC = "$HF/csukuangfj2/sherpa-onnx-supertonic-3-tts-int8-2026-05-11/resolve/cca5a0e6c96e1d2c720986bf7e75fcc81dee3ae4"

/** What the app fetches after install, so the APK itself stays small. Everything works without these, only less well. */
enum class Pack(@StringRes val title: Int, @StringRes val about: Int, val dir: String, val files: List<RemoteFile>) {
    /** Qwen 3.5 0.8B (Apache-2.0), trained by us to find tasks in English, Hindi and Telugu messages: ml/llm. */
    Ai(
        R.string.pk_ai, R.string.pk_ai_d, "models",
        listOf(RemoteFile("tokito-qwen3.5-0.8b.litertlm", "$HF/nandivardhandev/tokito-qwen3.5-0.8b/resolve/0da869f09d0add97eba1225b00ba4fb25ff03362/tokito.litertlm", 486_588_416, "8b5e0d9f79eb942ba73aadc7650e4502bafaff38c79aeafbb37a8c490715aeaa"))
    ),
    /** Supertonic 3 (OpenRAIL-M): natural English and Hindi, women and men, in one model. */
    Voices(
        R.string.pk_voices, R.string.pk_voices_d, "voices/supertonic-3",
        listOf(
            RemoteFile("tts.json", "$SUPERTONIC/tts.json", 8_253, "42078d3aef1cd43ab43021f3c54f47d2d75ceb4e75f627f118890128b06a0d09"),
            RemoteFile("unicode_indexer.bin", "$SUPERTONIC/unicode_indexer.bin", 262_144, "8402ca48e5189a8950138580b0fff64db6f072f24ac07cd54ba8b2fbb9883b30"),
            RemoteFile("voice.bin", "$SUPERTONIC/voice.bin", 517_168, "67d5209b0ee8ce6c74105ffbe12fe6a7628aea3b4ba2fcb308a4a67938a93ce8"),
            RemoteFile("duration_predictor.onnx", "$SUPERTONIC/duration_predictor.int8.onnx", 3_700_147, "c3eb91414d5ff8a7a239b7fe9e34e7e2bf8a8140d8375ffb14718b1c639325db"),
            RemoteFile("vocoder.onnx", "$SUPERTONIC/vocoder.int8.onnx", 25_991_073, "e923d60f53f95eb1ce235f1dc33ec56d9c057823c96fa6f8acf98f32b0da6152"),
            RemoteFile("text_encoder.onnx", "$SUPERTONIC/text_encoder.int8.onnx", 36_416_150, "c7befd5ea8c3119769e8a6c1486c4edc6a3bc8365c67621c881bbb774b9902ff"),
            RemoteFile("vector_estimator.onnx", "$SUPERTONIC/vector_estimator.int8.onnx", 78_400_833, "20cd86fa5c6effedfda0e7cffe5b0569ca401c440a0c3a1d72bf39286c0db3fd")
        )
    ),
    /** Piper's te_IN-google-medium (trained on OpenSLR 66, CC BY-SA 4.0): 39 Telugu speakers in one model. */
    Telugu(
        R.string.pk_telugu, R.string.pk_telugu_d, "voices/te-google",
        listOf(
            RemoteFile(
                "model.onnx", "$HF/rhasspy/piper-voices/resolve/8d2c956a41f53fda9e69322732b123196795ab29/te/te_IN/google/medium/te_IN-google-medium.onnx",
                76_829_619, "fee5f3cb88cb8658172b27e06e931da20fe4edb6b82138dbb9f3c3ccba7316d0",
                tail = onnxMetadata("model_type" to "vits", "comment" to "piper", "language" to "Telugu", "voice" to "te", "has_espeak" to "1", "n_speakers" to "39", "sample_rate" to "22050")
            )
        )
    ),
    /** Gemma 4 E2B (Apache-2.0): a far larger model for phones with memory to spare. */
    AiPlus(
        R.string.st_plus, R.string.st_plus_d, "models",
        listOf(RemoteFile("gemma-4-E2B-it.litertlm", "$HF/litert-community/gemma-4-E2B-it-litert-lm/resolve/c6a1202a829ddd234650c1adaebfa7215c935c8b/gemma-4-E2B-it.litertlm", 2_481_831_936, "3bbd6af6e175fec302cf1a0ebbbf13a0dd15a446215e20abec980042d9f27415"))
    );

    val bytes: Long get() = files.sumOf { it.bytes }
    fun folder(context: Context) = File(context.applicationContext.filesDir, dir)
    fun file(context: Context, name: String) = File(folder(context), name)
}

/**
 * The speech engine reads a voice's settings from the model file, where the official Piper files have none. An ONNX
 * file is a protobuf message, and fields may simply follow at its end: field 14 is a metadata entry of key (1) and value (2).
 */
internal fun onnxMetadata(vararg entries: Pair<String, String>): ByteArray {
    fun field(number: Int, body: ByteArray): ByteArray {
        require(body.size < 128) // one length byte is enough for these
        return byteArrayOf((number shl 3 or 2).toByte(), body.size.toByte()) + body
    }
    return entries.fold(ByteArray(0)) { all, (key, value) -> all + field(14, field(1, key.toByteArray()) + field(2, value.toByteArray())) }
}

sealed interface DownloadState {
    data class Running(val done: Long, val total: Long) : DownloadState
    data class Failed(@StringRes val reason: Int) : DownloadState
}

/** Starts, follows and removes [Pack] downloads. WorkManager runs them, so they survive a closed app and wait out a lost connection. */
object Downloads {
    private val _state = MutableStateFlow<Map<Pack, DownloadState>>(emptyMap())
    val state: StateFlow<Map<Pack, DownloadState>> = _state

    internal fun report(pack: Pack, state: DownloadState?) = _state.update { if (state == null) it - pack else it + (pack to state) }

    fun isInstalled(context: Context, pack: Pack) = pack.files.all { pack.file(context, it.name).length() == it.finalBytes }

    fun start(context: Context, pack: Pack) {
        if (isInstalled(context, pack)) return
        report(pack, DownloadState.Running(0, pack.bytes))
        val work = OneTimeWorkRequestBuilder<DownloadWorker>()
            .setInputData(workDataOf(DownloadWorker.PACK to pack.name))
            .setConstraints(Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build())
            .setBackoffCriteria(BackoffPolicy.LINEAR, 10, TimeUnit.SECONDS)
            .build()
        WorkManager.getInstance(context).enqueueUniqueWork(workName(pack), ExistingWorkPolicy.KEEP, work)
    }

    fun cancel(context: Context, pack: Pack) {
        WorkManager.getInstance(context).cancelUniqueWork(workName(pack))
        pack.files.forEach { File(pack.file(context, it.name).path + PARTIAL).delete() }
        report(pack, null)
    }

    suspend fun remove(context: Context, pack: Pack) {
        cancel(context, pack)
        withContext(Dispatchers.IO) {
            pack.files.forEach { pack.file(context, it.name).delete() }
            if (pack == Pack.Ai) ModelCatalog.retiredFile(context).delete()
        }
        changed(context, pack)
    }

    /** The language model in use may have changed. */
    internal suspend fun changed(context: Context, pack: Pack) {
        if (pack == Pack.Ai || pack == Pack.AiPlus) (context.applicationContext as? TokitoApp)?.reloadLanguageModel()
    }

    internal const val PARTIAL = ".partial"
    private fun workName(pack: Pack) = "pack-${pack.name}"
}

/** A download that trying again will not fix, with the reason to show. */
internal class Refused(@StringRes val reason: Int) : Exception()

/** Fetches one pack, file by file, continuing where a partial file ends. A file gets its name only after its hash matched. */
class DownloadWorker(context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {
    override suspend fun doWork(): Result = withContext(Dispatchers.IO) {
        val pack = Pack.entries.firstOrNull { it.name == inputData.getString(PACK) } ?: return@withContext Result.failure()
        try {
            pack.folder(applicationContext).mkdirs()
            var before = 0L
            for (file in pack.files) {
                val target = pack.file(applicationContext, file.name)
                if (target.length() != file.finalBytes) fetchFile(file, target, ::isStopped) { done -> Downloads.report(pack, DownloadState.Running(before + done, pack.bytes)) }
                before += file.bytes
            }
            if (pack == Pack.Ai) ModelCatalog.retiredFile(applicationContext).delete()
            Downloads.changed(applicationContext, pack)
            Downloads.report(pack, null)
            Result.success()
        } catch (e: Refused) {
            Downloads.report(pack, DownloadState.Failed(e.reason))
            Result.failure()
        } catch (e: IOException) {
            Log.w("DownloadWorker", "${pack.name} interrupted, will continue: ${e.message}")
            Result.retry()
        }
    }

    companion object {
        const val PACK = "pack"
        private const val SPARE = 64L * 1024 * 1024

        /** Fetches [file] to [target], continuing a part left by an earlier try. */
        internal fun fetchFile(file: RemoteFile, target: File, stopped: () -> Boolean, onProgress: (Long) -> Unit) {
            val part = File(target.path + Downloads.PARTIAL)
            if (part.length() > file.bytes) part.delete()
            if (target.parentFile!!.usableSpace < file.bytes - part.length() + SPARE) throw Refused(R.string.pk_no_space)
            if (part.length() < file.bytes) {
                val connection = URL(file.url).openConnection() as HttpURLConnection
                try {
                    connection.connectTimeout = 20_000
                    connection.readTimeout = 30_000
                    if (part.length() > 0) connection.setRequestProperty("Range", "bytes=${part.length()}-")
                    val code = connection.responseCode
                    if (code in 400..499 && code != 408 && code != 429) throw Refused(R.string.pk_failed)
                    if (code != 200 && code != 206) throw IOException("server answered $code")
                    connection.inputStream.use { input ->
                        FileOutputStream(part, code == 206).use { out ->
                            var done = if (code == 206) part.length() else 0L
                            val buffer = ByteArray(1 shl 16)
                            var told = 0L
                            while (true) {
                                val n = input.read(buffer)
                                if (n < 0) break
                                if (stopped()) throw IOException("stopped")
                                out.write(buffer, 0, n)
                                done += n
                                if (done > file.bytes) break
                                if (System.nanoTime() - told > 200_000_000L) { told = System.nanoTime(); onProgress(done) }
                            }
                        }
                    }
                } finally { connection.disconnect() }
            }
            if (part.length() < file.bytes) throw IOException("connection ended early")
            if (part.length() != file.bytes || sha256(part) != file.sha256) { part.delete(); throw Refused(R.string.pk_failed) }
            if (file.tail.isNotEmpty()) part.appendBytes(file.tail)
            target.delete()
            if (!part.renameTo(target)) throw IOException("could not save ${target.name}")
        }

        internal fun sha256(file: File): String {
            val digest = MessageDigest.getInstance("SHA-256")
            file.inputStream().use { s -> val buffer = ByteArray(1 shl 18); while (true) { val n = s.read(buffer); if (n < 0) break; digest.update(buffer, 0, n) } }
            return digest.digest().joinToString("") { "%02x".format(it) }
        }
    }
}
