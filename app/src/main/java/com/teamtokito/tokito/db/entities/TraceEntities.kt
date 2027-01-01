package com.teamtokito.tokito.db.entities

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

/** One sighting in the campaign graph: numbers, sites and times. The message text is never stored. */
@Entity(tableName = "trace_items", indices = [Index("seenAt")])
data class TraceItem(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val seenAt: Long,
    /** A package name, or one of Trace.QR, Trace.LINK, Trace.SHARED. */
    val source: String,
    val score: Float,
    val flagged: Boolean,
    /** Newline-separated `KIND|value`. */
    val indicators: String,
    /** Short hash of sender and text, so a re-posted notification is not counted twice. */
    val fingerprint: String
)

/** What the user decided about a number, site or UPI ID: `block`, or `ignore` when we were wrong. */
@Entity(tableName = "trace_rules")
data class TraceRule(@PrimaryKey val indicator: String, val rule: String)
