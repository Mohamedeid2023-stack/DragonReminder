package com.dragon.reminder.ui.settings

import android.Manifest
import android.os.Build
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.dragon.reminder.data.AppSettings
import com.dragon.reminder.domain.SNOOZE_OPTIONS
import com.dragon.reminder.dragonApp
import com.dragon.reminder.ui.components.DragonLogo
import com.dragon.reminder.ui.theme.DragonColors
import com.dragon.reminder.util.Permissions
import com.dragon.reminder.util.Contact
import android.content.Intent
import android.net.Uri
import androidx.compose.ui.graphics.Color
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(onBack: () -> Unit) {
    val context = LocalContext.current
    val app = context.dragonApp
    val scope = rememberCoroutineScope()
    val settings by app.settings.flow.collectAsStateWithLifecycle(initialValue = AppSettings())

    var status by remember { mutableStateOf(Permissions.status(context)) }
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) {
        status = Permissions.status(context)
        // Permission may just have been granted: make sure every alarm is registered.
        app.appScope.launch { app.repository.rescheduleAll() }
    }

    val notifLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        status = Permissions.status(context)
        if (!granted) {
            Toast.makeText(
                context,
                "بدون الإشعارات لن تظهر شاشة التنبيه. فعّلها من الإعدادات.",
                Toast.LENGTH_LONG,
            ).show()
            Permissions.openNotificationSettings(context)
        }
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            TopAppBar(
                title = { Text("الإعدادات والصلاحيات", color = DragonColors.Gold, fontWeight = FontWeight.Bold) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "رجوع")
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = DragonColors.Black),
            )
        },
    ) { padding ->
        Column(
            Modifier
                .padding(padding)
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Block("الصلاحيات المطلوبة لضمان الرنين") {
                PermissionRow(
                    title = "الإشعارات",
                    description = "لإظهار التنبيه وشاشة الإنذار وأزرار الإيقاف والغفوة.",
                    granted = status.notifications,
                ) {
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                        notifLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                    } else {
                        Permissions.openNotificationSettings(context)
                    }
                }
                PermissionRow(
                    title = "المنبهات الدقيقة",
                    description = "ليرن المنبه في الدقيقة المحددة بالضبط حتى في وضع توفير الطاقة.",
                    granted = status.exactAlarms,
                ) { Permissions.openExactAlarmSettings(context) }
                PermissionRow(
                    title = "شاشة التنبيه الكاملة",
                    description = "لإظهار شاشة الإنذار فوق شاشة القفل.",
                    granted = status.fullScreen,
                ) { Permissions.openFullScreenSettings(context) }
                PermissionRow(
                    title = "استثناء من توفير البطارية",
                    description = "يمنع النظام من إيقاف التطبيق في الخلفية (مُستحسن بقوة).",
                    granted = status.batteryUnrestricted,
                ) { Permissions.requestIgnoreBatteryOptimizations(context) }
            }

            Permissions.manufacturerTip()?.let { tip ->
                Block("نصيحة خاصة بهاتفك") {
                    Text(tip, color = DragonColors.Text, fontSize = 14.sp)
                    OutlinedButton(onClick = { Permissions.openAppDetails(context) }) {
                        Text("فتح إعدادات التطبيق")
                    }
                }
            }

            Block("التنبيه") {
                SwitchRow(
                    title = "الاهتزاز أثناء التنبيه",
                    checked = settings.vibrate,
                ) { v -> scope.launch { app.settings.setVibrate(v) } }
                SwitchRow(
                    title = "رفع صوت المنبه تلقائياً إذا كان منخفضاً",
                    checked = settings.boostVolume,
                ) { v -> scope.launch { app.settings.setBoostVolume(v) } }
                Text("مدة الغفوة الافتراضية للتذكيرات الجديدة", color = DragonColors.TextDim, fontSize = 13.sp)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    SNOOZE_OPTIONS.forEach { m ->
                        FilterChip(
                            selected = settings.defaultSnooze == m,
                            onClick = { scope.launch { app.settings.setDefaultSnooze(m) } },
                            label = { Text("$m دقائق") },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = DragonColors.Green,
                                selectedLabelColor = DragonColors.GoldLight,
                            ),
                        )
                    }
                }
            }

            Block("اختبار سريع") {
                Text(
                    "أنشئ تذكيراً يرن بعد دقيقة واحدة، ثم أغلق التطبيق أو اقفل الشاشة وانتظر.",
                    color = DragonColors.TextDim,
                    fontSize = 13.sp,
                )
                Button(
                    onClick = {
                        scope.launch {
                            app.repository.createQuickTest()
                            Toast.makeText(context, "سيرن التذكير التجريبي بعد دقيقة 🐉", Toast.LENGTH_LONG).show()
                        }
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = DragonColors.Gold,
                        contentColor = DragonColors.Black,
                    ),
                    modifier = Modifier.fillMaxWidth(),
                ) { Text("تذكير تجريبي بعد دقيقة", fontWeight = FontWeight.Bold) }
            }

            Block("الخصوصية") {
                Text(
                    "• كل البيانات محفوظة على هاتفك فقط، ولا يحتاج التطبيق إلى إنترنت أو حساب.\n" +
                        "• لا تُرسل أي أرقام أو رسائل إلى أي خادم.\n" +
                        "• التطبيق لا يجري أي اتصال تلقائياً؛ زر «اتصال الآن» يفتح لوحة الاتصال فقط وأنت من يضغط اتصال.",
                    color = DragonColors.Text,
                    fontSize = 14.sp,
                )
            }

            Block("👨‍💻 مطوّر التطبيق") {
                Text(
                    "تابع صفحتنا على فيسبوك للتحديثات الجديدة والاقتراحات والدعم.",
                    color = DragonColors.Text,
                    fontSize = 14.sp,
                )
                Button(
                    onClick = {
                        Contact.start(
                            context,
                            Intent(Intent.ACTION_VIEW, Uri.parse(DEVELOPER_FACEBOOK_URL))
                                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
                            "لا يوجد متصفح لفتح الرابط",
                        )
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = Color(0xFF1877F2),
                        contentColor = Color.White,
                    ),
                    modifier = Modifier.fillMaxWidth(),
                ) { Text("📘 صفحتنا على فيسبوك", fontWeight = FontWeight.Bold) }
            }

            Column(
                Modifier.fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                DragonLogo(size = 64.dp)
                Text("DRAGON REMINDER", color = DragonColors.Gold, fontWeight = FontWeight.Black)
                Text(
                    "الإصدار 1.1.0",
                    color = DragonColors.TextDim,
                    fontSize = 12.sp,
                    textAlign = TextAlign.Center,
                )
                Spacer(Modifier.height(16.dp))
            }
        }
    }
}

@Composable
private fun Block(title: String, content: @Composable ColumnScope.() -> Unit) {
    Card(
        colors = CardDefaults.cardColors(containerColor = DragonColors.Card),
        shape = RoundedCornerShape(16.dp),
        border = BorderStroke(1.dp, DragonColors.Outline),
    ) {
        Column(
            Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Text(title, color = DragonColors.Gold, fontWeight = FontWeight.Bold)
            content()
        }
    }
}

@Composable
private fun PermissionRow(title: String, description: String, granted: Boolean, onFix: () -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text(if (granted) "✅" else "⚠️", fontSize = 20.sp)
        Spacer(Modifier.width(10.dp))
        Column(Modifier.weight(1f)) {
            Text(title, fontWeight = FontWeight.SemiBold, color = DragonColors.Text)
            Text(description, fontSize = 12.sp, color = DragonColors.TextDim)
        }
        if (!granted) {
            Spacer(Modifier.width(8.dp))
            Button(
                onClick = onFix,
                colors = ButtonDefaults.buttonColors(
                    containerColor = DragonColors.Green,
                    contentColor = DragonColors.GoldLight,
                ),
            ) { Text("تفعيل") }
        }
    }
}

@Composable
private fun SwitchRow(title: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text(title, modifier = Modifier.weight(1f), color = DragonColors.Text)
        Switch(
            checked = checked,
            onCheckedChange = onChange,
            colors = SwitchDefaults.colors(
                checkedThumbColor = DragonColors.Black,
                checkedTrackColor = DragonColors.Gold,
            ),
        )
    }
}

const val DEVELOPER_FACEBOOK_URL = "https://www.facebook.com/share/1DtpmwzTfm/"
