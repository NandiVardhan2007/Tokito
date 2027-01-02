package com.teamtokito.tokito

import android.database.sqlite.SQLiteDatabase
import androidx.room.Room
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.teamtokito.tokito.db.AppDatabase
import com.teamtokito.tokito.db.entities.TraceItem
import com.teamtokito.tokito.ml.PhishModel
import com.teamtokito.tokito.security.LinkChecker
import com.teamtokito.tokito.security.LinkScanner
import com.teamtokito.tokito.trace.Trace
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

/** What the JVM tests cannot reach: the real models, the encrypted database and the installed permissions. */
@RunWith(AndroidJUnit4::class)
class TraceDeviceTest {
    private val TEST = "trace-test"
    private val context = InstrumentationRegistry.getInstrumentation().targetContext

    @After fun cleanUp() = runBlocking { AppDatabase.getDatabase(context).traceDao().deleteSource(TEST) }


    @Test fun linkedScamsBecomeOneCampaignAndBlockTogether() = runBlocking {
        for (text in listOf(
            "Your bank KYC expires today. Your account will be blocked. Call 90000 00001 now.",
            "Parcel held at customs. Pay the fine today at http://kyc-help.example/pay or it will be returned.",
            "Refund ready. Claim it now at http://kyc-help.example/refund or call support on +91 90000 00001"
        )) Trace.judge(context, text).let { (score, flagged) -> Trace.record(context, text, TEST, score, flagged) }
        val campaign = Trace.observe(context).first().campaigns.single { c -> c.sightings.any { it.source == TEST } }
        assertEquals(3, campaign.sightings.count { it.source == TEST })
        assertTrue(campaign.evidence.keys.map { it.value }.containsAll(listOf("9000000001", "kyc-help.example")))
        try {
            Trace.block(context, campaign)
            assertTrue(Trace.isBlocked(context, "New offer! Call +91 90000 00001"))
            assertEquals(LinkScanner.RiskLevel.DANGER, LinkChecker.check(context, "https://kyc-help.example/new").level)
            assertFalse(Trace.isBlocked(context, "Lunch? Call 90000 00002"))
        } finally { Trace.clearRules(context, campaign) }
        assertFalse(Trace.isBlocked(context, "Call +91 90000 00001"))
    }

    @Test fun modelSeparatesOrdinaryMessagesFromScams() {
        val model = PhishModel.get(context)!!
        for (t in listOf("Are we still meeting at 6? Call me on 90000 00003", "Your Swiggy order has been delivered. Enjoy your meal!", "Mum said dinner is at 8, don't be late"))
            assertTrue(t, model.messageScore(t) < model.messageThreshold)
        for (t in listOf("Dear customer your SBI account will be blocked today. Update PAN and KYC now", "You have won Rs 25,00,000 in lottery. Send your bank details to claim"))
            assertTrue(t, model.messageScore(t) >= model.messageThreshold)
    }

    /** ScamWordsTest checks more on a computer; this is the same model through Android's own text patterns. */
    @Test fun ordinaryAppAlertsAreNotScams() {
        val model = PhishModel.get(context)!!
        val rows = InstrumentationRegistry.getInstrumentation().context.assets.open("app_alerts.tsv").bufferedReader().readLines().map { it.split("\t") }
        val (scams, fine) = rows.partition { it[0] == "scam" }
        assertEquals(emptyList<String>(), fine.map { it[1] }.filter { model.messageScore(it) >= model.appThreshold })
        assertTrue(fine.count { model.messageScore(it[1]) >= model.messageThreshold } <= fine.size / 100)
        assertTrue(scams.count { model.messageScore(it[1]) >= model.messageThreshold } >= scams.size * 2 / 3)
    }

    @Test fun fiveHundredMessagesRunToTheEnd() = runBlocking {
        val r = Trace.loadTest(context)!!
        android.util.Log.i("TraceLoad", r.toString())
        assertEquals(500, r.messages)
    }

    @Test fun upgradeFromVersion10AddsTheGraphAndKeepsData() = runBlocking {
        val name = "trace-migration-test.db"
        fun open() = Room.databaseBuilder(context, AppDatabase::class.java, name).addMigrations(AppDatabase.MIGRATION_10_11).build()
        context.deleteDatabase(name)
        try {
            open().apply { memoryDao().insertMemory(com.teamtokito.tokito.db.entities.Memory(key = "k", value = "v", category = "c")) }.close()
            SQLiteDatabase.openDatabase(context.getDatabasePath(name).path, null, SQLiteDatabase.OPEN_READWRITE).use {
                it.execSQL("DROP TABLE trace_items"); it.execSQL("DROP TABLE trace_rules"); it.version = 10
            }
            val db = open() // Room checks the migrated tables against the entities here
            try {
                db.traceDao().insert(TraceItem(seenAt = 1, source = "s", score = 1f, flagged = true, indicators = "PHONE|1", fingerprint = "f"))
                assertEquals(1, db.traceDao().items().size)
                assertEquals("v", db.memoryDao().findMemory("k", "c")?.value)
            } finally { db.close() }
        } finally { context.deleteDatabase(name) }
    }
}
