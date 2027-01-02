package com.teamtokito.tokito.services

import com.teamtokito.tokito.R
import com.teamtokito.tokito.ui.T
import android.app.Notification
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import android.util.Log
import com.teamtokito.tokito.TokitoApp
import com.teamtokito.tokito.db.CapturedEvent
import com.teamtokito.tokito.db.entities.NotificationEntity
import com.teamtokito.tokito.db.entities.Task
import com.teamtokito.tokito.security.LinkChecker
import com.teamtokito.tokito.security.LinkGuardNotifier
import com.teamtokito.tokito.security.LinkScanner
import com.teamtokito.tokito.trace.Trace
import com.teamtokito.tokito.trace.TraceExtractor
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/**
 * The notification listener that feeds Tokito.
 * Flow: SEE → PREPROCESS → CLASSIFY → EXTRACT → SCORE → DEDUP → STORE → ACT
 */
class NotificationCaptureService : NotificationListenerService() {

    // SupervisorJob: an exception while processing one notification must not cancel the
    // scope and silently stop all future captures (previous behaviour with a plain Job).
    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    // Serialises the duplicate check + insert: messaging apps post the same notification
    // twice within milliseconds, and two coroutines could both pass findDuplicate().
    private val dedupMutex = Mutex()

    override fun onDestroy() {
        serviceScope.cancel()
        super.onDestroy()
    }

    override fun onNotificationPosted(sbn: StatusBarNotification?) {
        super.onNotificationPosted(sbn)
        val notification = sbn?.notification ?: return
        val packageName = sbn.packageName

        if ((notification.flags and Notification.FLAG_ONGOING_EVENT) != 0 ||
            (notification.flags and Notification.FLAG_GROUP_SUMMARY) != 0
        ) {
            return
        }
        if (packageName == "android" || (packageName.startsWith("com.android.") && packageName != android.provider.Telephony.Sms.getDefaultSmsPackage(this))) {
            return
        }
        // Never process our own notifications (reminders would feed back into capture)
        if (packageName == applicationContext.packageName) {
            return
        }

        val extras = notification.extras
        if (isStatus(notification.category, extras.getString(Notification.EXTRA_TEMPLATE), extras.containsKey(Notification.EXTRA_MEDIA_SESSION))) return

        // getCharSequence: WhatsApp/Telegram post Spannable titles, for which getString() returns null.
        val title = extras.getCharSequence(Notification.EXTRA_TITLE)?.toString()?.trim().orEmpty()
        // Prefer BIG_TEXT: EXTRA_TEXT is often truncated for long messages
        val text = (extras.getCharSequence(Notification.EXTRA_BIG_TEXT)
            ?: extras.getCharSequence(Notification.EXTRA_TEXT))?.toString()?.trim()
        if (text.isNullOrBlank()) return
        val stranger = mayBeStranger(
            packageName == android.provider.Telephony.Sms.getDefaultSmsPackage(this) || packageName.startsWith("com.whatsapp"),
            isConversation(notification.category, extras.getString(Notification.EXTRA_TEMPLATE)), title
        )

        serviceScope.launch {
            try {
                processNotification(sbn.key, packageName, title, text, sbn.postTime, stranger)
            } catch (t: Throwable) {
                Log.e(TAG, "Capture failed for $packageName: ${t.message}", t)
            }
        }
    }

    private suspend fun processNotification(
        key: String,
        packageName: String,
        title: String,
        text: String,
        postTime: Long,
        stranger: Boolean
    ) {
        val app = application as TokitoApp

        val hash = DeduplicationEngine.generateHash(packageName, text)
        val cutoff = DeduplicationEngine.getDeduplicationCutoff()
        val notifId: Long = dedupMutex.withLock {
            val duplicate = app.database.notificationDao().findDuplicate(hash, cutoff)
            if (duplicate != null) {
                -1L
            } else {
                app.database.notificationDao().insertNotification(
                    NotificationEntity(
                        packageName = packageName,
                        postTime = System.currentTimeMillis(),
                        rawTitle = com.teamtokito.tokito.security.Privacy.storable(applicationContext, title),
                        rawText = com.teamtokito.tokito.security.Privacy.storable(applicationContext, text),
                        processed = false,
                        hash = hash
                    )
                )
            }
        }
        if (notifId < 0) {
            Log.d(TAG, "DEDUP: skipping duplicate from $packageName")
            return
        }
        Log.d(TAG, "Stored raw notification #$notifId from $packageName")

        val senderKey = com.teamtokito.tokito.security.ThreatReview.senderKey(packageName, title)
        val trustedSender = com.teamtokito.tokito.security.ThreatReview.isTrusted(applicationContext, senderKey)
        val blocked = !trustedSender && (com.teamtokito.tokito.security.ThreatReview.isBlocked(applicationContext, senderKey) ||
            Trace.isBlocked(applicationContext, "$text\n$title"))
        if (blocked) {
            cancelNotification(key)
            Trace.record(applicationContext, text, packageName, 1f, flagged = true, sender = title)
            com.teamtokito.tokito.security.AuditLog.record(applicationContext, "message.blocked", "ok", senderKey)
            app.database.notificationDao().markProcessed(notifId.toInt())
            return
        }

        // STEP 3.5: LinkGuard — scan any URLs in the message, warn on danger
        val choices = getSharedPreferences("tokito_prefs", 0)
        var dangerScore = 0
        if (!trustedSender && choices.getBoolean("check_notification_links", true)) try {
            for (url in TraceExtractor.links(text)) {
                // Fully on-device: no link is ever sent anywhere.
                val verdict = LinkChecker.check(applicationContext, url)
                if (verdict.level == LinkScanner.RiskLevel.DANGER) {
                    dangerScore = maxOf(dangerScore, verdict.localScore)
                    com.teamtokito.tokito.security.AuditLog.record(applicationContext, "threat.link", "flagged", verdict.host)
                    com.teamtokito.tokito.security.ThreatReview.flag(applicationContext, com.teamtokito.tokito.security.ThreatReview.Flag(
                        System.currentTimeMillis(), senderKey, title.ifBlank { packageName }, "link", com.teamtokito.tokito.sync.SyncCrypto.indicator(verdict.host), verdict.localScore))
                    LinkGuardNotifier.showDangerAlert(applicationContext, url, verdict)
                    Log.w(TAG, "LinkGuard flagged a dangerous link #${com.teamtokito.tokito.sync.SyncCrypto.indicator(verdict.host)} (score ${verdict.localScore})")
                }
            }
        } catch (e: Exception) {
            Log.w(TAG, "LinkGuard scan failed: ${e.message}")
        }

        // The wording check: the trained message model.
        val phishModel = if (trustedSender || com.teamtokito.tokito.security.ThreatReview.isFine(applicationContext, com.teamtokito.tokito.sync.SyncCrypto.indicator(text))) null else com.teamtokito.tokito.ml.PhishModel.get(applicationContext)
        val modelScore = phishModel?.messageScore(text) ?: 0f
        val modelFlag = phishModel != null && modelScore >= (if (stranger) phishModel.messageThreshold else phishModel.knownSenderThreshold)

        // Trace: which campaign does this belong to? Before the firewall below, which can end processing early.
        val campaign = if (trustedSender) null else {
            val score = maxOf(modelScore, dangerScore / 100f).coerceAtMost(1f)
            Trace.record(applicationContext, text, packageName, score, modelFlag || dangerScore > 0, sender = title)
        }
        if (campaign != null) com.teamtokito.tokito.security.ScamTextNotifier.showCampaign(applicationContext, campaign)

        // STEP 3.6: Text that gives orders to an AI never reaches ours
        if (com.teamtokito.tokito.security.PromptInjectionGuard.isAimedAtAssistants(text)) {
            Log.w(TAG, "PROMPT INJECTION BLOCKED")
            app.database.taskDao().insertTask(
                Task(
                    title = T.s(R.string.nt_pi_title),
                    description = "Adversarial exploit attempt detected from $packageName.\nIndicator: #${com.teamtokito.tokito.sync.SyncCrypto.indicator(text)}",
                    status = "pending",
                    priority = 2,
                    sourceType = "security_sentinel",
                    sourceId = notifId.toInt()
                )
            )
            app.database.notificationDao().markProcessed(notifId.toInt())
            return
        }

        // STEP 3.7: Scam wording found by the message model
        if (modelFlag) {
            Log.w(TAG, "SCAM WORDING DETECTED (score $modelScore)")
            val humanCategory = T.s(R.string.sc_coercion)
            com.teamtokito.tokito.security.ThreatReview.flag(applicationContext, com.teamtokito.tokito.security.ThreatReview.Flag(
                System.currentTimeMillis(), senderKey, title.ifBlank { packageName }, "message", com.teamtokito.tokito.sync.SyncCrypto.indicator(text), (modelScore * 100).toInt()))
            com.teamtokito.tokito.security.AuditLog.record(applicationContext, "threat.text", "flagged", com.teamtokito.tokito.sync.SyncCrypto.indicator(text))
            // The campaign alert already covers this message.
            if (campaign == null) com.teamtokito.tokito.security.ScamTextNotifier.show(applicationContext, senderKey, title.ifBlank { packageName }, humanCategory,
                text, Trace.fingerprint(packageName, title, text), notifId.toInt())
            Log.i(TAG, "scam alert shown ${System.currentTimeMillis() - postTime} ms after the notification was posted")
            app.database.taskDao().insertTask(
                Task(
                    title = T.s(R.string.nt_scam_title, humanCategory),
                    description = "Likely scam message in a notification from $packageName.\nScam score: ${(modelScore * 100).toInt()}%\nDo NOT send money or click unverified links.\n\nIndicator: #${com.teamtokito.tokito.sync.SyncCrypto.indicator(text)} (the message itself is not kept)",
                    status = "pending",
                    priority = 2,
                    sourceType = SCAM_TASK,
                    sourceId = notifId.toInt()
                )
            )
            app.database.notificationDao().markProcessed(notifId.toInt())
            return
        }

        // STEP 3: Cheap filter (regex-based pre-screening)
        if (!NotificationFilter.shouldProcess(text)) {
            Log.d(TAG, "SKIPPED by filter ($packageName)")
            app.database.notificationDao().markProcessed(notifId.toInt())
            return
        }
        Log.d(TAG, "PASSED FILTER ($packageName)")

        // STEP 4: LAYA Fast Decision Gating
        val layaQuestions = listOf(
            com.teamtokito.tokito.models.laya.LayaQuestion(
                id = "category",
                type = com.teamtokito.tokito.models.laya.QuestionType.CHOICE,
                instructions = "What is the primary category?",
                options = listOf("work", "personal", "academic")
            ),
            com.teamtokito.tokito.models.laya.LayaQuestion(
                id = "urgency",
                type = com.teamtokito.tokito.models.laya.QuestionType.SCORE,
                instructions = "What is the urgency of this commitment?",
                options = listOf("low", "medium", "high")
            )
        )
        val layaDecisions = app.layaDecisionEngine?.decide(text, layaQuestions)

        // Use the rule-based fallback if the engine is unavailable so notifications are never parked.
        if (!choices.getBoolean("watch_deadlines", true)) { app.database.notificationDao().markProcessed(notifId.toInt()); return }
        val engine = app.extractionEngine
        var extracted = engine?.extract(text) ?: ExtractionEngine.ruleBased(text)

        // If rule-based extraction missed category or urgency, refine with LAYA calibrated predictions
        if (extracted != null && layaDecisions != null) {
            val layaCat = layaDecisions["category"]?.choice?.replaceFirstChar { it.uppercase() }
            val layaUrg = layaDecisions["urgency"]?.choice?.replaceFirstChar { it.uppercase() }
            extracted = extracted.copy(
                category = if (extracted.category.isBlank() || extracted.category == "Personal") (layaCat ?: extracted.category) else extracted.category,
                urgency = if (extracted.urgency.isBlank() || extracted.urgency == "Medium") (layaUrg ?: extracted.urgency) else extracted.urgency
            )
        }

        // STEP 6: Only save as task if extraction found something actionable
        if (extracted != null && extracted.what.isNotBlank()) {
            // STEP 7: Importance scoring
            val importanceScore = ImportanceScorer.score(
                extractedWhat = extracted.what,
                extractedWhen = extracted.whenTime,
                urgency = extracted.urgency,
                category = extracted.category,
                rawText = text
            )
            val priority = ImportanceScorer.toPriority(importanceScore)
            Log.d(TAG, "Extracted a commitment | Score: $importanceScore | Priority: $priority")

            // STEP 8: Save to events table with priority (blank fields are stored as null)
            val eventId = app.database.eventDao().insertEvent(
                CapturedEvent(
                    sourceApp = packageName,
                    rawText = com.teamtokito.tokito.security.Privacy.storable(applicationContext, text),
                    extractedWhat = extracted.what,
                    extractedWhen = extracted.whenTime.ifBlank { null },
                    extractedWho = extracted.who.ifBlank { null },
                    category = extracted.category,
                    urgency = extracted.urgency,
                    status = "extracted",
                    timestamp = System.currentTimeMillis()
                )
            )

            app.database.taskDao().insertTask(
                Task(
                    title = extracted.what,
                    description = "Source: $packageName\nDetails: ${com.teamtokito.tokito.security.Privacy.storable(applicationContext, text.take(500)).ifBlank { extracted.what }}\nWhen: ${extracted.whenTime.ifBlank { "unspecified" }}\nCategory: ${extracted.category}",
                    status = "pending",
                    priority = priority,
                    sourceType = "notification",
                    sourceId = notifId.toInt()
                )
            )

            app.database.notificationDao().markProcessed(notifId.toInt())
            Log.d(TAG, "Saved event #$eventId, notification #$notifId marked processed")
        } else {
            Log.d(TAG, "Not a task. Skipping event creation.")
            app.database.notificationDao().markProcessed(notifId.toInt())
        }
    }

    internal companion object {
        private const val TAG = "TokitoCapture"
        const val SCAM_TASK = "cyber_sentinel"

        /** A message someone wrote: chat, SMS and mail apps mark these for Android. Everything else is the app speaking for itself. */
        fun isConversation(category: String?, template: String?): Boolean =
            category == Notification.CATEGORY_MESSAGE || category == Notification.CATEGORY_EMAIL || template?.endsWith("MessagingStyle") == true

        /**
         * Whether someone unknown may have written this. SMS and WhatsApp show a saved contact by name, a company by its registered
         * sender (VM-SWIGGY) and a stranger by number or "~name"; other chat apps show a name for everyone.
         */
        fun mayBeStranger(showsNumbers: Boolean, isConversation: Boolean, title: String): Boolean =
            if (showsNumbers) title.isBlank() || '~' in title || title.count(Char::isDigit) >= 7 else isConversation

        /** A music player, download or background service: a status, not a message from anyone. */
        fun isStatus(category: String?, template: String?, hasMediaSession: Boolean): Boolean =
            hasMediaSession || template?.contains("Media") == true ||
                category in setOf(Notification.CATEGORY_TRANSPORT, Notification.CATEGORY_PROGRESS, Notification.CATEGORY_SERVICE)
    }
}
