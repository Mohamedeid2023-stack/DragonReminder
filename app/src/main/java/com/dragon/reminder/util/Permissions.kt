package com.dragon.reminder.util

import android.Manifest
import android.annotation.SuppressLint
import android.app.NotificationManager
import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.PowerManager
import android.provider.Settings
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.dragon.reminder.alarm.AlarmScheduler

data class PermissionStatus(
    val notifications: Boolean,
    val exactAlarms: Boolean,
    val fullScreen: Boolean,
    val batteryUnrestricted: Boolean,
) {
    /** Without these two the alarm cannot be trusted. */
    val criticalOk: Boolean get() = notifications && exactAlarms
    val allOk: Boolean get() = criticalOk && fullScreen && batteryUnrestricted
}

object Permissions {

    fun status(context: Context): PermissionStatus {
        val notifPermission = Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU ||
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) ==
            PackageManager.PERMISSION_GRANTED
        val notifications = notifPermission &&
            NotificationManagerCompat.from(context).areNotificationsEnabled()
        val fullScreen = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            context.getSystemService(NotificationManager::class.java).canUseFullScreenIntent()
        } else true
        val pm = context.getSystemService(PowerManager::class.java)
        return PermissionStatus(
            notifications = notifications,
            exactAlarms = AlarmScheduler(context).canScheduleExact(),
            fullScreen = fullScreen,
            batteryUnrestricted = pm.isIgnoringBatteryOptimizations(context.packageName),
        )
    }

    private fun packageUri(context: Context) = Uri.parse("package:${context.packageName}")

    private fun launch(context: Context, intent: Intent) {
        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        try {
            context.startActivity(intent)
        } catch (e: ActivityNotFoundException) {
            openAppDetails(context)
        } catch (e: SecurityException) {
            openAppDetails(context)
        }
    }

    fun openAppDetails(context: Context) {
        try {
            context.startActivity(
                Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, packageUri(context))
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            )
        } catch (_: Exception) { }
    }

    fun openNotificationSettings(context: Context) = launch(
        context,
        Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS)
            .putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName),
    )

    fun openExactAlarmSettings(context: Context) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            launch(context, Intent(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM, packageUri(context)))
        } else openAppDetails(context)
    }

    fun openFullScreenSettings(context: Context) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            launch(context, Intent(Settings.ACTION_MANAGE_APP_USE_FULL_SCREEN_INTENT, packageUri(context)))
        } else openNotificationSettings(context)
    }

    @SuppressLint("BatteryLife")
    fun requestIgnoreBatteryOptimizations(context: Context) =
        launch(context, Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS, packageUri(context)))

    /** Extra advice for phone brands known to kill background alarms. */
    fun manufacturerTip(): String? {
        val brand = (Build.MANUFACTURER ?: "").lowercase()
        return when {
            brand.contains("xiaomi") || brand.contains("redmi") || brand.contains("poco") ->
                "هاتف Xiaomi: من إعدادات التطبيق فعّل «التشغيل التلقائي» (Autostart)، واجعل «توفير البطارية» على «بلا قيود»، واسمح بـ«العرض على شاشة القفل» و«النوافذ المنبثقة أثناء العمل في الخلفية»."
            brand.contains("huawei") || brand.contains("honor") ->
                "هاتف Huawei/Honor: الإعدادات ← البطارية ← تشغيل التطبيقات ← DRAGON REMINDER ← إدارة يدوية وفعّل الخيارات الثلاثة."
            brand.contains("samsung") ->
                "هاتف Samsung: الإعدادات ← البطارية ← حدود استخدام الخلفية ← أضف التطبيق إلى «التطبيقات التي لا تدخل في وضع السكون أبداً»."
            brand.contains("oppo") || brand.contains("realme") || brand.contains("oneplus") ->
                "هاتف OPPO/realme/OnePlus: من إعدادات التطبيق ← استخدام البطارية: اسمح بالنشاط في الخلفية والتشغيل التلقائي."
            brand.contains("vivo") || brand.contains("iqoo") ->
                "هاتف vivo: الإعدادات ← البطارية ← استهلاك طاقة عالٍ في الخلفية ← فعّل التطبيق، وفعّل التشغيل التلقائي."
            brand.contains("infinix") || brand.contains("tecno") || brand.contains("itel") ->
                "هاتف Infinix/Tecno: افتح «Phone Master» أو إعدادات البطارية واستثنِ التطبيق من الإغلاق التلقائي، وفعّل التشغيل التلقائي."
            else -> null
        }
    }
}
