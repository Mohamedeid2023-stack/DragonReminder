package com.dragon.reminder.data

import androidx.room.Dao
import androidx.room.Entity
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.PrimaryKey
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

/** Result of a call the user made from the app. */
@Entity(tableName = "call_logs")
data class CallLog(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val clientId: Long? = null,
    val reminderId: Long? = null,
    val phone: String,
    val contactName: String? = null,
    /** [com.dragon.reminder.domain.CallOutcome] name. */
    val outcome: String,
    val notes: String = "",
    val at: Long = System.currentTimeMillis(),
    /** Time of the follow-up reminder created from this call, if any. */
    val followUpAt: Long? = null,
)

@Dao
interface CallLogDao {
    @Insert
    suspend fun insert(log: CallLog): Long

    @Query("SELECT * FROM call_logs WHERE clientId = :clientId ORDER BY at DESC")
    fun observeByClient(clientId: Long): Flow<List<CallLog>>

    @Query("SELECT * FROM call_logs ORDER BY at DESC")
    suspend fun getAll(): List<CallLog>

    @Query("DELETE FROM call_logs")
    suspend fun deleteAll()

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(items: List<CallLog>)

    @Query("UPDATE call_logs SET clientId = NULL WHERE clientId = :clientId")
    suspend fun unlinkClient(clientId: Long)
}
