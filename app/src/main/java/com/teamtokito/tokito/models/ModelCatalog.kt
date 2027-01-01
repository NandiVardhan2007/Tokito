package com.teamtokito.tokito.models

import android.content.Context
import java.io.File

data class ModelItem(
    val id: String,
    val name: String,
    val sizeBytes: Long,
    val fileName: String,
    val isRuleBased: Boolean = false,
    val contextLengthTokens: Int = 1280
)

/**
 * The language models Tokito can use, and which one is on the phone ([Downloads] fetches them). Until one is, the rule-based
 * path answers ("Instant Mode"); LAYA, the on-device decision engine, runs alongside either.
 */
object ModelCatalog {

    const val ID_QWEN = "qwen-3.5-0.8b"
    const val ID_GEMMA = "gemma-4-e2b"
    const val ID_LAYA = "laya-decision-engine"
    const val ID_RULE_BASED = "rule-based-nlp"

    private const val PREFS = "tokito_models"
    private const val KEY_LAYA_ENABLED = "laya_enabled"

    private val installedCache = java.util.concurrent.ConcurrentHashMap<String, Boolean>()
    @Volatile private var cachedModelDir: File? = null

    val models: List<ModelItem> = listOf(
        ModelItem(
            id = ID_QWEN,
            name = "Tokito AI",
            sizeBytes = Pack.Ai.bytes,
            fileName = Pack.Ai.files.single().name, contextLengthTokens = 3072
        ),
        // Much better Telugu and Hindi, for phones with the room.
        ModelItem(
            id = ID_GEMMA,
            name = "Tokito AI Plus",
            sizeBytes = Pack.AiPlus.bytes,
            fileName = Pack.AiPlus.files.single().name, contextLengthTokens = 4096
        ),
        ModelItem(id = ID_LAYA, name = "LAYA", sizeBytes = 0L, fileName = "", isRuleBased = true, contextLengthTokens = 2048),
        ModelItem(id = ID_RULE_BASED, name = "Instant Mode", sizeBytes = 0L, fileName = "", isRuleBased = true, contextLengthTokens = 2048)
    )

    fun invalidateCache() {
        installedCache.clear()
        cachedModelDir = null
    }

    fun warmCache(context: Context) {
        installedCache[ID_QWEN] = isInstalledInDir(getModelDir(context), ID_QWEN)
        installedCache[ID_GEMMA] = isInstalledInDir(getModelDir(context), ID_GEMMA)
    }

    fun getModelById(id: String): ModelItem? = models.find { it.id == id }

    fun getModelDir(context: Context): File =
        cachedModelDir ?: File((context.applicationContext ?: context).filesDir, "models").apply { mkdirs() }.also { cachedModelDir = it }

    /** The untrained model of 1.5.0 and before. It keeps answering until the new one is downloaded, which then deletes it. */
    private const val RETIRED = "qwen3.5-0.8b-mixed48.litertlm"
    private const val RETIRED_BYTES = 486_539_264L

    fun retiredFile(context: Context) = File(getModelDir(context), RETIRED)

    fun resolveModelFile(dir: File, id: String): File {
        val file = File(dir, getModelById(id)?.fileName?.takeIf { it.isNotBlank() } ?: "$id.bin")
        return if (id == ID_QWEN && !file.exists()) File(dir, RETIRED).takeIf { it.exists() } ?: file else file
    }

    fun getModelFile(context: Context, id: String): File = resolveModelFile(getModelDir(context), id)

    /** Installed means complete: the full size, not a partial file. */
    fun isInstalledInDir(dir: File, id: String): Boolean {
        if (id == ID_RULE_BASED || id == ID_LAYA) return true
        val file = resolveModelFile(dir, id)
        val expected = if (file.name == RETIRED) RETIRED_BYTES else getModelById(id)?.sizeBytes ?: return false
        return file.exists() && file.length() == expected
    }

    fun isInstalled(context: Context, id: String): Boolean {
        if (id == ID_RULE_BASED || id == ID_LAYA) return true
        return installedCache.getOrPut(id) { isInstalledInDir(getModelDir(context), id) }
    }

    fun isLlmModel(model: ModelItem): Boolean = !model.isRuleBased

    fun isLayaEnabled(context: Context): Boolean =
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getBoolean(KEY_LAYA_ENABLED, true)

    /** The language model once it is ready, Instant Mode until then. */
    fun getActiveModelId(context: Context): String = when {
        isInstalled(context, ID_GEMMA) -> ID_GEMMA
        isInstalled(context, ID_QWEN) -> ID_QWEN
        else -> ID_RULE_BASED
    }

    fun getActiveModelPath(context: Context): String? =
        getActiveModelId(context).takeIf { !getModelById(it)!!.isRuleBased }?.let { getModelFile(context, it).absolutePath }

    /**
     * The model that reads tasks out of messages: ours whenever it is here, even next to Plus. Plus chats better but invents
     * tasks: in 21 of 50 everyday messages, ours in 1 (docs/METRICS.md).
     */
    fun getTaskModelPath(context: Context): String? =
        if (Downloads.isInstalled(context, Pack.Ai)) Pack.Ai.file(context, Pack.Ai.files.single().name).absolutePath else getActiveModelPath(context)

    fun maxContextTokensFor(modelId: String?, requestedLimit: Int? = null): Int {
        val modelMax = getModelById(modelId.orEmpty())?.contextLengthTokens ?: 1280
        return if (requestedLimit != null && requestedLimit > 0) minOf(modelMax, requestedLimit).coerceAtLeast(512) else modelMax
    }
}
