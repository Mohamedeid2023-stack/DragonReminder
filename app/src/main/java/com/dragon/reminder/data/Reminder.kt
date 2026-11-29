package com.dragon.reminder.data

import androidx.room.Entity
import androidx.room.PrimaryKey
import com.dragon.reminder.domain.ReminderStatus
import com.dragon.reminder.domain.ReminderType
import com.dragon.reminder.domain.RepeatMode

@Entity(tableName = "reminders")
data class Reminder(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val title: String,
    val message: String = "",
    val phone: String? = null,
    /** Date + time of the reminder (epoch millis). */
    val triggerAt: Long,
    val type: String = ReminderType.GENERAL.name,
    val repeat: String = RepeatMode.NONE.name,
    /** null = built-in dragon sound, otherwise a content:// or android.resource:// uri. */
    val soundUri: String? = null,
    val soundName: String? = null,
    val snoozeMinutes: Int = 5,
    val status: String = ReminderStatus.ACTIVE,
    /** When snoozed / postponed, the alarm fires at this time instead of [triggerAt]. */
    val snoozedUntil: Long? = null,
    val createdAt: Long = System.currentTimeMillis(),
    val completedAt: Long? = null,
    // ---- v2 ----
    /** Linked client (optional). */
    val clientId: Long? = null,
    /** Amount to collect (for "تحصيل مبلغ"). */
    val amount: Double? = null,
    /** Amount actually collected, once marked as collected. */
    val collectedAmount: Double? = null,
    val collectedAt: Long? = null,
    /** WhatsApp message template; placeholders {الاسم} {المبلغ} {التاريخ} {الوقت}. */
    val whatsappMessage: String? = null,
    /** Gentle heads-up this many minutes before the alarm (0 = off). */
    val preReminderMinutes: Int = 0,
    // ---- v4 ----
    /** Farm batch this vaccination belongs to. */
    val batchId: Long? = null,
    /** Age in days of the batch on the vaccination date. */
    val batchDay: Int? = null,
    /** Birth year for birthdays (optional, used to show the age). */
    val birthYear: Int? = null,
) {
    fun nextFireAt(): Long = snoozedUntil ?: triggerAt
    fun reminderType(): ReminderType = ReminderType.from(type)
    fun repeatMode(): RepeatMode = RepeatMode.from(repeat)
    fun isActive(): Boolean = status == ReminderStatus.ACTIVE
    fun hasPhone(): Boolean = !phone.isNullOrBlank()
    fun isCollection(): Boolean = reminderType() == ReminderType.COLLECTION
    fun isCollected(): Boolean = collectedAt != null

    /** Time of the heads-up notification, or null when disabled / not applicable. */
    fun preReminderAt(): Long? =
        if (preReminderMinutes > 0 && snoozedUntil == null) triggerAt - preReminderMinutes * 60_000L else null
}
