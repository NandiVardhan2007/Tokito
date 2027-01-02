package com.teamtokito.tokito.db.dao

import androidx.room.*
import com.teamtokito.tokito.db.entities.TraceItem
import com.teamtokito.tokito.db.entities.TraceRule
import kotlinx.coroutines.flow.Flow

@Dao
interface TraceDao {
    // shortcut: links the newest 2,000 sightings, raise it if a phone ever holds more within the retention window
    @Query("SELECT * FROM trace_items ORDER BY seenAt DESC LIMIT 2000")
    suspend fun items(): List<TraceItem>

    @Query("SELECT * FROM trace_items ORDER BY seenAt DESC LIMIT 2000")
    fun observeItems(): Flow<List<TraceItem>>

    @Query("SELECT * FROM trace_rules")
    suspend fun rules(): List<TraceRule>

    @Query("SELECT * FROM trace_rules")
    fun observeRules(): Flow<List<TraceRule>>

    @Insert
    suspend fun insert(item: TraceItem): Long

    @Update
    suspend fun update(item: TraceItem)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun setRules(rules: List<TraceRule>)

    @Query("DELETE FROM trace_rules WHERE indicator IN (:indicators)")
    suspend fun clearRules(indicators: List<String>)

    @Query("DELETE FROM trace_items WHERE seenAt < :flaggedBefore OR (flagged = 0 AND seenAt < :otherBefore)")
    suspend fun prune(flaggedBefore: Long, otherBefore: Long)

    @Query("UPDATE trace_items SET flagged = 0, score = 0 WHERE fingerprint = :fingerprint")
    suspend fun unflag(fingerprint: String)

    @Query("DELETE FROM trace_items WHERE source = :source")
    suspend fun deleteSource(source: String)

    @Query("DELETE FROM trace_items")
    suspend fun deleteAllItems()

    @Query("DELETE FROM trace_rules")
    suspend fun deleteAllRules()
}
