package com.dragon.reminder.data

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

@Database(entities = [Reminder::class, Client::class], version = 2, exportSchema = false)
abstract class AppDatabase : RoomDatabase() {
    abstract fun reminderDao(): ReminderDao
    abstract fun clientDao(): ClientDao

    companion object {
        const val NAME = "dragon_reminder.db"

        /** v1 -> v2: clients table + client/amount/WhatsApp/pre-reminder columns. Keeps all reminders. */
        val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    "CREATE TABLE IF NOT EXISTS `clients` (" +
                        "`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, " +
                        "`name` TEXT NOT NULL, " +
                        "`phone` TEXT, " +
                        "`notes` TEXT NOT NULL, " +
                        "`createdAt` INTEGER NOT NULL)"
                )
                db.execSQL("ALTER TABLE `reminders` ADD COLUMN `clientId` INTEGER")
                db.execSQL("ALTER TABLE `reminders` ADD COLUMN `amount` REAL")
                db.execSQL("ALTER TABLE `reminders` ADD COLUMN `collectedAmount` REAL")
                db.execSQL("ALTER TABLE `reminders` ADD COLUMN `collectedAt` INTEGER")
                db.execSQL("ALTER TABLE `reminders` ADD COLUMN `whatsappMessage` TEXT")
                db.execSQL("ALTER TABLE `reminders` ADD COLUMN `preReminderMinutes` INTEGER NOT NULL DEFAULT 0")
            }
        }

        @Volatile
        private var instance: AppDatabase? = null

        fun get(context: Context): AppDatabase =
            instance ?: synchronized(this) {
                instance ?: build(context.applicationContext, NAME).also { instance = it }
            }

        fun build(context: Context, name: String): AppDatabase =
            Room.databaseBuilder(context, AppDatabase::class.java, name)
                .addMigrations(MIGRATION_1_2)
                .build()
    }
}
