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
    fun aRideUpdateIsTheAppSpeakingAndAChatIsAPerson() {
        val isConversation = com.teamtokito.tokito.services.NotificationCaptureService.Companion::isConversation
        assertTrue("chat", isConversation("msg", null))
        assertTrue("mail", isConversation("email", "android.app.Notification\$BigTextStyle"))
        assertTrue("chat without a category", isConversation(null, "android.app.Notification\$MessagingStyle"))
        for (c in listOf(null, "social", "promo", "status", "transport", "recommendation")) assertFalse("$c", isConversation(c, "android.app.Notification\$BigTextStyle"))
    }

    @Test
    fun aNumberIsAStrangerAndARegisteredSenderIsNot() {
        val stranger = com.teamtokito.tokito.services.NotificationCaptureService.Companion::mayBeStranger
        for (t in listOf("+91 98480 12345", "9848012345", "~ Priya", "Flat 204 owners: +91 90000 12345", "")) assertTrue(t, stranger(true, true, t))
        for (t in listOf("JD-HDFCBK-S", "VM-SWIGGY", "56161", "Amma", "Nithin 2")) assertFalse(t, stranger(true, true, t))
        assertTrue("other chat apps show a name for everyone", stranger(false, true, "nithin.k"))
        assertFalse("an app speaking for itself", stranger(false, false, "Rapido"))
    }

    @Test
    fun aWrongWarningForgivesTheMessageAndNotTheSender() {
        val review = com.teamtokito.tokito.security.ThreatReview
        fun state() = org.json.JSONObject("""{"flags":[{"key":"app|ravi","ind":"aa"},{"key":"app|ravi","ind":"bb"}]}""")
        val quiet = review.withFalseAlarm(state(), "aa", null)
        assertEquals(1, quiet.getJSONArray("flags").length())
        assertTrue(review.contains(quiet, "fine", "aa"))
        assertFalse("the sender is not trusted", review.contains(quiet, "trusted", "app|ravi"))
        assertFalse("nothing is saved without consent", quiet.has("saved"))
        val saving = review.withFalseAlarm(review.withFalseAlarm(state(), "aa", "Call 98765 43210\nat ९ pm"), "aa", "Call 98765 43210\nat ९ pm")
        assertEquals("""["Call 00000 00000 at 0 pm"]""", saving.getJSONArray("saved").toString())
        assertEquals(1, saving.getJSONArray("fine").length())
        assertEquals(0, review.without(saving, "saved", "Call 00000 00000 at 0 pm").getJSONArray("saved").length())
    }

    @Test
    fun aDetectedScamIsBlockedOrIgnoredFromTheAlertButtons() {
        val key = com.teamtokito.tokito.security.ThreatReview.senderKey("com.whatsapp", "  +91 98765 43210 ")
        assertEquals("com.whatsapp|+91 98765 43210", key)
        val ignored = com.teamtokito.tokito.security.ThreatReview.withTrust(org.json.JSONObject(), key)
        assertTrue("Trust trusts the sender", com.teamtokito.tokito.security.ThreatReview.contains(ignored, "trusted", key))
        val blocked = com.teamtokito.tokito.security.ThreatReview.withBlock(ignored, key)
        assertTrue("Block marks the sender", com.teamtokito.tokito.security.ThreatReview.contains(blocked, "blocked", key))
        assertFalse("Block overrides a trust", com.teamtokito.tokito.security.ThreatReview.contains(blocked, "trusted", key))
        assertFalse("Trust lifts a block", com.teamtokito.tokito.security.ThreatReview.contains(com.teamtokito.tokito.security.ThreatReview.withTrust(blocked, key), "blocked", key))
    }
}
