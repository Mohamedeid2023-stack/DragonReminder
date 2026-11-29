package com.dragon.reminder.data

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface ReminderDao {
    @Query(
        "SELECT * FROM reminders ORDER BY " +
            "CASE WHEN snoozedUntil IS NULL THEN triggerAt ELSE snoozedUntil END ASC"
    )
    fun observeAll(): Flow<List<Reminder>>

    @Query("SELECT * FROM reminders WHERE id = :id")
    fun observe(id: Long): Flow<Reminder?>

    @Query("SELECT * FROM reminders WHERE id = :id")
    suspend fun get(id: Long): Reminder?

    @Query("SELECT * FROM reminders WHERE status = 'ACTIVE'")
    suspend fun getActive(): List<Reminder>

    @Query(
        "SELECT * FROM reminders WHERE clientId = :clientId ORDER BY " +
            "CASE WHEN snoozedUntil IS NULL THEN triggerAt ELSE snoozedUntil END DESC"
    )
    fun observeByClient(clientId: Long): Flow<List<Reminder>>

    @Query("UPDATE reminders SET clientId = NULL WHERE clientId = :clientId")
    suspend fun unlinkClient(clientId: Long)

    @Query("SELECT * FROM reminders")
    suspend fun getAll(): List<Reminder>

    @Query("SELECT * FROM reminders WHERE batchId = :batchId ORDER BY triggerAt ASC")
    fun observeByBatch(batchId: Long): Flow<List<Reminder>>

    @Query("SELECT * FROM reminders WHERE batchId = :batchId")
    suspend fun getByBatch(batchId: Long): List<Reminder>

    @Query("SELECT * FROM reminders WHERE type = 'VACCINATION' AND status = 'ACTIVE' ORDER BY triggerAt ASC")
    fun observeVaccinations(): Flow<List<Reminder>>

    @Query("SELECT * FROM reminders WHERE type = 'BIRTHDAY' ORDER BY triggerAt ASC")
    fun observeBirthdays(): Flow<List<Reminder>>

    @Query("DELETE FROM reminders")
    suspend fun deleteAll()

    @androidx.room.Insert(onConflict = androidx.room.OnConflictStrategy.REPLACE)
    suspend fun insertAll(items: List<Reminder>)

    @Insert
    suspend fun insert(reminder: Reminder): Long

    @Update
    suspend fun update(reminder: Reminder)

    @Query("DELETE FROM reminders WHERE id = :id")
    suspend fun delete(id: Long)
}
