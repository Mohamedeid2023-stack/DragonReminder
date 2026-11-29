package com.dragon.reminder.alarm

import android.content.Context
import android.media.AudioAttributes
import android.media.MediaPlayer
import android.media.RingtoneManager
import android.net.Uri
import android.provider.Settings
import android.util.Log
import com.dragon.reminder.R

object Sounds {
    const val BUILTIN_NAME = "صوت التنين 🐉 (مدمج)"
    const val SYSTEM_ALARM_NAME = "منبه الهاتف الافتراضي"
    const val SYSTEM_RINGTONE_NAME = "نغمة الرنين الافتراضية"

    val systemAlarmUri: String get() = Settings.System.DEFAULT_ALARM_ALERT_URI.toString()
    val systemRingtoneUri: String get() = Settings.System.DEFAULT_RINGTONE_URI.toString()

    fun builtinUri(context: Context): Uri =
        Uri.parse("android.resource://${context.packageName}/${R.raw.dragon_alarm}")

    fun displayName(context: Context, uri: Uri): String = try {
        RingtoneManager.getRingtone(context, uri)?.getTitle(context) ?: "نغمة مخصصة"
    } catch (e: Exception) {
        "نغمة مخصصة"
    }

    private val alarmAttributes: AudioAttributes = AudioAttributes.Builder()
        .setUsage(AudioAttributes.USAGE_ALARM)
        .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
        .build()

    /** Prepared player for [uri] on the ALARM stream, or null if the sound cannot be played. */
    fun createPlayer(context: Context, uri: Uri, looping: Boolean): MediaPlayer? {
        val player = MediaPlayer()
        return try {
            player.setAudioAttributes(alarmAttributes)
            player.setDataSource(context, uri)
            player.isLooping = looping
            player.prepare()
            player
        } catch (e: Exception) {
            Log.w("Sounds", "Cannot play $uri", e)
            player.release()
            null
        }
    }

    /**
     * Tries the reminder's chosen sound, then the phone's default alarm,
     * then the built-in dragon sound, so the alarm is never silent.
     */
    fun createAlarmPlayer(context: Context, stored: String?): MediaPlayer? {
        val candidates = buildList {
            if (stored != null) add(Uri.parse(stored)) else add(builtinUri(context))
            add(Settings.System.DEFAULT_ALARM_ALERT_URI)
            RingtoneManager.getDefaultUri(RingtoneManager.TYPE_ALARM)?.let { add(it) }
            add(builtinUri(context))
        }
        for (uri in candidates) {
            createPlayer(context, uri, looping = true)?.let { return it }
        }
        return null
    }
}
