package com.dragon.reminder.ui.farm

import android.widget.Toast
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.dragon.reminder.data.Reminder
import com.dragon.reminder.domain.AnimalType
import com.dragon.reminder.domain.FarmSchedule
import com.dragon.reminder.domain.VaccineStep
import com.dragon.reminder.dragonApp
import com.dragon.reminder.ui.theme.DragonColors
import com.dragon.reminder.util.Fmt
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BatchDetailScreen(batchId: Long, onBack: () -> Unit, onEditBatch: (Long) -> Unit) {
    val context = LocalContext.current
    val app = context.dragonApp
    val scope = rememberCoroutineScope()
    val batchFlow = remember(batchId) { app.farm.observeBatch(batchId) }
    val dosesFlow = remember(batchId) { app.farm.observeBatchReminders(batchId) }
    val batch by batchFlow.collectAsStateWithLifecycle(initialValue = null)
    val doses by dosesFlow.collectAsStateWithLifecycle(initialValue = emptyList())

    var selected by remember { mutableStateOf<Reminder?>(null) }
    var adding by remember { mutableStateOf(false) }
    var confirmDelete by remember { mutableStateOf(false) }
    val now = System.currentTimeMillis()

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            TopAppBar(
                title = { Text(batch?.name ?: "الدفعة", color = DragonColors.Gold, fontWeight = FontWeight.Bold, maxLines = 1) },
                navigationIcon = { IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "رجوع") } },
                actions = {
                    IconButton(onClick = { onEditBatch(batchId) }) { Icon(Icons.Filled.Edit, "تعديل", tint = DragonColors.Gold) }
                    IconButton(onClick = { confirmDelete = true }) { Icon(Icons.Filled.Delete, "حذف", tint = DragonColors.Danger) }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = DragonColors.Black),
            )
        },
        floatingActionButton = {
            ExtendedFloatingActionButton(
                onClick = { adding = true },
                icon = { Icon(Icons.Filled.Add, null) },
                text = { Text("إضافة جرعة", fontWeight = FontWeight.Bold) },
                containerColor = DragonColors.Gold,
                contentColor = DragonColors.Black,
            )
        },
    ) { padding ->
        val b = batch
        LazyColumn(
            modifier = Modifier.padding(padding).fillMaxSize(),
            contentPadding = PaddingValues(start = 14.dp, end = 14.dp, top = 10.dp, bottom = 100.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            if (b != null) {
                item {
                    val type = AnimalType.from(b.animalType)
                    val age = FarmSchedule.ageInDays(b.startEpochDay, now)
                    Card(
                        colors = CardDefaults.cardColors(containerColor = DragonColors.GreenDeep),
                        border = BorderStroke(1.dp, DragonColors.Gold.copy(alpha = 0.4f)),
                        shape = RoundedCornerShape(16.dp),
                    ) {
                        Column(Modifier.fillMaxWidth().padding(14.dp)) {
                            Text("${type.emoji} ${type.label}", color = DragonColors.GoldLight, fontWeight = FontWeight.SemiBold)
                            Text(
                                if (age >= 0) "اليوم $age من الدخول" else "تدخل المزرعة بعد ${-age} يوم",
                                fontSize = 22.sp, fontWeight = FontWeight.Bold, color = DragonColors.Text,
                            )
                            Text(
                                "تاريخ الدخول: ${Fmt.date(java.time.LocalDate.ofEpochDay(b.startEpochDay))}",
                                fontSize = 13.sp, color = DragonColors.TextDim,
                            )
                            b.count?.let { Text("عدد الرؤوس: $it", fontSize = 13.sp, color = DragonColors.TextDim) }
                            if (b.notes.isNotBlank()) Text(b.notes, fontSize = 13.sp, color = DragonColors.TextDim)
                            val done = doses.count { !it.isActive() }
                            Text("تم $done من ${doses.size} جرعة", fontSize = 13.sp, color = DragonColors.Gold)
                        }
                    }
                }
                item { Text("💉 جدول الجرعات", color = DragonColors.Gold, fontWeight = FontWeight.Bold, modifier = Modifier.padding(top = 6.dp)) }
                items(doses, key = { it.id }) { r -> DoseRow(r, now) { selected = r } }
            }
        }
    }

    selected?.let { r ->
        val active = r.isActive()
        AlertDialog(
            onDismissRequest = { selected = null },
            title = { Text(r.title) },
            text = {
                Column {
                    Text(r.message, color = DragonColors.TextDim)
                    Text("الموعد: " + Fmt.dateTime(r.nextFireAt()))
                    if (!active) Text("✅ تمت", color = DragonColors.GreenBright)
                }
            },
            confirmButton = {
                if (active) {
                    TextButton(onClick = {
                        scope.launch { app.repository.markCompleted(r.id) }
                        Toast.makeText(context, "تم تسجيل الجرعة ✓", Toast.LENGTH_SHORT).show()
                        selected = null
                    }) { Text("✅ تمت الجرعة", fontWeight = FontWeight.Bold) }
                } else {
                    TextButton(onClick = {
                        scope.launch { app.repository.save(r.copy(status = "ACTIVE", completedAt = null)) }
                        selected = null
                    }) { Text("إلغاء التسجيل") }
                }
            },
            dismissButton = {
                Row {
                    TextButton(onClick = {
                        scope.launch { app.repository.delete(r.id) }
                        selected = null
                    }) { Text("حذف", color = DragonColors.Danger) }
                    TextButton(onClick = { selected = null }) { Text("إغلاق") }
                }
            },
        )
    }

    if (adding) {
        val b = batch
        val draft = remember { StepDraft() }
        AlertDialog(
            onDismissRequest = { adding = false },
            title = { Text("إضافة جرعة") },
            text = { StepEditor(draft, onDelete = { adding = false }) },
            confirmButton = {
                TextButton(onClick = {
                    val step: VaccineStep? = draft.toStep()
                    if (step == null || b == null) {
                        Toast.makeText(context, "اكتب اليوم واسم اللقاح", Toast.LENGTH_SHORT).show()
                    } else {
                        scope.launch { app.farm.addStep(b, step) }
                        adding = false
                    }
                }) { Text("إضافة", fontWeight = FontWeight.Bold) }
            },
            dismissButton = { TextButton(onClick = { adding = false }) { Text("إلغاء") } },
        )
    }

    if (confirmDelete) {
        AlertDialog(
            onDismissRequest = { confirmDelete = false },
            title = { Text("حذف الدفعة؟") },
            text = { Text("ستُحذف الدفعة وكل مواعيد جرعاتها ومنبهاتها.") },
            confirmButton = {
                TextButton(onClick = {
                    confirmDelete = false
                    scope.launch {
                        app.farm.deleteBatch(batchId)
                        onBack()
                    }
                }) { Text("حذف", color = DragonColors.Danger) }
            },
            dismissButton = { TextButton(onClick = { confirmDelete = false }) { Text("إلغاء") } },
        )
    }
}

@Composable
private fun DoseRow(r: Reminder, now: Long, onClick: () -> Unit) {
    val done = !r.isActive()
    val overdue = !done && r.nextFireAt() <= now
    Card(
        onClick = onClick,
        colors = CardDefaults.cardColors(containerColor = DragonColors.Card),
        border = BorderStroke(1.dp, if (overdue) DragonColors.Danger.copy(alpha = 0.7f) else DragonColors.Outline),
        shape = RoundedCornerShape(14.dp),
    ) {
        Row(Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(
                when {
                    done -> "✅"
                    overdue -> "⚠️"
                    else -> "⏳"
                },
                fontSize = 20.sp,
            )
            Spacer(Modifier.width(10.dp))
            Column(Modifier.weight(1f)) {
                Text(
                    r.title.removePrefix("💉 "),
                    fontWeight = FontWeight.SemiBold,
                    textDecoration = if (done) TextDecoration.LineThrough else null,
                    color = if (done) DragonColors.TextDim else DragonColors.Text,
                )
                val method = FarmSchedule.methodFrom(r.message)
                Text(
                    "اليوم ${r.batchDay ?: "-"}" + if (method.isNotBlank()) " • $method" else "",
                    fontSize = 12.sp, color = DragonColors.TextDim,
                )
            }
            Text(Fmt.dateTime(r.nextFireAt()), fontSize = 12.sp, color = if (overdue) DragonColors.Danger else DragonColors.GoldLight)
        }
    }
}
