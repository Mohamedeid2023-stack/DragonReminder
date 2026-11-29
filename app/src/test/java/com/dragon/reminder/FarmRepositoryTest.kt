package com.dragon.reminder

import androidx.test.core.app.ApplicationProvider
import com.dragon.reminder.data.AppDatabase
import com.dragon.reminder.data.FarmBatch
import com.dragon.reminder.domain.FarmSchedule
import com.dragon.reminder.domain.ReminderStatus
import com.dragon.reminder.domain.VaccineStep
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.time.LocalDate

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class FarmRepositoryTest {

    @Test
    fun batchLifecycle() = runBlocking {
        val app = ApplicationProvider.getApplicationContext<DragonApp>()
        val dao = AppDatabase.get(app).reminderDao()
        // Batch started 10 days ago: day-7 vaccine is past, day-14 and day-21 are upcoming.
        val start = LocalDate.now().minusDays(10).toEpochDay()
        val batch = FarmBatch(name = "عنبر 1", animalType = "BROILER", startEpochDay = start, remindHour = 9, remindMinute = 0)
        val id = app.farm.createBatch(
            batch,
            listOf(VaccineStep(7, "هتشنر", "تقطير"), VaccineStep(14, "جمبورو", "مياه"), VaccineStep(21, "لاسوتا")),
        )
        val created = dao.getByBatch(id).sortedBy { it.batchDay }
        assertEquals(listOf(7, 14, 21), created.map { it.batchDay })
        assertEquals(ReminderStatus.COMPLETED, created[0].status)
        assertEquals(ReminderStatus.ACTIVE, created[1].status)
        assertEquals(FarmSchedule.dueAt(start, 14, 9, 0), created[1].triggerAt)
        assertEquals("عنبر 1 • عمر 14 يوم • مياه", created[1].message)

        // Move the batch start one day later and change the time: pending ones follow.
        val moved = app.farm.getBatch(id)!!.copy(name = "عنبر A", startEpochDay = start + 1, remindHour = 7)
        app.farm.updateBatch(moved)
        val after = dao.getByBatch(id).sortedBy { it.batchDay }
        assertEquals(FarmSchedule.dueAt(start + 1, 14, 7, 0), after[1].triggerAt)
        assertEquals("عنبر A • عمر 14 يوم • مياه", after[1].message)
        assertEquals(created[0].triggerAt, after[0].triggerAt) // already done: untouched

        app.farm.deleteBatch(id)
        assertEquals(0, dao.getByBatch(id).size)
        assertNull(app.farm.getBatch(id))
    }
}
