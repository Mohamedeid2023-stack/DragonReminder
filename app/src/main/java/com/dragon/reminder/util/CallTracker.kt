package com.dragon.reminder.util

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import com.dragon.reminder.alarm.AlarmReceiver
import com.dragon.reminder.data.AppDatabase
import com.dragon.reminder.data.CallLog
import com.dragon.reminder.data.Reminder
import com.dragon.reminder.domain.CallOutcome
import com.dragon.reminder.domain.FollowUp
import com.dragon.reminder.domain.ReminderType
import com.dragon.reminder.dragonApp

/** A call the user started from the app whose result hasn't been recorded yet. */
data class PendingCall(
    val phone: String,
    val name: String?,
    val clientId: Long?,
    val reminderId: Long?,
    val title: String?,
    val at: Long,
)

/**
 * Remembers the call the user just started (the app can't see the call itself without
 * phone permissions). When the user comes back to the app — or taps the reminder
 * notification posted a few minutes later — he is asked how the call went.
 */
object CallTracker {
    private const val PREFS = "dragon_call_tracker"
    private const val MAX_AGE = 12 * 60 * 60 * 1000L
    private const val PROMPT_DELAY = 3 * 60 * 1000L
    private const val PROMPT_REQUEST_CODE = 1_999_999

    private fun prefs(context: Context) = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    fun start(context: Context, call: PendingCall) {
        prefs(context).edit()
            .putString("phone", call.phone)
            .putString("name", call.name)
            .putLong("clientId", call.clientId ?: -1L)
            .putLong("reminderId", call.reminderId ?: -1L)
            .putString("title", call.title)
            .putLong("at", call.at)
            .apply()
        schedulePrompt(context)
    }

    fun pending(context: Context): PendingCall? {
        val p = prefs(context)
        val phone = p.getString("phone", null) ?: return null
        val at = p.getLong("at", 0L)
        if (System.currentTimeMillis() - at > MAX_AGE) {
            clear(context)
            return null
        }
        return PendingCall(
            phone = phone,
            name = p.getString("name", null),
            clientId = p.getLong("clientId", -1L).takeIf { it > 0 },
            reminderId = p.getLong("reminderId", -1L).takeIf { it > 0 },
            title = p.getString("title", null),
            at = at,
        )
    }

    fun clear(context: Context) {
        prefs(context).edit().clear().apply()
        context.getSystemService(AlarmManager::class.java).cancel(promptIntent(context))
    }

    private fun promptIntent(context: Context): PendingIntent = PendingIntent.getBroadcast(
        context,
        PROMPT_REQUEST_CODE,
        Intent(context, AlarmReceiver::class.java).setAction(AlarmReceiver.ACTION_CALL_PROMPT),
        PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
    )

    private fun schedulePrompt(context: Context) {
        context.getSystemService(AlarmManager::class.java).setAndAllowWhileIdle(
            AlarmManager.RTC_WAKEUP,
            System.currentTimeMillis() + PROMPT_DELAY,
            promptIntent(context),
        )
    }

    /**
     * Saves the outcome and, if requested, creates a follow-up reminder.
     * @return time of the follow-up reminder, or null.
     */
    suspend fun record(
        context: Context,
        call: PendingCall,
        outcome: CallOutcome,
        notes: String,
        followUp: FollowUp,
    ): Long? {
        val app = context.dragonApp
        val now = System.currentTimeMillis()
        val followAt = followUp.at(now)
        if (followAt != null) {
            val who = call.name?.takeIf { it.isNotBlank() } ?: call.phone
            app.repository.save(
                Reminder(
                    title = "متابعة: $who",
                    message = buildString {
                        append("نتيجة آخر مكالمة: ").append(outcome.label)
                        if (notes.isNotBlank()) append("\n").append(notes)
                    },
                    phone = call.phone,
                    triggerAt = followAt,
                    type = ReminderType.FOLLOW_UP.name,
                    clientId = call.clientId,
                    snoozeMinutes = app.settings.current().defaultSnooze,
                )
            )
        }
        AppDatabase.get(context).callLogDao().insert(
            CallLog(
                clientId = call.clientId,
                reminderId = call.reminderId,
                phone = call.phone,
                contactName = call.name,
                outcome = outcome.name,
                notes = notes.trim(),
                at = call.at,
                followUpAt = followAt,
            )
        )
        clear(context)
        return followAt
    }
}
