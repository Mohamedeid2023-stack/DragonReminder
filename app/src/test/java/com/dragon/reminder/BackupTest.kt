package com.dragon.reminder

import androidx.test.core.app.ApplicationProvider
import com.dragon.reminder.data.BackupCodec
import com.dragon.reminder.data.BackupData
import com.dragon.reminder.data.BackupFormatException
import com.dragon.reminder.data.CallLog
import com.dragon.reminder.data.Client
import com.dragon.reminder.data.FarmBatch
import com.dragon.reminder.data.VaccineProgram
import com.dragon.reminder.data.Reminder
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class BackupTest {

    private fun sample(): BackupData {
        val future = System.currentTimeMillis() + 86_400_000L
        return BackupData(
            exportedAt = 123L,
            clients = listOf(
                Client(id = 5, name = "أحمد محمود", phone = "01001234567", notes = "شركة النور", createdAt = 1L),
                Client(id = 6, name = "سارة", phone = null, notes = "", createdAt = 2L),
            ),
            reminders = listOf(
                Reminder(
                    id = 9, title = "تحصيل إيجار", message = "الشهر الحالي", phone = "01001234567",
                    triggerAt = future, type = "COLLECTION", repeat = "MONTHLY", soundUri = null,
                    soundName = "صوت التنين", snoozeMinutes = 10, status = "ACTIVE", snoozedUntil = null,
                    createdAt = 3L, completedAt = null, clientId = 5, amount = 1500.5,
                    collectedAmount = null, collectedAt = null, whatsappMessage = "مرحباً {الاسم}",
                    preReminderMinutes = 60,
                ),
                Reminder(
                    id = 11, title = "💉 هتشنر", triggerAt = future, type = "VACCINATION", createdAt = 5L,
                    batchId = 2, batchDay = 7, preReminderMinutes = 1440,
                ),
                Reminder(
                    id = 12, title = "أمي", triggerAt = future, type = "BIRTHDAY", repeat = "YEARLY",
                    createdAt = 6L, birthYear = 1965,
                ),
                Reminder(
                    id = 10, title = "قديم", triggerAt = 1000L, status = "COMPLETED", completedAt = 2000L,
                    createdAt = 4L, amount = 300.0, collectedAmount = 300.0, collectedAt = 2000L, clientId = 6,
                ),
            ),
            calls = listOf(
                CallLog(id = 3, clientId = 5, reminderId = 9, phone = "01001234567", contactName = "أحمد محمود",
                    outcome = "NO_ANSWER", notes = "مشغول", at = 5L, followUpAt = 6L),
            ),
            batches = listOf(
                FarmBatch(id = 2, name = "عنبر 1", animalType = "BROILER", startEpochDay = 20_000L, count = 5000,
                    notes = "كتكوت أبيض", remindHour = 8, remindMinute = 30, preReminderMinutes = 1440, createdAt = 7L),
            ),
            programs = listOf(
                VaccineProgram(id = 4, name = "برنامج الطبيب", animalType = "BROILER",
                    steps = "7\tهتشنر\tتقطير\n14\tجمبورو\tمياه الشرب", createdAt = 8L),
            ),
        )
    }

    @Test
    fun encodeDecodeIsLossless() {
        val data = sample()
        assertEquals(data, BackupCodec.decode(BackupCodec.encode(data)))
    }

    @Test
    fun restoreReplacesDatabase() = runBlocking {
        val app = ApplicationProvider.getApplicationContext<DragonApp>()
        val data = BackupCodec.decode(BackupCodec.encode(sample()))
        app.clients.save(Client(name = "سيُحذف"))
        app.backup.restore(data)
        val snap = app.backup.snapshot()
        assertEquals(data.clients.sortedBy { it.id }, snap.clients.sortedBy { it.id })
        assertEquals(data.reminders.sortedBy { it.id }, snap.reminders.sortedBy { it.id })
        assertEquals(data.calls, snap.calls)
        assertEquals(data.batches, snap.batches)
        assertEquals(data.programs, snap.programs)
    }

    @Test(expected = BackupFormatException::class)
    fun rejectsForeignFile() {
        BackupCodec.decode("""{"app":"SomethingElse","format":1}""")
    }

    @Test(expected = BackupFormatException::class)
    fun rejectsGarbage() {
        BackupCodec.decode("not json at all")
    }
}
