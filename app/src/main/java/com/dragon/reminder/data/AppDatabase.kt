package com.dragon.reminder.data

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

@Database(
    entities = [Reminder::class, Client::class, CallLog::class, FarmBatch::class, VaccineProgram::class],
    version = 4,
    exportSchema = false,
)
abstract class AppDatabase : RoomDatabase() {
    abstract fun reminderDao(): ReminderDao
    abstract fun clientDao(): ClientDao
    abstract fun callLogDao(): CallLogDao
    abstract fun farmDao(): FarmDao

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

        /** v2 -> v3: call outcome log. */
        val MIGRATION_2_3 = object : Migration(2, 3) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    "CREATE TABLE IF NOT EXISTS `call_logs` (" +
                        "`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, " +
                        "`clientId` INTEGER, " +
                        "`reminderId` INTEGER, " +
                        "`phone` TEXT NOT NULL, " +
                        "`contactName` TEXT, " +
                        "`outcome` TEXT NOT NULL, " +
                        "`notes` TEXT NOT NULL, " +
                        "`at` INTEGER NOT NULL, " +
                        "`followUpAt` INTEGER)"
                )
            }
        }

        /** v3 -> v4: farm vaccinations + birthdays. */
        val MIGRATION_3_4 = object : Migration(3, 4) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE `reminders` ADD COLUMN `batchId` INTEGER")
                db.execSQL("ALTER TABLE `reminders` ADD COLUMN `batchDay` INTEGER")
                db.execSQL("ALTER TABLE `reminders` ADD COLUMN `birthYear` INTEGER")
                db.execSQL(
                    "CREATE TABLE IF NOT EXISTS `farm_batches` (" +
                        "`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, " +
                        "`name` TEXT NOT NULL, " +
                        "`animalType` TEXT NOT NULL, " +
                        "`startEpochDay` INTEGER NOT NULL, " +
                        "`count` INTEGER, " +
                        "`notes` TEXT NOT NULL, " +
                        "`remindHour` INTEGER NOT NULL, " +
                        "`remindMinute` INTEGER NOT NULL, " +
                        "`preReminderMinutes` INTEGER NOT NULL, " +
                        "`createdAt` INTEGER NOT NULL)"
                )
                db.execSQL(
                    "CREATE TABLE IF NOT EXISTS `vaccine_programs` (" +
                        "`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, " +
                        "`name` TEXT NOT NULL, " +
                        "`animalType` TEXT NOT NULL, " +
                        "`steps` TEXT NOT NULL, " +
                        "`createdAt` INTEGER NOT NULL)"
                )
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
                .addMigrations(MIGRATION_1_2, MIGRATION_2_3, MIGRATION_3_4)
                .build()
    }
}
