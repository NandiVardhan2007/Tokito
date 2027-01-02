package com.teamtokito.tokito

import com.teamtokito.tokito.models.laya.LayaDecisionEngine
import com.teamtokito.tokito.models.laya.LayaQuestion
import com.teamtokito.tokito.models.laya.QuestionType
import com.teamtokito.tokito.security.Model2VecEmbedder
import com.teamtokito.tokito.security.PromptInjectionGuard
import com.teamtokito.tokito.services.ExtractionEngine
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.BeforeClass
import org.junit.Test
import java.io.File
import java.io.FileInputStream

class NotificationCapturePipelineTest {

    companion object {
        private lateinit var embedder: Model2VecEmbedder
        private lateinit var layaEngine: LayaDecisionEngine

        @BeforeClass
        @JvmStatic
        fun setUp() {
            val vocabFile = File("src/main/assets/models/m2v/m2v_vocab.txt")
            val weightsFile = File("src/main/assets/models/m2v/m2v_weights.bin")
            embedder = Model2VecEmbedder(FileInputStream(vocabFile), FileInputStream(weightsFile))
            layaEngine = LayaDecisionEngine(embedder)
        }
    }

    @Test
    fun testPipelineEnrichesValidTaskWithLayaDecisions() {
        val taskNotification = "Team project review slides deadline tomorrow at 5 PM."

        // 1. Guard passes
        assertFalse(PromptInjectionGuard.isAimedAtAssistants(taskNotification))

        // 2. LAYA decision engine classifies category & urgency
        val questions = listOf(
            LayaQuestion("category", QuestionType.CHOICE, options = listOf("work", "personal", "academic")),
            LayaQuestion("urgency", QuestionType.SCORE, options = listOf("low", "medium", "high"))
        )
        val layaDecisions = layaEngine.decide(taskNotification, questions)
        assertEquals("work", layaDecisions["category"]?.choice)

        // 3. Rule-based extraction extracts task and time
        val extracted = ExtractionEngine.ruleBased(taskNotification)
        assertTrue(extracted?.what?.isNotBlank() == true)
    }

    @Test
    fun musicPlayersAndProgressBarsAreNotMessages() {
        val isStatus = com.teamtokito.tokito.services.NotificationCaptureService.Companion::isStatus
        assertTrue("player with a session", isStatus(null, null, true))
        assertTrue("player style only", isStatus(null, "android.app.Notification\$MediaStyle", false))
        for (c in listOf("transport", "progress", "service")) assertTrue(c, isStatus(c, null, false))
        for (c in listOf(null, "msg", "email", "social", "promo")) assertFalse("$c", isStatus(c, "android.app.Notification\$MessagingStyle", false))
    }

    @Test
    fun aDetectedScamIsBlockedOrIgnoredFromTheAlertButtons() {
        val key = com.teamtokito.tokito.security.ThreatReview.senderKey("com.whatsapp", "  +91 98765 43210 ")
        assertEquals("com.whatsapp|+91 98765 43210", key)
        val ignored = com.teamtokito.tokito.security.ThreatReview.withTrust(org.json.JSONObject(), key)
        assertTrue("Ignore trusts the sender", com.teamtokito.tokito.security.ThreatReview.contains(ignored, "trusted", key))
        val blocked = com.teamtokito.tokito.security.ThreatReview.withBlock(ignored, key)
        assertTrue("Block marks the sender", com.teamtokito.tokito.security.ThreatReview.contains(blocked, "blocked", key))
        assertFalse("Block overrides a trust", com.teamtokito.tokito.security.ThreatReview.contains(blocked, "trusted", key))
    }
}
