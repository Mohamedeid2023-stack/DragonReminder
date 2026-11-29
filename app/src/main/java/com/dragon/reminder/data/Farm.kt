package com.dragon.reminder.data

import android.content.Context
import androidx.room.Dao
import androidx.room.Entity
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.Update
import com.dragon.reminder.domain.FarmSchedule
import com.dragon.reminder.domain.ReminderStatus
import com.dragon.reminder.domain.ReminderType
import com.dragon.reminder.domain.VaccineStep
import com.dragon.reminder.domain.VaccineSteps
import kotlinx.coroutines.flow.Flow

/** A flock / herd / batch on the farm. Day of arrival or hatching = age 0. */
@Entity(tableName = "farm_batches")
data class FarmBatch(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val animalType: String,
    val startEpochDay: Long,
    val count: Int? = null,
    val notes: String = "",
    val remindHour: Int = 8,
    val remindMinute: Int = 0,
    val preReminderMinutes: Int = 24 * 60,
    val createdAt: Long = System.currentTimeMillis(),
)

/** A reusable vaccination program (written by the user / his vet). */
@Entity(tableName = "vaccine_programs")
data class VaccineProgram(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val animalType: String,
    /** [VaccineSteps] text. */
    val steps: String,
    val createdAt: Long = System.currentTimeMillis(),
) {
    fun stepList(): List<VaccineStep> = VaccineSteps.decode(steps)
}

@Dao
interface FarmDao {
    @Query("SELECT * FROM farm_batches ORDER BY startEpochDay DESC")
    fun observeBatches(): Flow<List<FarmBatch>>

    @Query("SELECT * FROM farm_batches WHERE id = :id")
    fun observeBatch(id: Long): Flow<FarmBatch?>

    @Query("SELECT * FROM farm_batches WHERE id = :id")
    suspend fun getBatch(id: Long): FarmBatch?

    @Insert
    suspend fun insertBatch(b: FarmBatch): Long

    @Update
    suspend fun updateBatch(b: FarmBatch)

    @Query("DELETE FROM farm_batches WHERE id = :id")
    suspend fun deleteBatch(id: Long)

    @Query("SELECT * FROM vaccine_programs ORDER BY name COLLATE NOCASE")
    fun observePrograms(): Flow<List<VaccineProgram>>

    @Insert
    suspend fun insertProgram(p: VaccineProgram): Long

    @Query("DELETE FROM vaccine_programs WHERE id = :id")
    suspend fun deleteProgram(id: Long)

    // backup
    @Query("SELECT * FROM farm_batches")
    suspend fun allBatches(): List<FarmBatch>

    @Query("SELECT * FROM vaccine_programs")
    suspend fun allPrograms(): List<VaccineProgram>

    @Query("DELETE FROM farm_batches")
    suspend fun deleteAllBatches()

    @Query("DELETE FROM vaccine_programs")
    suspend fun deleteAllPrograms()

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertBatches(items: List<FarmBatch>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertPrograms(items: List<VaccineProgram>)
}

class FarmRepository(context: Context) {
    private val db = AppDatabase.get(context)
    private val dao = db.farmDao()
    private val reminders = ReminderRepository(context)

    fun observeBatches(): Flow<List<FarmBatch>> = dao.observeBatches()
    fun observeBatch(id: Long): Flow<FarmBatch?> = dao.observeBatch(id)
    fun observeBatchReminders(batchId: Long): Flow<List<Reminder>> = db.reminderDao().observeByBatch(batchId)
    fun observeAllVaccinations(): Flow<List<Reminder>> = db.reminderDao().observeVaccinations()
    fun observePrograms(): Flow<List<VaccineProgram>> = dao.observePrograms()
    suspend fun getBatch(id: Long): FarmBatch? = dao.getBatch(id)

    suspend fun saveProgram(name: String, animalType: String, steps: List<VaccineStep>): Long =
        dao.insertProgram(VaccineProgram(name = name, animalType = animalType, steps = VaccineSteps.encode(steps)))

    suspend fun deleteProgram(id: Long) = dao.deleteProgram(id)

    /**
     * Creates the batch and one alarm per vaccination. Vaccinations whose date already
     * passed (batch added mid-cycle) are stored as done so they don't ring.
     */
    suspend fun createBatch(batch: FarmBatch, steps: List<VaccineStep>): Long {
        val id = dao.insertBatch(batch)
        val saved = batch.copy(id = id)
        steps.filter { it.isValid }.forEach { addStep(saved, it) }
        return id
    }

    suspend fun addStep(batch: FarmBatch, step: VaccineStep): Long {
        val at = FarmSchedule.dueAt(batch.startEpochDay, step.dayAge, batch.remindHour, batch.remindMinute)
        val past = at <= System.currentTimeMillis()
        return reminders.save(
            Reminder(
                title = FarmSchedule.title(step),
                message = FarmSchedule.message(batch.name, step),
                triggerAt = at,
                type = ReminderType.VACCINATION.name,
                status = if (past) ReminderStatus.COMPLETED else ReminderStatus.ACTIVE,
                completedAt = if (past) at else null,
                preReminderMinutes = batch.preReminderMinutes,
                batchId = batch.id,
                batchDay = step.dayAge,
            )
        )
    }

    /** Saves batch changes and moves every pending vaccination to its new date/time. */
    suspend fun updateBatch(batch: FarmBatch) {
        dao.updateBatch(batch)
        db.reminderDao().getByBatch(batch.id).filter { it.isActive() }.forEach { r ->
            val day = r.batchDay ?: return@forEach
            val step = VaccineStep(day, r.title.removePrefix("💉 ").trim(), "")
            val method = r.message.substringAfter(" يوم • ", "").takeIf { r.message.contains(" يوم • ") }.orEmpty()
            reminders.save(
                r.copy(
                    triggerAt = FarmSchedule.dueAt(batch.startEpochDay, day, batch.remindHour, batch.remindMinute),
                    message = FarmSchedule.message(batch.name, step.copy(method = method)),
                    preReminderMinutes = batch.preReminderMinutes,
                    snoozedUntil = null,
                )
            )
        }
    }

    /** Deletes the batch and all its vaccination reminders (alarms cancelled). */
    suspend fun deleteBatch(id: Long) {
        db.reminderDao().getByBatch(id).forEach { reminders.delete(it.id) }
        dao.deleteBatch(id)
    }
}
