package com.dragon.reminder

import android.content.Context
import android.database.sqlite.SQLiteDatabase
import androidx.test.core.app.ApplicationProvider
import com.dragon.reminder.data.AppDatabase
import com.dragon.reminder.data.Client
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * Creates a database exactly as version 1 of the app did, then opens it with the current
 * Room schema. Room validates every column after migrating, so any mistake in
 * MIGRATION_1_2 makes this test fail instead of crashing the app on the user's phone.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class MigrationTest {

    private val v1Schema =
        "CREATE TABLE IF NOT EXISTS `reminders` (" +
            "`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `title` TEXT NOT NULL, " +
            "`message` TEXT NOT NULL, `phone` TEXT, `triggerAt` INTEGER NOT NULL, " +
            "`type` TEXT NOT NULL, `repeat` TEXT NOT NULL, `soundUri` TEXT, `soundName` TEXT, " +
            "`snoozeMinutes` INTEGER NOT NULL, `status` TEXT NOT NULL, `snoozedUntil` INTEGER, " +
            "`createdAt` INTEGER NOT NULL, `completedAt` INTEGER)"

    @Test
    fun migrate1to2KeepsExistingReminders() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val name = "migration-test.db"
        context.deleteDatabase(name)
        val file = context.getDatabasePath(name)
        file.parentFile?.mkdirs()

        SQLiteDatabase.openOrCreateDatabase(file, null).use { db ->
            db.execSQL(v1Schema)
            db.execSQL(
                "INSERT INTO reminders (title, message, phone, triggerAt, type, repeat, soundUri, " +
                    "soundName, snoozeMinutes, status, snoozedUntil, createdAt, completedAt) VALUES " +
                    "('موعد قديم', 'تفاصيل', '01001234567', 4102444800000, 'COLLECTION', 'MONTHLY', " +
                    "NULL, NULL, 10, 'ACTIVE', NULL, 1, NULL)"
            )
            db.version = 1
        }

        val room = AppDatabase.build(context, name)
        runBlocking {
            val active = room.reminderDao().getActive()
            assertEquals(1, active.size)
            val old = active.first()
            assertEquals("موعد قديم", old.title)
            assertEquals("01001234567", old.phone)
            assertEquals(10, old.snoozeMinutes)
            assertEquals(0, old.preReminderMinutes)
            assertNull(old.clientId)
            assertNull(old.amount)

            val clientId = room.clientDao().insert(Client(name = "أحمد", phone = "01001234567"))
            room.reminderDao().update(old.copy(clientId = clientId, amount = 1500.0, preReminderMinutes = 60))
            val updated = room.reminderDao().get(old.id)!!
            assertEquals(clientId, updated.clientId)
            assertEquals(1500.0, updated.amount)
            assertEquals(60, updated.preReminderMinutes)
        }
        room.close()
    }
}
