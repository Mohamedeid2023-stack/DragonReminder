package com.dragon.reminder.ui.birthdays

import android.widget.Toast
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.dragon.reminder.data.Reminder
import com.dragon.reminder.domain.Birthdays
import com.dragon.reminder.domain.ReminderStatus
import com.dragon.reminder.domain.ReminderType
import com.dragon.reminder.domain.RepeatMode
import com.dragon.reminder.dragonApp
import com.dragon.reminder.ui.clients.dragonFieldColors
import com.dragon.reminder.ui.clients.sanitizePhone
import com.dragon.reminder.ui.components.DragonDatePickerDialog
import com.dragon.reminder.ui.components.DragonTimePickerDialog
import com.dragon.reminder.ui.theme.DragonColors
import com.dragon.reminder.util.Contact
import com.dragon.reminder.util.Fmt
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

private val WhatsAppGreen = Color(0xFF1FA855)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BirthdaysScreen(onBack: () -> Unit) {
    val context = LocalContext.current
    val app = context.dragonApp
    val flow = remember { app.repository.observeBirthdays() }
    val list by flow.collectAsStateWithLifecycle(initialValue = null)
    var editing by remember { mutableStateOf<Reminder?>(null) }
    var adding by remember { mutableStateOf(false) }
    val now = System.currentTimeMillis()

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            TopAppBar(
                title = { Text("🎂 أعياد الميلاد", color = DragonColors.Gold, fontWeight = FontWeight.Bold) },
                navigationIcon = { IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "رجوع") } },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = DragonColors.Black),
            )
        },
        floatingActionButton = {
            ExtendedFloatingActionButton(
                onClick = { adding = true },
                icon = { Icon(Icons.Filled.Add, null) },
                text = { Text("إضافة عيد ميلاد", fontWeight = FontWeight.Bold) },
                containerColor = DragonColors.Gold,
                contentColor = DragonColors.Black,
            )
        },
    ) { padding ->
        val sorted = list.orEmpty().sortedBy { it.nextFireAt() }
        if (list != null && sorted.isEmpty()) {
            Column(
                Modifier.padding(padding).fillMaxSize().padding(32.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center,
            ) {
                Text("🎂🎉", fontSize = 48.sp)
                Spacer(Modifier.height(12.dp))
                Text(
                    "أضف أعياد ميلاد أهلك وأصدقائك وعملائك.\nسيرن التطبيق كل سنة في يوم الميلاد، ويذكّرك قبلها بيوم، وزر واحد يرسل التهنئة على واتساب.",
                    textAlign = TextAlign.Center,
                    color = DragonColors.TextDim,
                )
            }
        } else {
            LazyColumn(
                modifier = Modifier.padding(padding).fillMaxSize(),
                contentPadding = PaddingValues(start = 12.dp, end = 12.dp, top = 10.dp, bottom = 100.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                items(sorted, key = { it.id }) { r -> BirthdayCard(r, now) { editing = r } }
            }
        }
    }

    if (adding) BirthdayDialog(initial = null, onDismiss = { adding = false })
    editing?.let { r -> BirthdayDialog(initial = r, onDismiss = { editing = null }) }
}

@Composable
private fun BirthdayCard(r: Reminder, now: Long, onClick: () -> Unit) {
    val context = LocalContext.current
    val at = r.nextFireAt()
    val days = Birthdays.daysUntil(at, now)
    val age = Birthdays.ageOn(r.birthYear, at)
    val isToday = days == 0L
    Card(
        onClick = onClick,
        colors = CardDefaults.cardColors(containerColor = if (isToday) DragonColors.GreenDeep else DragonColors.Card),
        border = BorderStroke(1.dp, if (isToday) DragonColors.Gold else DragonColors.Outline),
        shape = RoundedCornerShape(16.dp),
    ) {
        Column(Modifier.padding(14.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(if (isToday) "🎉" else "🎂", fontSize = 28.sp)
                Spacer(Modifier.width(10.dp))
                Column(Modifier.weight(1f)) {
                    Text(r.title, style = MaterialTheme.typography.titleMedium)
                    val date = Instant.ofEpochMilli(at).atZone(ZoneId.systemDefault()).toLocalDate()
                    Text(
                        Fmt.shortDate(date) + (age?.let { " • يُتم $it سنة" } ?: ""),
                        fontSize = 13.sp, color = DragonColors.TextDim,
                    )
                }
                Column(horizontalAlignment = Alignment.End) {
                    Text(
                        when {
                            isToday -> "اليوم!"
                            days == 1L -> "غداً"
                            else -> "بعد $days يوم"
                        },
                        color = if (days <= 7) DragonColors.Gold else DragonColors.TextDim,
                        fontWeight = FontWeight.Bold,
                    )
                }
            }
            val phone = r.phone
            if (!phone.isNullOrBlank()) {
                Spacer(Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(onClick = { Contact.dial(context, phone) }) { Text("📞 اتصال") }
                    OutlinedButton(
                        onClick = { Contact.whatsapp(context, phone, Contact.whatsappText(r, null)) },
                        border = BorderStroke(1.dp, WhatsAppGreen),
                    ) { Text("💬 تهنئة واتساب", color = WhatsAppGreen) }
                }
            }
        }
    }
}

@Composable
private fun BirthdayDialog(initial: Reminder?, onDismiss: () -> Unit) {
    val context = LocalContext.current
    val app = context.dragonApp
    val zone = ZoneId.systemDefault()
    val initialDate = initial?.let {
        val d = Instant.ofEpochMilli(it.triggerAt).atZone(zone).toLocalDate()
        it.birthYear?.let { y -> Birthdays.safeDate(y, d.monthValue, d.dayOfMonth) } ?: d
    } ?: LocalDate.now()
    val initialTime = initial?.let { Instant.ofEpochMilli(it.triggerAt).atZone(zone).toLocalTime() }

    var name by remember { mutableStateOf(initial?.title.orEmpty()) }
    var phone by remember { mutableStateOf(initial?.phone.orEmpty()) }
    var date by remember { mutableStateOf(initialDate) }
    var knowYear by remember { mutableStateOf(initial?.birthYear != null) }
    var hour by remember { mutableIntStateOf(initialTime?.hour ?: 9) }
    var minute by remember { mutableIntStateOf(initialTime?.minute ?: 0) }
    var dayBefore by remember { mutableStateOf(initial?.preReminderMinutes?.let { it > 0 } ?: true) }
    var message by remember { mutableStateOf(initial?.whatsappMessage.orEmpty()) }
    var showDate by remember { mutableStateOf(false) }
    var showTime by remember { mutableStateOf(false) }
    var confirmDelete by remember { mutableStateOf(false) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (initial == null) "🎂 عيد ميلاد جديد" else "تعديل عيد الميلاد") },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(name, { name = it }, label = { Text("الاسم *") }, singleLine = true,
                    modifier = Modifier.fillMaxWidth(), colors = dragonFieldColors())
                OutlinedButton(onClick = { showDate = true }, modifier = Modifier.fillMaxWidth()) {
                    Text("📅 " + if (knowYear) Fmt.date(date) else Fmt.shortDate(date), color = DragonColors.Text)
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Checkbox(checked = knowYear, onCheckedChange = { knowYear = it })
                    Text("أعرف سنة الميلاد (لعرض العمر)", fontSize = 13.sp)
                }
                OutlinedButton(onClick = { showTime = true }, modifier = Modifier.fillMaxWidth()) {
                    Text("🕒 ساعة التذكير: ${Fmt.time(hour, minute)}", color = DragonColors.Text)
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Checkbox(checked = dayBefore, onCheckedChange = { dayBefore = it })
                    Text("ذكّرني قبلها بيوم (لشراء هدية 🎁)", fontSize = 13.sp)
                }
                OutlinedTextField(phone, { phone = sanitizePhone(it) }, label = { Text("رقم الهاتف / واتساب") },
                    singleLine = true, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                    modifier = Modifier.fillMaxWidth(), colors = dragonFieldColors())
                if (phone.isNotBlank()) {
                    OutlinedTextField(message, { message = it },
                        label = { Text("رسالة التهنئة (اختياري)") },
                        placeholder = { Text("كل سنة وأنت طيب يا {الاسم} 🎂🎉", fontSize = 12.sp) },
                        minLines = 2, maxLines = 4, modifier = Modifier.fillMaxWidth(), colors = dragonFieldColors())
                }
                if (initial != null) {
                    TextButton(onClick = { confirmDelete = true }) { Text("🗑 حذف", color = DragonColors.Danger) }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = {
                if (name.isBlank()) {
                    Toast.makeText(context, "اكتب الاسم", Toast.LENGTH_SHORT).show()
                    return@TextButton
                }
                val next = Birthdays.nextOccurrence(date.monthValue, date.dayOfMonth, hour, minute, System.currentTimeMillis())
                val base = initial ?: Reminder(title = "", triggerAt = next)
                val r = base.copy(
                    title = name.trim(),
                    message = "🎂 عيد ميلاد ${name.trim()}",
                    phone = phone.trim().ifBlank { null },
                    triggerAt = next,
                    type = ReminderType.BIRTHDAY.name,
                    repeat = RepeatMode.YEARLY.name,
                    status = ReminderStatus.ACTIVE,
                    snoozedUntil = null,
                    completedAt = null,
                    preReminderMinutes = if (dayBefore) 24 * 60 else 0,
                    whatsappMessage = message.trim().ifBlank { null },
                    birthYear = if (knowYear) date.year else null,
                )
                // App-wide scope: the dialog closes right away and must not cancel the save.
                app.appScope.launch(Dispatchers.Main) {
                    app.repository.save(r)
                    Toast.makeText(context, "تم الحفظ ✓ أول تذكير ${Fmt.dateTime(next)}", Toast.LENGTH_LONG).show()
                }
                onDismiss()
            }) { Text("حفظ", fontWeight = FontWeight.Bold) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("إلغاء") } },
    )

    if (showDate) {
        DragonDatePickerDialog(initial = date, allowPast = true, onDismiss = { showDate = false }, onPicked = { date = it })
    }
    if (showTime) {
        DragonTimePickerDialog(hour, minute, onDismiss = { showTime = false }) { h, m -> hour = h; minute = m }
    }
    if (confirmDelete && initial != null) {
        AlertDialog(
            onDismissRequest = { confirmDelete = false },
            title = { Text("حذف عيد ميلاد ${initial.title}؟") },
            confirmButton = {
                TextButton(onClick = {
                    app.appScope.launch { app.repository.delete(initial.id) }
                    confirmDelete = false
                    onDismiss()
                }) { Text("حذف", color = DragonColors.Danger) }
            },
            dismissButton = { TextButton(onClick = { confirmDelete = false }) { Text("إلغاء") } },
        )
    }
}
