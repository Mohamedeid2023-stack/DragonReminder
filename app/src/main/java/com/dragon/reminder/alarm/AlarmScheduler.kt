package com.dragon.reminder.alarm

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.util.Log
import com.dragon.reminder.data.Reminder
import com.dragon.reminder.ui.MainActivity

class AlarmScheduler(private val context: Context) {
    private val alarmManager = context.getSystemService(AlarmManager::class.java)

    fun canScheduleExact(): Boolean =
        Build.VERSION.SDK_INT < Build.VERSION_CODES.S || alarmManager.canScheduleExactAlarms()

    fun schedule(reminder: Reminder) {
        val at = reminder.nextFireAt()
        val fire = firePendingIntent(reminder.id, at)
        try {
            if (canScheduleExact()) {
                // setAlarmClock = the most reliable exact alarm: survives Doze and
                // shows the alarm icon in the status bar like a real alarm clock.
                val show = PendingIntent.getActivity(
                    context,
                    RequestCodes.code(reminder.id, RequestCodes.SHOW_APP),
                    Intent(context, MainActivity::class.java)
                        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP),
                    PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
                )
                alarmManager.setAlarmClock(AlarmManager.AlarmClockInfo(at, show), fire)
            } else {
                // Fallback when the user refused exact alarms: may be delayed a few minutes.
                alarmManager.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, fire)
            }
        } catch (e: SecurityException) {
            Log.w(TAG, "Exact alarm refused, using inexact alarm", e)
            alarmManager.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, fire)
        }
        schedulePreReminder(reminder)
    }

    /** Gentle heads-up notification before the real alarm (no ringing). */
    private fun schedulePreReminder(reminder: Reminder) {
        val preAt = reminder.preReminderAt() ?: return
        if (preAt <= System.currentTimeMillis()) return
        val pi = preferPendingIntent(reminder.id, reminder.nextFireAt())
        try {
            if (canScheduleExact()) {
                alarmManager.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, preAt, pi)
            } else {
                alarmManager.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, preAt, pi)
            }
        } catch (e: SecurityException) {
            alarmManager.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, preAt, pi)
        }
    }

    fun cancel(id: Long) {
        alarmManager.cancel(firePendingIntent(id, 0L))
        alarmManager.cancel(preferPendingIntent(id, 0L))
    }

    private fun firePendingIntent(id: Long, at: Long): PendingIntent =
        receiverIntent(id, at, AlarmReceiver.ACTION_FIRE, "reminder", RequestCodes.FIRE)

    /** [at] is the time of the main alarm the heads-up belongs to (used to detect stale ones). */
    private fun preferPendingIntent(id: Long, at: Long): PendingIntent =
        receiverIntent(id, at, AlarmReceiver.ACTION_PRE, "pre", RequestCodes.PRE)

    private fun receiverIntent(id: Long, at: Long, action: String, scheme: String, slot: Int): PendingIntent {
        val intent = Intent(context, AlarmReceiver::class.java)
            .setAction(action)
            .setData(Uri.parse("dragon://$scheme/$id"))
            .putExtra(AlarmReceiver.EXTRA_ID, id)
            .putExtra(AlarmReceiver.EXTRA_AT, at)
        return PendingIntent.getBroadcast(
            context,
            RequestCodes.code(id, slot),
            intent,
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )
    }

    private companion object {
        const val TAG = "AlarmScheduler"
    }
}

/** Distinct PendingIntent request codes per reminder and per purpose. */
object RequestCodes {
    const val FIRE = 0
    const val SHOW_APP = 1
    const val FULL_SCREEN = 2
    const val STOP = 3
    const val SNOOZE = 4
    const val CALL = 5
    const val PRE = 6
    const val WHATSAPP = 7

    fun code(id: Long, slot: Int): Int = ((id % 200_000_000L) * 8 + slot).toInt()
}
