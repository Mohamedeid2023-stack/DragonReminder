package com.dragon.reminder.alarm

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.util.Log
import com.dragon.reminder.dragonApp
import kotlinx.coroutines.launch

/** Receives the exact alarm from AlarmManager and starts the ringing service. */
class AlarmReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != ACTION_FIRE) return
        val id = intent.getLongExtra(EXTRA_ID, -1L)
        val at = intent.getLongExtra(EXTRA_AT, 0L)
        if (id < 0) return

        val pending = goAsync()
        val app = context.dragonApp
        app.appScope.launch {
            try {
                val reminder = app.repository.get(id)
                // Guard against stale/duplicate alarms: ring only if this alarm
                // still matches what is stored (not deleted, completed or re-timed).
                if (reminder != null && reminder.isActive() && reminder.nextFireAt() == at) {
                    AlarmService.ring(context, id)
                } else {
                    Log.i(TAG, "Ignoring stale alarm for reminder $id")
                }
            } catch (e: Exception) {
                Log.e(TAG, "Could not start alarm", e)
            } finally {
                pending.finish()
            }
        }
    }

    companion object {
        const val ACTION_FIRE = "com.dragon.reminder.action.FIRE"
        const val EXTRA_ID = "reminder_id"
        const val EXTRA_AT = "fire_at"
        private const val TAG = "AlarmReceiver"
    }
}
