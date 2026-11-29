package com.dragon.reminder.ui.farm

import android.widget.Toast
import androidx.compose.foundation.BorderStroke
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
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.dragon.reminder.data.FarmBatch
import com.dragon.reminder.domain.AnimalType
import com.dragon.reminder.domain.FarmSchedule
import com.dragon.reminder.domain.PRE_REMINDER_OPTIONS
import com.dragon.reminder.domain.VaccineStep
import com.dragon.reminder.dragonApp
import com.dragon.reminder.ui.clients.dragonFieldColors
import com.dragon.reminder.ui.components.DragonDatePickerDialog
import com.dragon.reminder.ui.components.DragonTimePickerDialog
import com.dragon.reminder.ui.theme.DragonColors
import com.dragon.reminder.util.Fmt
import kotlinx.coroutines.launch
import java.time.LocalDate

/** Editable row of the program; texts kept raw while typing. */
class StepDraft(day: String = "", name: String = "", method: String = "") {
    var day by mutableStateOf(day)
    var name by mutableStateOf(name)
    var method by mutableStateOf(method)
    fun toStep(): VaccineStep? {
        val d = day.trim().toIntOrNull() ?: return null
        return VaccineStep(d, name.trim(), method.trim()).takeIf { it.isValid }
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun BatchEditScreen(batchId: Long, onDone: (Long) -> Unit, onBack: () -> Unit) {
    val context = LocalContext.current
    val app = context.dragonApp
    val scope = rememberCoroutineScope()
    val isNew = batchId == 0L

    var original by remember { mutableStateOf<FarmBatch?>(null) }
    var name by remember { mutableStateOf("") }
    var type by remember { mutableStateOf(AnimalType.DEFAULT) }
    var start by remember { mutableStateOf(LocalDate.now()) }
    var countText by remember { mutableStateOf("") }
    var notes by remember { mutableStateOf("") }
    var hour by remember { mutableIntStateOf(8) }
    var minute by remember { mutableIntStateOf(0) }
    var pre by remember { mutableIntStateOf(24 * 60) }
    val steps = remember { mutableStateListOf(StepDraft()) }
    var saveProgram by remember { mutableStateOf(false) }
    var programName by remember { mutableStateOf("") }
    var error by remember { mutableStateOf<String?>(null) }
    var saving by remember { mutableStateOf(false) }

    var showDate by remember { mutableStateOf(false) }
    var showTime by remember { mutableStateOf(false) }
    var showPrograms by remember { mutableStateOf(false) }
    var showRepeat by remember { mutableStateOf(false) }
    val programsFlow = remember { app.farm.observePrograms() }
    val programs by programsFlow.collectAsStateWithLifecycle(initialValue = emptyList())

    LaunchedEffect(batchId) {
        if (!isNew) {
            app.farm.getBatch(batchId)?.let { b ->
                original = b
                name = b.name
                type = AnimalType.from(b.animalType)
                start = LocalDate.ofEpochDay(b.startEpochDay)
                countText = b.count?.toString().orEmpty()
                notes = b.notes
                hour = b.remindHour
                minute = b.remindMinute
                pre = b.preReminderMinutes
            }
        }
    }

    fun save() {
        if (name.isBlank()) { error = "اكتب اسم الدفعة (مثلاً: دفعة نوفمبر – عنبر 1)"; return }
        val validSteps = steps.mapNotNull { it.toStep() }
        if (isNew && validSteps.isEmpty()) { error = "أضف جرعة واحدة على الأقل في البرنامج"; return }
        if (saveProgram && programName.isBlank()) { error = "اكتب اسماً للبرنامج المحفوظ"; return }
        error = null
        saving = true
        val batch = (original ?: FarmBatch(name = "", animalType = type.name, startEpochDay = 0)).copy(
            name = name.trim(),
            animalType = type.name,
            startEpochDay = start.toEpochDay(),
            count = countText.trim().toIntOrNull(),
            notes = notes.trim(),
            remindHour = hour,
            remindMinute = minute,
            preReminderMinutes = pre,
        )
        scope.launch {
            val id = if (isNew) {
                if (saveProgram) app.farm.saveProgram(programName.trim(), type.name, validSteps)
                app.farm.createBatch(batch, validSteps)
            } else {
                app.farm.updateBatch(batch); batch.id
            }
            saving = false
            Toast.makeText(context, if (isNew) "تم إنشاء الدفعة و${validSteps.size} موعد ✓" else "تم الحفظ ✓", Toast.LENGTH_LONG).show()
            onDone(id)
        }
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            TopAppBar(
                title = { Text(if (isNew) "دفعة عجول جديدة" else "تعديل الدفعة", color = DragonColors.Gold, fontWeight = FontWeight.Bold) },
                navigationIcon = {
                    IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "رجوع") }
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
                    error?.let { Text(it, color = DragonColors.Danger, fontSize = 14.sp) }
                    Button(
                        onClick = { save() },
                        enabled = !saving,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(54.dp),
                        shape = RoundedCornerShape(16.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = DragonColors.Gold, contentColor = DragonColors.Black),
                    ) { Text(if (isNew) "حفظ وإنشاء المواعيد" else "حفظ التعديلات", fontSize = 17.sp, fontWeight = FontWeight.Bold) }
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
            Block("بيانات الدفعة") {
                OutlinedTextField(
                    value = name, onValueChange = { name = it; error = null },
                    label = { Text("اسم الدفعة *") }, singleLine = true,
                    modifier = Modifier.fillMaxWidth(), colors = dragonFieldColors(),
                )
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    AnimalType.entries.forEach { t ->
                        Chip(type == t, "${t.emoji} ${t.label}") { type = t }
                    }
                }
                OutlinedTextField(
                    value = countText, onValueChange = { countText = it.filter { c -> c.isDigit() }.take(7) },
                    label = { Text("عدد الرؤوس") }, singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    modifier = Modifier.fillMaxWidth(), colors = dragonFieldColors(),
                )
                OutlinedTextField(
                    value = notes, onValueChange = { notes = it },
                    label = { Text("ملاحظات (المصدر، السلالة، رقم العنبر…)") }, minLines = 2, maxLines = 4,
                    modifier = Modifier.fillMaxWidth(), colors = dragonFieldColors(),
                )
            }

            Block("المواعيد") {
                OutlinedButton(onClick = { showDate = true }, modifier = Modifier.fillMaxWidth()) {
                    Text("📅 تاريخ دخول المزرعة (اليوم 0): ${Fmt.date(start)}", color = DragonColors.Text)
                }
                OutlinedButton(onClick = { showTime = true }, modifier = Modifier.fillMaxWidth()) {
                    Text("🕒 ساعة التنبيه في يوم كل جرعة: ${Fmt.time(hour, minute)}", color = DragonColors.Text)
                }
                Text("تذكير مسبق", color = DragonColors.TextDim, fontSize = 13.sp)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    PRE_REMINDER_OPTIONS.forEach { (m, label) -> Chip(pre == m, label) { pre = m } }
                }
                if (!isNew) {
                    Text(
                        "تغيير التاريخ أو الساعة ينقل كل الجرعات القادمة تلقائياً. لإضافة جرعات أو حذفها افتح صفحة الدفعة.",
                        fontSize = 12.sp, color = DragonColors.GoldLight,
                    )
                }
            }

            if (isNew) {
                Block("💉 برنامج التحصينات والتجريع") {
                    Text(
                        "اكتب البرنامج كما حدده الطبيب البيطري. «اليوم» = عدد الأيام بعد دخول المزرعة.",
                        fontSize = 12.sp, color = DragonColors.TextDim,
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(onClick = { showPrograms = true }, modifier = Modifier.weight(1f)) {
                            Text("📋 برنامج محفوظ", fontSize = 13.sp)
                        }
                        OutlinedButton(onClick = { showRepeat = true }, modifier = Modifier.weight(1f)) {
                            Text("🔁 جرعات متكررة", fontSize = 13.sp)
                        }
                    }
                    steps.forEachIndexed { index, d ->
                        StepEditor(d, onDelete = { if (steps.size > 1) steps.removeAt(index) else steps[0] = StepDraft() })
                    }
                    TextButton(onClick = { steps.add(StepDraft()) }) {
                        Text("➕ إضافة جرعة", color = DragonColors.Gold, fontWeight = FontWeight.Bold)
                    }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Checkbox(checked = saveProgram, onCheckedChange = { saveProgram = it })
                        Text("حفظ هذا البرنامج لاستخدامه مع دفعات قادمة", fontSize = 14.sp)
                    }
                    if (saveProgram) {
                        OutlinedTextField(
                            value = programName, onValueChange = { programName = it },
                            label = { Text("اسم البرنامج") }, singleLine = true,
                            modifier = Modifier.fillMaxWidth(), colors = dragonFieldColors(),
                        )
                    }
                    val past = steps.mapNotNull { it.toStep() }.count {
                        FarmSchedule.dueAt(start.toEpochDay(), it.dayAge, hour, minute) <= System.currentTimeMillis()
                    }
                    if (past > 0) {
                        Text(
                            "ℹ️ $past جرعة موعدها فات بالفعل وستُسجَّل كمنفّذة ولن ترن.",
                            fontSize = 12.sp, color = DragonColors.GoldLight,
                        )
                    }
                }
            }
            Spacer(Modifier.height(12.dp))
        }
    }

    if (showDate) {
        DragonDatePickerDialog(initial = start, allowPast = true, onDismiss = { showDate = false }, onPicked = { start = it })
    }
    if (showTime) {
        DragonTimePickerDialog(hour, minute, onDismiss = { showTime = false }) { h, m -> hour = h; minute = m }
    }
    if (showPrograms) {
        AlertDialog(
            onDismissRequest = { showPrograms = false },
            title = { Text("البرامج المحفوظة") },
            text = {
                Column(Modifier.verticalScroll(rememberScrollState())) {
                    if (programs.isEmpty()) Text("لا توجد برامج محفوظة بعد. احفظ برنامجك عند إنشاء أول دفعة.", color = DragonColors.TextDim)
                    programs.forEach { p ->
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            TextButton(onClick = {
                                steps.clear()
                                p.stepList().forEach { s -> steps.add(StepDraft(s.dayAge.toString(), s.name, s.method)) }
                                if (steps.isEmpty()) steps.add(StepDraft())
                                type = AnimalType.from(p.animalType)
                                showPrograms = false
                            }, modifier = Modifier.weight(1f)) {
                                Text("${AnimalType.from(p.animalType).emoji} ${p.name} (${p.stepList().size} جرعة)", modifier = Modifier.fillMaxWidth())
                            }
                            IconButton(onClick = { scope.launch { app.farm.deleteProgram(p.id) } }) {
                                Icon(Icons.Filled.Delete, "حذف", tint = DragonColors.Danger)
                            }
                        }
                    }
                }
            },
            confirmButton = { TextButton(onClick = { showPrograms = false }) { Text("إغلاق") } },
        )
    }
    if (showRepeat) {
        RepeatDosesDialog(onDismiss = { showRepeat = false }) { generated ->
            steps.removeAll { it.toStep() == null && it.name.isBlank() }
            generated.forEach { s -> steps.add(StepDraft(s.dayAge.toString(), s.name, s.method)) }
            if (steps.isEmpty()) steps.add(StepDraft())
            showRepeat = false
        }
    }
}

@Composable
fun StepEditor(d: StepDraft, onDelete: () -> Unit) {
    Card(
        colors = CardDefaults.cardColors(containerColor = DragonColors.CardHigh),
        shape = RoundedCornerShape(12.dp),
    ) {
        Column(Modifier.padding(8.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                OutlinedTextField(
                    value = d.day, onValueChange = { d.day = it.filter { c -> c.isDigit() }.take(4) },
                    label = { Text("اليوم") }, singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    modifier = Modifier.width(84.dp), colors = dragonFieldColors(),
                )
                Spacer(Modifier.width(6.dp))
                OutlinedTextField(
                    value = d.name, onValueChange = { d.name = it },
                    label = { Text("اللقاح / العلاج") }, singleLine = true,
                    modifier = Modifier.weight(1f), colors = dragonFieldColors(),
                )
                IconButton(onClick = onDelete) { Icon(Icons.Filled.Delete, "حذف", tint = DragonColors.Danger) }
            }
            OutlinedTextField(
                value = d.method, onValueChange = { d.method = it },
                label = { Text("الطريقة / الجرعة (اختياري)") }, singleLine = true,
                modifier = Modifier.fillMaxWidth(), colors = dragonFieldColors(),
            )
        }
    }
}

@Composable
fun RepeatDosesDialog(onDismiss: () -> Unit, onAdd: (List<VaccineStep>) -> Unit) {
    var name by remember { mutableStateOf("") }
    var method by remember { mutableStateOf("") }
    var from by remember { mutableStateOf("0") }
    var every by remember { mutableStateOf("90") }
    var to by remember { mutableStateOf("360") }
    val preview = FarmSchedule.repeatedSteps(name, method, from.toIntOrNull() ?: -1, every.toIntOrNull() ?: 0, to.toIntOrNull() ?: -1)
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("🔁 جرعات متكررة") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text("مثال: تجريع ديدان كل 90 يوماً، أو فيتامينات كل 30 يوماً.", fontSize = 12.sp, color = DragonColors.TextDim)
                OutlinedTextField(name, { name = it }, label = { Text("الاسم") }, singleLine = true, modifier = Modifier.fillMaxWidth(), colors = dragonFieldColors())
                OutlinedTextField(method, { method = it }, label = { Text("الطريقة (اختياري)") }, singleLine = true, modifier = Modifier.fillMaxWidth(), colors = dragonFieldColors())
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    NumberField("من اليوم", from, { from = it }, Modifier.weight(1f))
                    NumberField("كل (يوم)", every, { every = it }, Modifier.weight(1f))
                    NumberField("حتى اليوم", to, { to = it }, Modifier.weight(1f))
                }
                Text(
                    if (preview.isEmpty()) "اكتب الاسم والأرقام" else "${preview.size} جرعة: أيام ${preview.joinToString("، ") { it.dayAge.toString() }}",
                    fontSize = 12.sp, color = DragonColors.GoldLight,
                )
            }
        },
        confirmButton = { TextButton(enabled = preview.isNotEmpty(), onClick = { onAdd(preview) }) { Text("إضافة", fontWeight = FontWeight.Bold) } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("إلغاء") } },
    )
}

@Composable
private fun NumberField(label: String, value: String, onChange: (String) -> Unit, modifier: Modifier) {
    OutlinedTextField(
        value = value, onValueChange = { onChange(it.filter { c -> c.isDigit() }.take(4)) },
        label = { Text(label, fontSize = 11.sp) }, singleLine = true,
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
        modifier = modifier, colors = dragonFieldColors(),
    )
}

@Composable
fun Block(title: String, content: @Composable ColumnScope.() -> Unit) {
    Card(
        colors = CardDefaults.cardColors(containerColor = DragonColors.Card),
        shape = RoundedCornerShape(16.dp),
        border = BorderStroke(1.dp, DragonColors.Outline),
    ) {
        Column(Modifier.fillMaxWidth().padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text(title, color = DragonColors.Gold, fontWeight = FontWeight.Bold, fontSize = 15.sp)
            content()
        }
    }
}

@Composable
fun Chip(selected: Boolean, label: String, onClick: () -> Unit) {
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
