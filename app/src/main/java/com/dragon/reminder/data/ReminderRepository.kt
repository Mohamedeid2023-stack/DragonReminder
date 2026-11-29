package com.dragon.reminder.data

import android.content.Context
import com.dragon.reminder.alarm.AlarmScheduler
import com.dragon.reminder.alarm.AlarmService
import com.dragon.reminder.domain.Recurrence
import com.dragon.reminder.domain.ReminderStatus
import com.dragon.reminder.domain.ReminderType
import kotlinx.coroutines.flow.Flow

/**
 * Single entry point for every change to reminders.
 * Every write goes through here so the AlarmManager schedule always matches the database.
 */
class ReminderRepository(context: Context) {
    private val dao = AppDatabase.get(context).reminderDao()
    private val scheduler = AlarmScheduler(context)

    fun observeAll(): Flow<List<Reminder>> = dao.observeAll()
    fun observe(id: Long): Flow<Reminder?> = dao.observe(id)
    fun observeByClient(clientId: Long): Flow<List<Reminder>> = dao.observeByClient(clientId)
    fun observeBirthdays(): Flow<List<Reminder>> = dao.observeBirthdays()
    suspend fun get(id: Long): Reminder? = dao.get(id)

    fun canScheduleExact(): Boolean = scheduler.canScheduleExact()

    /** Insert or update, then (re)schedule. Returns the reminder id. */
    suspend fun save(reminder: Reminder): Long {
        val id = if (reminder.id == 0L) dao.insert(reminder) else {
            dao.update(reminder); reminder.id
        }
        scheduler.cancel(id)
        val saved = dao.get(id) ?: return id
        if (saved.isActive() && saved.nextFireAt() > System.currentTimeMillis()) {
            scheduler.schedule(saved)
        }
        return id
    }

    /** Removes every alarm of every stored reminder from AlarmManager (before a restore). */
    suspend fun cancelAllAlarms() {
        dao.getAll().forEach { scheduler.cancel(it.id) }
    }

    suspend fun delete(id: Long) {
        scheduler.cancel(id)
        dao.delete(id)
    }

    suspend fun markCompleted(id: Long) {
        val r = dao.get(id) ?: return
        scheduler.cancel(id)
        dao.update(
            r.copy(
                status = ReminderStatus.COMPLETED,
                snoozedUntil = null,
                completedAt = System.currentTimeMillis(),
            )
        )
    }

    /**
     * Marks a collection reminder as collected with [collected] amount.
     * One-time reminders become completed. Repeating ones (e.g. monthly rent) keep a completed
     * history copy for this period and move on to their next occurrence.
     */
    suspend fun markCollected(id: Long, collected: Double) {
        val r = dao.get(id) ?: return
        val now = System.currentTimeMillis()
        val next = Recurrence.next(r.triggerAt, r.repeatMode(), now)
        scheduler.cancel(id)
        if (next == null) {
            dao.update(
                r.copy(
                    status = ReminderStatus.COMPLETED,
                    snoozedUntil = null,
                    completedAt = now,
                    collectedAmount = collected,
                    collectedAt = now,
                )
            )
        } else {
            dao.insert(
                r.copy(
                    id = 0,
                    repeat = com.dragon.reminder.domain.RepeatMode.NONE.name,
                    status = ReminderStatus.COMPLETED,
                    snoozedUntil = null,
                    completedAt = now,
                    collectedAmount = collected,
                    collectedAt = now,
                    preReminderMinutes = 0,
                    createdAt = now,
                )
            )
            val updated = r.copy(triggerAt = next, snoozedUntil = null)
            dao.update(updated)
            scheduler.schedule(updated)
        }
    }

    /** Snooze using the reminder's own snooze length. */
    suspend fun snooze(id: Long) {
        val r = dao.get(id) ?: return
        postponeTo(id, System.currentTimeMillis() + r.snoozeMinutes * 60_000L)
    }

    /** Postpone (or snooze) the next ring to an absolute time. */
    suspend fun postponeTo(id: Long, at: Long) {
        val r = dao.get(id) ?: return
        val updated = r.copy(status = ReminderStatus.ACTIVE, snoozedUntil = at, completedAt = null)
        dao.update(updated)
        scheduler.cancel(id)
        scheduler.schedule(updated)
    }

    /**
     * Called after the user stops a ringing alarm.
     * Repeating reminders move to their next occurrence; one-time reminders become completed.
     */
    suspend fun dismissFired(id: Long) {
        val r = dao.get(id) ?: return
        val now = System.currentTimeMillis()
        val next = Recurrence.next(r.triggerAt, r.repeatMode(), now)
        if (next != null) {
            val updated = r.copy(triggerAt = next, snoozedUntil = null)
            dao.update(updated)
            scheduler.cancel(id)
            scheduler.schedule(updated)
        } else {
            markCompleted(id)
        }
    }

    /**
     * Re-registers every active alarm with AlarmManager (after reboot, update, time change...).
     * With [advanceMissed], repeating reminders whose time passed are moved to the next
     * occurrence (used after reboot / time change). Reminders ringing right now are never touched.
     * @return number of one-time reminders that were missed while the phone was off.
     */
    suspend fun rescheduleAll(advanceMissed: Boolean = true): Int {
        val now = System.currentTimeMillis()
        val ringing = AlarmService.activeIds.value
        var missed = 0
        for (r in dao.getActive()) {
            if (r.id in ringing) continue
            if (r.nextFireAt() > now) {
                scheduler.schedule(r)
                continue
            }
            if (!advanceMissed) continue
            // Fired within the last 2 minutes: the alarm may be starting right now, leave it alone.
            if (now - r.nextFireAt() < 120_000L) continue
            val next = Recurrence.next(r.triggerAt, r.repeatMode(), now)
            if (next != null) {
                val updated = r.copy(triggerAt = next, snoozedUntil = null)
                dao.update(updated)
                scheduler.schedule(updated)
            } else {
                missed++
            }
        }
        return missed
    }

    /** Creates a test reminder that rings in about one minute. */
    suspend fun createQuickTest(): Long = save(
        Reminder(
            title = "تذكير تجريبي 🐉",
            message = "هذا اختبار لنظام المنبه في DRAGON REMINDER",
            triggerAt = System.currentTimeMillis() + 60_000L,
            type = ReminderType.GENERAL.name,
        )
    )
}
