package com.dragon.reminder.ui.edit

import android.app.Activity
import android.content.Intent
import android.media.MediaPlayer
import android.media.RingtoneManager
import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.DateRange
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.Phone
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.IntentCompat
import androidx.lifecycle.viewmodel.compose.viewModel
import com.dragon.reminder.alarm.Sounds
import com.dragon.reminder.domain.ReminderType
import com.dragon.reminder.domain.RepeatMode
import com.dragon.reminder.domain.SNOOZE_OPTIONS
import com.dragon.reminder.dragonApp
import com.dragon.reminder.ui.components.DragonDatePickerDialog
import com.dragon.reminder.ui.components.DragonTimePickerDialog
import com.dragon.reminder.ui.theme.DragonColors
import com.dragon.reminder.util.Fmt
import com.dragon.reminder.util.Contact
import com.dragon.reminder.domain.Money
import com.dragon.reminder.domain.PRE_REMINDER_OPTIONS
import com.dragon.reminder.domain.WhatsApp
import com.dragon.reminder.domain.preReminderLabel
import com.dragon.reminder.ui.clients.ClientAvatar
import com.dragon.reminder.ui.clients.ClientEditDialog
import com.dragon.reminder.ui.clients.ClientPickerDialog
import androidx.lifecycle.compose.collectAsStateWithLifecycle

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class, ExperimentalFoundationApi::class)
@Composable
fun EditReminderScreen(id: Long, initialClientId: Long? = null, onDone: () -> Unit) {
    val context = LocalContext.current
    val app = context.dragonApp
    val vm: EditViewModel = viewModel(key = "edit_${id}_$initialClientId") { EditViewModel(app, id, initialClientId) }
    val clients by vm.clients.collectAsStateWithLifecycle(initialValue = emptyList())
    var showClientPicker by remember { mutableStateOf(false) }
    var addingClient by remember { mutableStateOf(false) }

    var showDate by remember { mutableStateOf(false) }
    var showTime by remember { mutableStateOf(false) }

    // Sound preview
    var preview by remember { mutableStateOf<MediaPlayer?>(null) }
    fun stopPreview() {
        preview?.let { try { it.stop() } catch (_: Exception) { }; it.release() }
        preview = null
    }
    DisposableEffect(Unit) { onDispose { stopPreview() } }

    val ringtonePicker = rememberLauncherForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) { result ->
        if (result.resultCode == Activity.RESULT_OK) {
            val uri = result.data?.let {
                IntentCompat.getParcelableExtra(it, RingtoneManager.EXTRA_RINGTONE_PICKED_URI, Uri::class.java)
            }
            if (uri != null) vm.setSound(uri.toString(), Sounds.displayName(context, uri))
        }
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        if (vm.isNew) "تذكير جديد" else "تعديل التذكير",
                        color = DragonColors.Gold,
                        fontWeight = FontWeight.Bold,
                    )
                },
                navigationIcon = {
                    IconButton(onClick = onDone) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "رجوع")
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = DragonColors.Black),
            )
        },
        bottomBar = {
            Surface(color = DragonColors.Black) {
                Column(
                    Modifier
                        .fillMaxWidth()
                        .navigationBarsPadding()
                        .imePadding()
                        .padding(horizontal = 16.dp, vertical = 10.dp)
                ) {
                    vm.error?.let {
                        Text(it, color = DragonColors.Danger, fontSize = 14.sp)
                        Spacer(Modifier.height(6.dp))
                    }
                    Button(
                        onClick = {
                            stopPreview()
                            vm.save { _ ->
                                val msg = if (app.repository.canScheduleExact()) {
                                    "تم حفظ التذكير ✓ سيرن ${Fmt.dateTime(vm.triggerMillis())}"
                                } else {
                                    "تم الحفظ، لكن صلاحية المنبهات الدقيقة غير مفعّلة وقد يتأخر الرنين"
                                }
                                Toast.makeText(context, msg, Toast.LENGTH_LONG).show()
                                onDone()
                            }
                        },
                        enabled = !vm.saving && vm.loaded,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(56.dp),
                        shape = RoundedCornerShape(16.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = DragonColors.Gold,
                            contentColor = DragonColors.Black,
                        ),
                    ) {
                        if (vm.saving) {
                            CircularProgressIndicator(Modifier.height(22.dp).width(22.dp), color = DragonColors.Black)
                        } else {
                            Text("حفظ التذكير", fontSize = 18.sp, fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
        },
    ) { padding ->
        Column(
            Modifier
                .padding(padding)
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 14.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Section("👤 العميل") {
                OutlinedButton(
                    onClick = { showClientPicker = true },
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(14.dp),
                    border = BorderStroke(1.dp, DragonColors.Gold.copy(alpha = 0.5f)),
                ) {
                    val name = vm.clientName
                    if (name != null) {
                        ClientAvatar(name, 28.dp)
                        Spacer(Modifier.width(8.dp))
                        Text(name, color = DragonColors.Text, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
                        Text("تغيير", color = DragonColors.Gold, fontSize = 13.sp)
                    } else {
                        Text("اختيار عميل (اختياري)", color = DragonColors.TextDim, modifier = Modifier.weight(1f))
                        Text("➕", fontSize = 16.sp)
                    }
                }
            }

            Section("التفاصيل") {
                OutlinedTextField(
                    value = vm.title,
                    onValueChange = { vm.title = it; vm.error = null },
                    label = { Text("عنوان التذكير *") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                    colors = fieldColors(),
                )
                OutlinedTextField(
                    value = vm.message,
                    onValueChange = { vm.message = it },
                    label = { Text("نص الرسالة / التفاصيل") },
                    minLines = 2,
                    maxLines = 5,
                    modifier = Modifier.fillMaxWidth(),
                    colors = fieldColors(),
                )
                OutlinedTextField(
                    value = vm.phone,
                    onValueChange = vm::onPhoneChange,
                    label = { Text("رقم الهاتف (اختياري)") },
                    leadingIcon = { Icon(Icons.Filled.Phone, null) },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                    modifier = Modifier.fillMaxWidth(),
                    colors = fieldColors(),
                )
            }

            Section("الموعد") {
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    PickerButton(
                        icon = { Icon(Icons.Filled.DateRange, null) },
                        label = "التاريخ",
                        value = Fmt.date(vm.date),
                        modifier = Modifier.weight(1.4f),
                    ) { showDate = true }
                    PickerButton(
                        icon = { Text("🕒") },
                        label = "الساعة",
                        value = Fmt.time(vm.time.hour, vm.time.minute),
                        modifier = Modifier.weight(1f),
                    ) { showTime = true }
                }
            }

            Section("نوع التذكير") {
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    ReminderType.entries.forEach { t ->
                        Chip(selected = vm.type == t, label = "${t.emoji} ${t.label}") { vm.type = t }
                    }
                }
            }

            if (vm.type == ReminderType.COLLECTION) {
                Section("💰 مبلغ التحصيل") {
                    OutlinedTextField(
                        value = vm.amountText,
                        onValueChange = vm::onAmountChange,
                        label = { Text("المبلغ المطلوب تحصيله") },
                        suffix = { Text(Money.CURRENCY) },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        modifier = Modifier.fillMaxWidth(),
                        colors = fieldColors(),
                    )
                }
            }

            Section("⏳ تذكير مسبق قبل الموعد") {
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    PRE_REMINDER_OPTIONS.forEach { (minutes, label) ->
                        Chip(selected = vm.preReminderMinutes == minutes, label = label) {
                            vm.preReminderMinutes = minutes
                        }
                    }
                }
                if (vm.preReminderMinutes > 0) {
                    Text(
                        "سيصلك إشعار خفيف ${preReminderLabel(vm.preReminderMinutes)}، ثم يرن المنبه في موعده.",
                        fontSize = 12.sp,
                        color = DragonColors.TextDim,
                    )
                }
            }

            if (vm.phone.isNotBlank()) {
                Section("💬 رسالة واتساب الجاهزة") {
                    val template = vm.whatsappMessage.ifBlank { WhatsApp.defaultTemplate(vm.type) }
                    OutlinedTextField(
                        value = vm.whatsappMessage,
                        onValueChange = { vm.whatsappMessage = it },
                        placeholder = { Text(WhatsApp.defaultTemplate(vm.type), fontSize = 13.sp) },
                        minLines = 2,
                        maxLines = 5,
                        modifier = Modifier.fillMaxWidth(),
                        colors = fieldColors(),
                    )
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf("{الاسم}", "{المبلغ}", "{التاريخ}", "{الوقت}").forEach { tag ->
                            Chip(selected = false, label = "+ $tag") {
                                val base = vm.whatsappMessage.ifBlank { WhatsApp.defaultTemplate(vm.type) }
                                vm.whatsappMessage = base.trimEnd() + " " + tag
                            }
                        }
                    }
                    val preview = WhatsApp.fill(
                        template,
                        vm.clientName,
                        Money.parse(vm.amountText),
                        Fmt.date(vm.date),
                        Fmt.time(vm.time.hour, vm.time.minute),
                    )
                    Text("معاينة:", fontSize = 12.sp, color = DragonColors.TextDim)
                    Text(preview, fontSize = 14.sp, color = DragonColors.Text)
                    TextButton(onClick = { Contact.whatsapp(context, vm.phone, preview) }) {
                        Text("💬 تجربة الآن في واتساب", color = DragonColors.GreenBright)
                    }
                    Text(
                        "عند حلول الموعد يظهر زر «واتساب» في شاشة التنبيه ويفتح المحادثة بهذه الرسالة؛ أنت من يضغط إرسال.",
                        fontSize = 12.sp,
                        color = DragonColors.TextDim,
                    )
                }
            }

            Section("التكرار") {
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    RepeatMode.entries.forEach { m ->
                        Chip(selected = vm.repeat == m, label = m.label) { vm.repeat = m }
                    }
                }
            }

            Section("مدة الغفوة") {
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    SNOOZE_OPTIONS.forEach { m ->
                        Chip(selected = vm.snoozeMinutes == m, label = "$m دقائق") { vm.snoozeMinutes = m }
                    }
                }
            }

            Section("صوت التنبيه") {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Filled.Notifications, null, tint = DragonColors.Gold)
                    Spacer(Modifier.width(8.dp))
                    Text(vm.soundName, modifier = Modifier.weight(1f), fontWeight = FontWeight.SemiBold)
                    TextButton(onClick = {
                        if (preview != null) {
                            stopPreview()
                        } else {
                            val uri = vm.soundUri?.let(Uri::parse) ?: Sounds.builtinUri(context)
                            preview = Sounds.createPlayer(context, uri, looping = false)?.also { it.start() }
                            if (preview == null) {
                                Toast.makeText(context, "تعذّر تشغيل هذه النغمة", Toast.LENGTH_SHORT).show()
                            }
                        }
                    }) {
                        Icon(Icons.Filled.PlayArrow, null)
                        Text(if (preview != null) "إيقاف" else "تجربة")
                    }
                }
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    Chip(selected = vm.soundUri == null, label = "🐉 صوت التنين") {
                        stopPreview(); vm.setSound(null, Sounds.BUILTIN_NAME)
                    }
                    Chip(selected = vm.soundUri == Sounds.systemAlarmUri, label = "⏰ منبه الهاتف") {
                        stopPreview(); vm.setSound(Sounds.systemAlarmUri, Sounds.SYSTEM_ALARM_NAME)
                    }
                    Chip(selected = vm.soundUri == Sounds.systemRingtoneUri, label = "📳 نغمة الرنين") {
                        stopPreview(); vm.setSound(Sounds.systemRingtoneUri, Sounds.SYSTEM_RINGTONE_NAME)
                    }
                    val custom = vm.soundUri != null &&
                        vm.soundUri != Sounds.systemAlarmUri && vm.soundUri != Sounds.systemRingtoneUri
                    Chip(selected = custom, label = "🎵 اختيار نغمة…") {
                        stopPreview()
                        val intent = Intent(RingtoneManager.ACTION_RINGTONE_PICKER)
                            .putExtra(RingtoneManager.EXTRA_RINGTONE_TYPE, RingtoneManager.TYPE_ALL)
                            .putExtra(RingtoneManager.EXTRA_RINGTONE_TITLE, "اختر صوت التنبيه")
                            .putExtra(RingtoneManager.EXTRA_RINGTONE_SHOW_SILENT, false)
                            .putExtra(RingtoneManager.EXTRA_RINGTONE_SHOW_DEFAULT, true)
                            .putExtra(
                                RingtoneManager.EXTRA_RINGTONE_EXISTING_URI,
                                vm.soundUri?.let(Uri::parse),
                            )
                        try {
                            ringtonePicker.launch(intent)
                        } catch (e: Exception) {
                            Toast.makeText(context, "منتقي النغمات غير متوفر", Toast.LENGTH_SHORT).show()
                        }
                    }
                }
            }
            Spacer(Modifier.height(12.dp))
        }
    }

    if (showClientPicker) {
        ClientPickerDialog(
            clients = clients,
            selectedId = vm.clientId,
            onDismiss = { showClientPicker = false },
            onPick = { c -> vm.selectClient(c); showClientPicker = false },
            onAddNew = { showClientPicker = false; addingClient = true },
        )
    }
    if (addingClient) {
        ClientEditDialog(
            initial = null,
            onDismiss = { addingClient = false },
            onSave = { c -> vm.addClient(c); addingClient = false },
        )
    }

    if (showDate) {
        DragonDatePickerDialog(
            initial = vm.date,
            allowPast = false,
            onDismiss = { showDate = false },
            onPicked = { vm.date = it; vm.error = null },
        )
    }
    if (showTime) {
        DragonTimePickerDialog(
            initialHour = vm.time.hour,
            initialMinute = vm.time.minute,
            onDismiss = { showTime = false },
            onPicked = { h, m -> vm.time = java.time.LocalTime.of(h, m); vm.error = null },
        )
    }
}

@Composable
private fun fieldColors() = OutlinedTextFieldDefaults.colors(
    focusedBorderColor = DragonColors.Gold,
    focusedLabelColor = DragonColors.Gold,
    unfocusedBorderColor = DragonColors.Outline,
    cursorColor = DragonColors.Gold,
)

@Composable
private fun Section(title: String, content: @Composable ColumnScope.() -> Unit) {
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
            Text(title, color = DragonColors.Gold, fontWeight = FontWeight.Bold, fontSize = 15.sp)
            content()
        }
    }
}

@Composable
private fun Chip(selected: Boolean, label: String, onClick: () -> Unit) {
    FilterChip(
        selected = selected,
        onClick = onClick,
        label = { Text(label) },
        colors = FilterChipDefaults.filterChipColors(
            selectedContainerColor = DragonColors.Green,
            selectedLabelColor = DragonColors.GoldLight,
        ),
    )
}

@Composable
private fun PickerButton(
    icon: @Composable () -> Unit,
    label: String,
    value: String,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
) {
    OutlinedButton(
        onClick = onClick,
        modifier = modifier,
        shape = RoundedCornerShape(14.dp),
        border = BorderStroke(1.dp, DragonColors.Gold.copy(alpha = 0.5f)),
    ) {
        Column(horizontalAlignment = Alignment.Start, modifier = Modifier.fillMaxWidth()) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                icon()
                Spacer(Modifier.width(6.dp))
                Text(label, fontSize = 12.sp, color = DragonColors.TextDim)
            }
            Text(value, color = DragonColors.Text, fontWeight = FontWeight.SemiBold, fontSize = 14.sp)
        }
    }
}
