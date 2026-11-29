package com.dragon.reminder.alarm

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.util.Log
import com.dragon.reminder.dragonApp
import kotlinx.coroutines.launch

/**
 * Alarms registered with AlarmManager are erased on reboot (and some on app update /
 * time change). This receiver puts them all back from the Room database.
 */
class BootReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        val action = intent.action ?: return
        val isBoot = action == Intent.ACTION_BOOT_COMPLETED ||
            action == "android.intent.action.QUICKBOOT_POWERON" ||
            action == "com.htc.intent.action.QUICKBOOT_POWERON"

        val pending = goAsync()
        val app = context.dragonApp
        app.appScope.launch {
            try {
                val missed = app.repository.rescheduleAll(advanceMissed = true)
                if (isBoot && missed > 0) Notifications.showMissed(context, missed)
            } catch (e: Exception) {
                Log.e("BootReceiver", "Reschedule failed", e)
            } finally {
                pending.finish()
            }
        }
    }
}
