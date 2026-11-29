package com.dragon.reminder.alarm

import android.Manifest
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Color
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.dragon.reminder.R
import com.dragon.reminder.data.Reminder
import com.dragon.reminder.domain.Money
import com.dragon.reminder.domain.preReminderLabel
import com.dragon.reminder.ui.AlarmActivity
import com.dragon.reminder.ui.MainActivity
import com.dragon.reminder.util.Fmt

object Notifications {
    const val CHANNEL_ALARM = "dragon_alarm_v1"
    const val CHANNEL_INFO = "dragon_info_v1"
    const val CHANNEL_PRE = "dragon_pre_v1"
    const val ALARM_NOTIFICATION_ID = 7001
    const val MISSED_NOTIFICATION_ID = 7002
    const val CALL_PROMPT_NOTIFICATION_ID = 7003
    private const val PRE_NOTIFICATION_BASE = 100_000
    private val GOLD = Color.rgb(0xD4, 0xAF, 0x37)

    fun createChannels(context: Context) {
        val nm = context.getSystemService(NotificationManager::class.java)
        val alarm = NotificationChannel(
            CHANNEL_ALARM, "منبهات التذكير", NotificationManager.IMPORTANCE_HIGH
        ).apply {
            description = "الرنين والشاشة الكاملة عند حلول موعد التذكير"
            // Sound and vibration are produced by AlarmService (looping until stopped).
            setSound(null, null)
            enableVibration(false)
            lockscreenVisibility = Notification.VISIBILITY_PUBLIC
            setBypassDnd(true)
        }
        val info = NotificationChannel(
            CHANNEL_INFO, "تنبيهات عامة", NotificationManager.IMPORTANCE_DEFAULT
        ).apply { description = "تذكيرات فائتة وملاحظات التطبيق" }
        val pre = NotificationChannel(
            CHANNEL_PRE, "تذكير مسبق", NotificationManager.IMPORTANCE_HIGH
        ).apply { description = "تنبيه خفيف قبل موعد المنبه" }
        nm.createNotificationChannels(listOf(alarm, info, pre))
    }

    fun canPost(context: Context): Boolean {
        val permissionOk = Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU ||
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) ==
            PackageManager.PERMISSION_GRANTED
        return permissionOk && NotificationManagerCompat.from(context).areNotificationsEnabled()
    }

    fun alarmNotification(context: Context, r: Reminder, clientName: String? = null): Notification {
        val type = r.reminderType()
        val fullScreen = PendingIntent.getActivity(
            context,
            RequestCodes.code(r.id, RequestCodes.FULL_SCREEN),
            AlarmActivity.newIntent(context, r.id, call = false),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )
        val stop = PendingIntent.getService(
            context,
            RequestCodes.code(r.id, RequestCodes.STOP),
            AlarmService.intent(context, AlarmService.ACTION_STOP, r.id),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )
        val snooze = PendingIntent.getService(
            context,
            RequestCodes.code(r.id, RequestCodes.SNOOZE),
            AlarmService.intent(context, AlarmService.ACTION_SNOOZE, r.id),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )
        val body = buildString {
            if (r.message.isNotBlank()) append(r.message).append('\n')
            if (!clientName.isNullOrBlank()) append("👤 ").append(clientName).append('\n')
            r.amount?.let { append("💰 ").append(Money.format(it)).append('\n') }
            append(type.emoji).append(' ').append(type.label)
            append(" • ").append(Fmt.time(r.nextFireAt()))
            if (r.hasPhone()) append("\n📞 ").append(r.phone)
        }
        val builder = NotificationCompat.Builder(context, CHANNEL_ALARM)
            .setSmallIcon(R.drawable.ic_stat_dragon)
            .setColor(GOLD)
            .setContentTitle("🐉 ${r.title}")
            .setContentText(if (r.message.isNotBlank()) r.message else type.label)
            .setStyle(NotificationCompat.BigTextStyle().bigText(body))
            .setPriority(NotificationCompat.PRIORITY_MAX)
            .setCategory(NotificationCompat.CATEGORY_ALARM)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .setOngoing(true)
            .setAutoCancel(false)
            .setShowWhen(true)
            .setWhen(r.nextFireAt())
            .setContentIntent(fullScreen)
            .setFullScreenIntent(fullScreen, true)
            .addAction(0, "⏹ إيقاف", stop)
            .addAction(0, "💤 غفوة ${r.snoozeMinutes} د", snooze)

        if (r.hasPhone()) {
            val call = PendingIntent.getActivity(
                context,
                RequestCodes.code(r.id, RequestCodes.CALL),
                AlarmActivity.newIntent(context, r.id, call = true),
                PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
            )
            builder.addAction(0, "📞 اتصال الآن", call)
        }
        return builder.build()
    }

    /** Minimal notification used only if the reminder vanished before ringing. */
    fun placeholder(context: Context): Notification =
        NotificationCompat.Builder(context, CHANNEL_ALARM)
            .setSmallIcon(R.drawable.ic_stat_dragon)
            .setColor(GOLD)
            .setContentTitle("DRAGON REMINDER")
            .setContentText("جارٍ التحضير…")
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .build()

    /** Heads-up notification shown [Reminder.preReminderMinutes] before the alarm. */
    fun showPreReminder(context: Context, r: Reminder, clientName: String?) {
        if (!canPost(context)) return
        val open = PendingIntent.getActivity(
            context,
            RequestCodes.code(r.id, RequestCodes.SHOW_APP),
            Intent(context, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )
        val text = buildString {
            append("الموعد ").append(Fmt.dateTime(r.triggerAt))
            if (!clientName.isNullOrBlank()) append(" • ").append(clientName)
            r.amount?.let { append(" • ").append(Money.format(it)) }
        }
        val n = NotificationCompat.Builder(context, CHANNEL_PRE)
            .setSmallIcon(R.drawable.ic_stat_dragon)
            .setColor(GOLD)
            .setContentTitle("⏳ ${preReminderLabel(r.preReminderMinutes)}: ${r.title}")
            .setContentText(text)
            .setStyle(NotificationCompat.BigTextStyle().bigText(if (r.message.isBlank()) text else "$text\n${r.message}"))
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setCategory(NotificationCompat.CATEGORY_REMINDER)
            .setContentIntent(open)
            .setAutoCancel(true)
            .build()
        try {
            context.getSystemService(NotificationManager::class.java)
                .notify(PRE_NOTIFICATION_BASE + (r.id % 100_000).toInt(), n)
        } catch (e: SecurityException) {
            // Permission revoked; nothing else to do.
        }
    }

    /** "How did the call go?" — opens the app, which shows the outcome dialog. */
    fun showCallPrompt(context: Context, call: com.dragon.reminder.util.PendingCall) {
        if (!canPost(context)) return
        val open = PendingIntent.getActivity(
            context, CALL_PROMPT_NOTIFICATION_ID,
            Intent(context, MainActivity::class.java)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )
        val who = call.name?.takeIf { it.isNotBlank() } ?: call.phone
        val n = NotificationCompat.Builder(context, CHANNEL_INFO)
            .setSmallIcon(R.drawable.ic_stat_dragon)
            .setColor(GOLD)
            .setContentTitle("📞 كيف كانت المكالمة مع $who؟")
            .setContentText("اضغط لتسجيل النتيجة وإنشاء متابعة تلقائية")
            .setContentIntent(open)
            .setAutoCancel(true)
            .build()
        try {
            context.getSystemService(NotificationManager::class.java).notify(CALL_PROMPT_NOTIFICATION_ID, n)
        } catch (e: SecurityException) {
            // Permission revoked; nothing else to do.
        }
    }

    fun cancelCallPrompt(context: Context) {
        context.getSystemService(NotificationManager::class.java).cancel(CALL_PROMPT_NOTIFICATION_ID)
    }

    fun showMissed(context: Context, count: Int) {
        if (!canPost(context)) return
        val open = PendingIntent.getActivity(
            context, 0,
            Intent(context, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )
        val n = NotificationCompat.Builder(context, CHANNEL_INFO)
            .setSmallIcon(R.drawable.ic_stat_dragon)
            .setColor(GOLD)
            .setContentTitle("فاتك $count من التذكيرات")
            .setContentText("حان موعدها أثناء إغلاق الهاتف. افتح التطبيق لمراجعتها.")
            .setContentIntent(open)
            .setAutoCancel(true)
            .build()
        try {
            context.getSystemService(NotificationManager::class.java).notify(MISSED_NOTIFICATION_ID, n)
        } catch (e: SecurityException) {
            // Permission revoked between check and post; nothing else to do.
        }
    }
}
