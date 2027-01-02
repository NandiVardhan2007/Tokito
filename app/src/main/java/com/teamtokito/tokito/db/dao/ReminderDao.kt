package com.teamtokito.tokito.db.dao

import androidx.room.Dao
import kotlinx.coroutines.flow.Flow
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import com.teamtokito.tokito.db.entities.Reminder

/** A reminder as the calendar shows it. */
data class ReminderTime(val taskId: Int, val time: Long, val title: String)

@Dao
interface ReminderDao {
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertReminder(reminder: Reminder)

    @Query("SELECT * FROM reminders WHERE triggerTime > :now ORDER BY triggerTime ASC")
    suspend fun getUpcoming(now: Long): List<Reminder>

    @Query("SELECT reminders.taskId, reminders.triggerTime AS time, tasks.title FROM reminders JOIN tasks ON tasks.id = reminders.taskId WHERE triggerTime >= :from AND triggerTime < :until ORDER BY triggerTime")
    fun observeBetween(from: Long, until: Long): Flow<List<ReminderTime>>

    @Query("SELECT reminders.* FROM reminders JOIN tasks ON tasks.id = reminders.taskId WHERE tasks.sourceType = 'email' AND tasks.title = :title ORDER BY tasks.id DESC LIMIT 1")
    suspend fun forEmailTask(title: String): Reminder?

    @Query("DELETE FROM reminders WHERE taskId = :taskId")
    suspend fun deleteByTaskId(taskId: Int)

    @Query("DELETE FROM reminders")
    suspend fun deleteAll()
}
