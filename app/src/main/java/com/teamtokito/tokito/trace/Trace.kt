package com.teamtokito.tokito.trace

import android.content.Context
import android.os.Debug
import com.teamtokito.tokito.db.AppDatabase
import com.teamtokito.tokito.db.entities.TraceItem
import com.teamtokito.tokito.db.entities.TraceRule
import com.teamtokito.tokito.ml.PhishModel
import com.teamtokito.tokito.security.AuditLog
import com.teamtokito.tokito.security.LinkChecker
import com.teamtokito.tokito.security.LinkScanner
import com.teamtokito.tokito.sync.SyncCrypto
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

/** Tokito Trace: remembers what each scam pointed to, and shows which ones belong to the same campaign. */
object Trace {
    const val QR = "qr"
    const val LINK = "link"
    const val SHARED = "shared"
    private const val BLOCK = "block"
    private const val IGNORE = "ignore"
    private const val DAY = 24 * 3_600_000L

    data class State(val campaigns: List<Campaign> = emptyList(), val blocked: Set<Indicator> = emptySet())

    private val mutex = Mutex()
    // Asked for each time: a restored backup replaces the open database.
    private fun dao(context: Context) = AppDatabase.getDatabase(context).traceDao()
    private fun TraceItem.sighting() = Sighting(id, seenAt, source, score, flagged, indicators.lines().mapNotNullTo(LinkedHashSet(), Indicator::parse))
    private fun List<TraceRule>.having(rule: String) = filter { it.rule == rule }.mapNotNullTo(HashSet()) { Indicator.parse(it.indicator) }

    fun observe(context: Context): Flow<State> = combine(dao(context).observeItems(), dao(context).observeRules()) { items, rules ->
        State(CampaignGraph.campaigns(items.map { it.sighting() }, rules.having(IGNORE)), rules.having(BLOCK))
    }.flowOn(Dispatchers.Default)

    /** Adds what [text] points to and returns the campaign it belongs to, if any. The text itself is not kept. */
    suspend fun record(
        context: Context, text: String, source: String, score: Float, flagged: Boolean,
        sender: String = "", at: Long = System.currentTimeMillis()
    ): Campaign? = withContext(Dispatchers.Default) {
        val found = TraceExtractor.indicators("$text\n$sender")
        if (found.isEmpty()) return@withContext null
        mutex.withLock {
            val dao = dao(context)
            val items = dao.items()
            val print = fingerprint(source, sender, text)
            val known = items.firstOrNull {
                (it.fingerprint == print && at - it.seenAt < DAY) || isSameThing(source, found, it.source, it.sighting().indicators)
            }
            val id = if (known == null) {
                dao.insert(TraceItem(seenAt = at, source = source, score = score, flagged = flagged, indicators = found.joinToString("\n"), fingerprint = print))
            } else {
                val merged = known.copy(flagged = known.flagged || flagged, score = maxOf(known.score, score), indicators = (known.sighting().indicators + found).joinToString("\n"))
                if (merged != known) dao.update(merged)
                known.id
            }
            CampaignGraph.campaigns(dao.items().map { it.sighting() }, dao.rules().having(IGNORE)).firstOrNull { c -> c.sightings.any { it.id == id } }
        }
    }

    fun fingerprint(source: String, sender: String, text: String) = SyncCrypto.indicator("$source|$sender|$text")

    /** The user says this message was no scam: its number or site no longer links others to it. */
    suspend fun unflag(context: Context, fingerprint: String) = dao(context).unflag(fingerprint)

    /** Tapping a link from a message, or sharing that message, is the same scam again and not one more message. */
    internal fun isSameThing(source: String, found: Set<Indicator>, knownSource: String, known: Set<Indicator>): Boolean = when (source) {
        LINK -> known.containsAll(found)
        SHARED -> known.containsAll(found) || (knownSource == LINK && found.containsAll(known))
        else -> false
    }

    /** True when [text] contains a number, site or UPI ID the user blocked. */
    suspend fun isBlocked(context: Context, text: String): Boolean {
        val blocked = dao(context).rules().having(BLOCK)
        return blocked.isNotEmpty() && TraceExtractor.indicators(text).any { it in blocked }
    }

    suspend fun block(context: Context, campaign: Campaign) = setRule(context, campaign, BLOCK)

    /** The user says these are fine: they stop linking messages. */
    suspend fun ignore(context: Context, campaign: Campaign) = setRule(context, campaign, IGNORE)

    suspend fun clearRules(context: Context, campaign: Campaign) {
        dao(context).clearRules(campaign.indicators.map { it.toString() })
        AuditLog.record(context, "campaign.unblock", "ok", campaign.indicators.first().value)
    }

    private suspend fun setRule(context: Context, campaign: Campaign, rule: String) {
        dao(context).setRules(campaign.indicators.map { TraceRule(it.toString(), rule) })
        AuditLog.record(context, "campaign.$rule", "ok", campaign.indicators.first().value)
    }

    /** The scam check for text that did not come through a notification: its score, and whether it counts as a scam. */
    suspend fun judge(context: Context, text: String): Pair<Float, Boolean> = withContext(Dispatchers.Default) {
        val model = PhishModel.get(context)
        val message = model?.messageScore(text) ?: 0f
        val link = TraceExtractor.links(text).map { LinkChecker.check(context, it) }.maxByOrNull { it.localScore }
        val flagged = (model != null && message >= model.messageThreshold) || link?.level == LinkScanner.RiskLevel.DANGER
        maxOf(message, if (link?.level == LinkScanner.RiskLevel.DANGER) link.localScore / 100f else 0f).coerceAtMost(1f) to flagged
    }

    suspend fun prune(context: Context, now: Long = System.currentTimeMillis()) {
        dao(context).prune(now - 180 * DAY, now - 30 * DAY)
        dao(context).deleteSource("sample") // demo messages an earlier build could add
    }

    suspend fun clear(context: Context) { dao(context).deleteAllItems(); dao(context).deleteAllRules() }

    data class LoadResult(val messages: Int, val medianMs: Double, val slowestMs: Double, val totalMs: Double, val memoryMb: Int)

    /** Scores and links [n] generated messages one after another on this phone, to time it. Nothing is saved, and it never affects a verdict. */
    suspend fun loadTest(context: Context, n: Int = 500): LoadResult? = withContext(Dispatchers.Default) {
        val model = PhishModel.get(context) ?: return@withContext null
        val random = java.util.Random(7)
        val seen = ArrayList<Sighting>(n)
        val times = DoubleArray(n) { i ->
            val number = "90000%05d".format(random.nextInt(100))
            val text = when (i % 4) {
                0 -> "Your bank KYC expires today. Update at http://kyc-$i.example/login or call $number"
                1 -> "Parcel held at customs. Pay Rs ${random.nextInt(9000)} on $number"
                2 -> "Your order $i is out for delivery, track it at https://www.amazon.in/orders/$i"
                else -> "Are we still meeting at 6? Call me on $number"
            }
            val start = System.nanoTime()
            val score = maxOf(model.messageScore(text), TraceExtractor.links(text).maxOfOrNull(model::urlScore) ?: 0f)
            seen += Sighting(i.toLong(), i.toLong(), "", score, score >= model.messageThreshold, TraceExtractor.indicators(text))
            CampaignGraph.campaigns(seen)
            (System.nanoTime() - start) / 1e6
        }
        val total = times.sum()
        times.sort()
        LoadResult(n, times[n / 2], times[n - 1], total, (Debug.getPss() / 1024).toInt())
    }
}
