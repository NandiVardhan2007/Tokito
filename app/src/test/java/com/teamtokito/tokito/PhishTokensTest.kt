package com.teamtokito.tokito

import com.teamtokito.tokito.ml.PhishTokens
import org.json.JSONObject
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.abs

/** The app's tokenizer must produce exactly the ids the Python training code produced (ml/out/golden.json). */
class PhishTokensTest {
    private val golden = JSONObject(javaClass.classLoader!!.getResource("phish_golden.json")!!.readText())

    private fun check(kind: String, field: String = "ids", tokenize: (String) -> IntArray) {
        val items = golden.getJSONArray(kind)
        assertTrue(items.length() > 0)
        for (i in 0 until items.length()) {
            val o = items.getJSONObject(i)
            val want = o.getJSONArray(field).let { a -> IntArray(a.length()) { a.getInt(it) } }
            assertArrayEquals("$kind: ${o.getString("text")}", want, tokenize(o.getString("text")))
        }
    }

    @Test fun urlIdsMatchTraining() = check("url", tokenize = PhishTokens::urlIds)
    @Test fun urlLettersMatchTraining() = check("url", "chars", PhishTokens::urlChars)
    @Test fun messagesScoreAsInTraining() {
        val items = golden.getJSONArray("message").let { a -> (0 until a.length()).map { a.getJSONObject(it) } }
        assertTrue(items.size > 1000)
        assertEquals(emptyList<String>(), items.filter { o ->
            val text = o.getString("text")
            PhishTokens.messageCounts(text, ScamWordsTest.popular).entries.sumOf { it.key.toLong() * it.value } != o.getLong("pieces") ||
                abs(ScamWordsTest.model.score(text) - o.getDouble("prob")) > 1e-4
        }.map { it.getString("text") })
    }
}
