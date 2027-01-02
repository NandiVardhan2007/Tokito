package com.teamtokito.tokito

import com.teamtokito.tokito.ml.HashedModel
import com.teamtokito.tokito.ml.PhishTokens
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import kotlin.math.abs

/** The app must cut up a message or link, and score it, exactly as the Python training code does. */
class PhishTokensTest {
    private val golden = JSONObject(javaClass.classLoader!!.getResource("phish_golden.json")!!.readText())

    private fun check(kind: String, atLeast: Int, model: HashedModel, cut: (String) -> Map<Int, Int>) {
        val items = golden.getJSONArray(kind).let { a -> (0 until a.length()).map { a.getJSONObject(it) } }
        assertTrue(items.size >= atLeast)
        assertEquals(emptyList<String>(), items.filter { o ->
            val pieces = cut(o.getString("text"))
            pieces.entries.sumOf { it.key.toLong() * it.value } != o.getLong("pieces") || abs(model.score(pieces) - o.getDouble("prob")) > 1e-4
        }.map { it.getString("text") })
    }

    @Test fun linksScoreAsInTraining() = check("url", 300, HashedModel(File("src/main/assets/models/phish/url.bin").readBytes(), PhishTokens.URL_BUCKETS), PhishTokens::urlCounts)
    @Test fun messagesScoreAsInTraining() = check("message", 1000, ScamWordsTest.model) { PhishTokens.messageCounts(it, ScamWordsTest.popular) }
}
