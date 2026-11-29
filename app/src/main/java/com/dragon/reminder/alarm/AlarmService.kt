package com.dragon.reminder.alarm

import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.media.AudioAttributes
import android.media.AudioManager
import android.media.MediaPlayer
import android.net.Uri
import android.os.Build
import android.os.IBinder
import android.os.PowerManager
import android.os.VibrationAttributes
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import android.util.Log
import androidx.core.app.ServiceCompat
import androidx.core.content.ContextCompat
import com.dragon.reminder.data.AppSettings
import com.dragon.reminder.data.Reminder
import com.dragon.reminder.dragonApp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking

/**
 * Foreground service that rings (looping sound + vibration) until the user presses
 * Stop or Snooze. Several alarms at the same time are queued; the newest is shown first.
 */
class AlarmService : Service() {

    companion object {
        const val ACTION_RING = "com.dragon.reminder.action.RING"
        const val ACTION_STOP = "com.dragon.reminder.action.STOP"
        const val ACTION_SNOOZE = "com.dragon.reminder.action.SNOOZE"
        const val EXTRA_ID = "reminder_id"
        private const val TAG = "AlarmService"

        private val _ringing = MutableStateFlow<Long?>(null)
        /** Id of the reminder currently ringing, or null when silent. */
        val ringing: StateFlow<Long?> = _ringing.asStateFlow()

        private val _activeIds = MutableStateFlow<Set<Long>>(emptySet())
        /** Every reminder currently queued in the ringing service. */
        val activeIds: StateFlow<Set<Long>> = _activeIds.asStateFlow()

        fun intent(context: Context, action: String, id: Long): Intent =
            Intent(context, AlarmService::class.java)
                .setAction(action)
                .setData(Uri.parse("dragon://alarm/$action/$id"))
                .putExtra(EXTRA_ID, id)

        fun ring(context: Context, id: Long) {
            ContextCompat.startForegroundService(context, intent(context, ACTION_RING, id))
        }

        /** Stop / snooze from the UI. Falls back to a direct DB update if the service can't start. */
        fun send(context: Context, action: String, id: Long) {
            try {
                context.startService(intent(context, action, id))
            } catch (e: IllegalStateException) {
                val app = context.dragonApp
                app.appScope.launch {
                    if (action == ACTION_SNOOZE) app.repository.snooze(id)
                    else app.repository.dismissFired(id)
                }
            }
        }
    }

    private val queue = ArrayDeque<Long>()
    private var player: MediaPlayer? = null
    private var vibrator: Vibrator? = null
    private var wakeLock: PowerManager.WakeLock? = null
    private var savedAlarmVolume: Int? = null

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        val id = intent?.getLongExtra(EXTRA_ID, -1L) ?: -1L
        when (intent?.action) {
            ACTION_RING -> handleRing(id)
            ACTION_STOP -> handleUserAction(id, snooze = false)
            ACTION_SNOOZE -> handleUserAction(id, snooze = true)
            else -> if (queue.isEmpty()) stopEverything()
        }
        return START_NOT_STICKY
    }

    private fun handleRing(id: Long) {
        val reminder = if (id >= 0) loadReminder(id) else null
        if (reminder == null || !reminder.isActive()) {
            // startForegroundService() obliges us to call startForeground() even if we bail out.
            if (queue.isEmpty()) {
                goForeground(Notifications.placeholder(this))
                stopEverything()
            }
            return
        }
        queue.remove(id)
        queue.addFirst(id)
        _activeIds.value = queue.toSet()
        present(reminder)
    }

    private fun handleUserAction(id: Long, snooze: Boolean) {
        val wasCurrent = queue.firstOrNull() == id
        queue.remove(id)
        _activeIds.value = queue.toSet()
        val repo = dragonApp.repository
        dragonApp.appScope.launch {
            if (snooze) repo.snooze(id) else repo.dismissFired(id)
        }
        if (queue.isEmpty()) {
            stopEverything()
        } else if (wasCurrent) {
            val next = loadReminder(queue.first())
            if (next != null) present(next) else handleUserAction(queue.first(), snooze = false)
        }
    }

    private fun loadReminder(id: Long): Reminder? =
        runBlocking(Dispatchers.IO) { dragonApp.repository.get(id) }

    private fun present(reminder: Reminder) {
        val clientName = reminder.clientId?.let { cid ->
            runBlocking(Dispatchers.IO) { dragonApp.clients.get(cid)?.name }
        }
        goForeground(Notifications.alarmNotification(this, reminder, clientName))
        _ringing.value = reminder.id
        acquireWakeLock()
        val settings = runBlocking(Dispatchers.IO) {
            try { dragonApp.settings.current() } catch (e: Exception) { AppSettings() }
        }
        startSound(reminder.soundUri, settings.boostVolume)
        if (settings.vibrate) startVibration() else stopVibration()
    }

    private fun goForeground(notification: android.app.Notification) {
        val type = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PLAYBACK
        } else 0
        ServiceCompat.startForeground(this, Notifications.ALARM_NOTIFICATION_ID, notification, type)
    }

    // ---------------- sound ----------------

    private fun startSound(stored: String?, boost: Boolean) {
        stopSound()
        if (boost) boostVolume()
        player = Sounds.createAlarmPlayer(this, stored)?.also {
            try { it.start() } catch (e: Exception) { Log.e(TAG, "start failed", e) }
        }
        if (player == null) Log.e(TAG, "No playable alarm sound found")
    }

    private fun stopSound() {
        player?.let {
            try { if (it.isPlaying) it.stop() } catch (_: Exception) { }
            it.release()
        }
        player = null
    }

    private fun boostVolume() {
        val am = getSystemService(AudioManager::class.java) ?: return
        val max = am.getStreamMaxVolume(AudioManager.STREAM_ALARM)
        val current = am.getStreamVolume(AudioManager.STREAM_ALARM)
        val target = (max * 0.85f).toInt().coerceAtLeast(1)
        if (current < (max * 0.6f).toInt()) {
            if (savedAlarmVolume == null) savedAlarmVolume = current
            try {
                am.setStreamVolume(AudioManager.STREAM_ALARM, target, 0)
            } catch (e: SecurityException) {
                Log.w(TAG, "Cannot raise alarm volume", e)
            }
        }
    }

    private fun restoreVolume() {
        val saved = savedAlarmVolume ?: return
        savedAlarmVolume = null
        try {
            getSystemService(AudioManager::class.java)
                ?.setStreamVolume(AudioManager.STREAM_ALARM, saved, 0)
        } catch (_: SecurityException) { }
    }

    // ---------------- vibration ----------------

    private fun startVibration() {
        val v = vibrator ?: obtainVibrator().also { vibrator = it }
        if (!v.hasVibrator()) return
        val effect = VibrationEffect.createWaveform(longArrayOf(0, 900, 700), 0)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            v.vibrate(effect, VibrationAttributes.createForUsage(VibrationAttributes.USAGE_ALARM))
        } else {
            @Suppress("DEPRECATION")
            v.vibrate(
                effect,
                AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_ALARM).build(),
            )
        }
    }

    private fun stopVibration() {
        vibrator?.cancel()
    }

    private fun obtainVibrator(): Vibrator =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            getSystemService(VibratorManager::class.java).defaultVibrator
        } else {
            @Suppress("DEPRECATION")
            getSystemService(Context.VIBRATOR_SERVICE) as Vibrator
        }

    // ---------------- lifecycle ----------------

    private fun acquireWakeLock() {
        if (wakeLock?.isHeld == true) return
        val pm = getSystemService(PowerManager::class.java)
        wakeLock = pm.newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "DragonReminder:alarm").apply {
            setReferenceCounted(false)
            acquire(60 * 60 * 1000L)
        }
    }

    private fun releaseWakeLock() {
        wakeLock?.let { if (it.isHeld) it.release() }
        wakeLock = null
    }

    private fun cleanup() {
        stopSound()
        stopVibration()
        restoreVolume()
        releaseWakeLock()
        queue.clear()
        _activeIds.value = emptySet()
        _ringing.value = null
    }

    private fun stopEverything() {
        cleanup()
        ServiceCompat.stopForeground(this, ServiceCompat.STOP_FOREGROUND_REMOVE)
        stopSelf()
    }

    override fun onDestroy() {
        cleanup()
        super.onDestroy()
    }
}
