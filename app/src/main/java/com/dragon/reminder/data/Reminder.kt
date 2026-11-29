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
) {
    fun nextFireAt(): Long = snoozedUntil ?: triggerAt
    fun reminderType(): ReminderType = ReminderType.from(type)
    fun repeatMode(): RepeatMode = RepeatMode.from(repeat)
    fun isActive(): Boolean = status == ReminderStatus.ACTIVE
    fun hasPhone(): Boolean = !phone.isNullOrBlank()
}
