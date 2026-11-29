package com.dragon.reminder.ui.clients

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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.dragon.reminder.data.CallLog
import com.dragon.reminder.data.Reminder
import com.dragon.reminder.domain.CallOutcome
import com.dragon.reminder.domain.Money
import com.dragon.reminder.domain.Stats
import com.dragon.reminder.domain.WhatsApp
import com.dragon.reminder.dragonApp
import com.dragon.reminder.ui.theme.DragonColors
import com.dragon.reminder.util.Contact
import com.dragon.reminder.util.Fmt
import com.dragon.reminder.util.StatementPdf
import com.dragon.reminder.domain.StatementBuilder
import androidx.compose.material3.OutlinedButton
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ClientDetailScreen(
    clientId: Long,
    onBack: () -> Unit,
    onNewReminder: (Long) -> Unit,
    onEditReminder: (Long) -> Unit,
) {
    val context = LocalContext.current
    val app = context.dragonApp
    val scope = rememberCoroutineScope()
    val clientFlow = remember(clientId) { app.clients.observe(clientId) }
    val remindersFlow = remember(clientId) { app.repository.observeByClient(clientId) }
    val client by clientFlow.collectAsStateWithLifecycle(initialValue = null)
    val reminders by remindersFlow.collectAsStateWithLifecycle(initialValue = emptyList())
    val callsFlow = remember(clientId) { app.clients.observeCalls(clientId) }
    val calls by callsFlow.collectAsStateWithLifecycle(initialValue = emptyList())
    val summary = Stats.client(reminders, System.currentTimeMillis())

    var editing by remember { mutableStateOf(false) }
    var confirmDelete by remember { mutableStateOf(false) }
    var makingPdf by remember { mutableStateOf(false) }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            TopAppBar(
                title = { Text(client?.name ?: "العميل", color = DragonColors.Gold, fontWeight = FontWeight.Bold, maxLines = 1) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "رجوع")
                    }
                },
                actions = {
                    IconButton(onClick = { editing = true }) {
                        Icon(Icons.Filled.Edit, contentDescription = "تعديل", tint = DragonColors.Gold)
                    }
                    IconButton(onClick = { confirmDelete = true }) {
                        Icon(Icons.Filled.Delete, contentDescription = "حذف", tint = DragonColors.Danger)
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = DragonColors.Black),
            )
        },
        floatingActionButton = {
            ExtendedFloatingActionButton(
                onClick = { onNewReminder(clientId) },
                icon = { Icon(Icons.Filled.Add, contentDescription = null) },
                text = { Text("تذكير لهذا العميل", fontWeight = FontWeight.Bold) },
                containerColor = DragonColors.Gold,
                contentColor = DragonColors.Black,
            )
        },
    ) { padding ->
        val c = client
        LazyColumn(
            modifier = Modifier
                .padding(padding)
                .fillMaxSize(),
            contentPadding = PaddingValues(start = 14.dp, end = 14.dp, top = 10.dp, bottom = 100.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            if (c != null) {
                item {
                    Card(
                        colors = CardDefaults.cardColors(containerColor = DragonColors.Card),
                        border = BorderStroke(1.dp, DragonColors.Gold.copy(alpha = 0.35f)),
                        shape = RoundedCornerShape(18.dp),
                    ) {
                        Column(Modifier.padding(16.dp).fillMaxWidth()) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                ClientAvatar(c.name, 56.dp)
                                Spacer(Modifier.width(12.dp))
                                Column(Modifier.weight(1f)) {
                                    Text(c.name, fontSize = 20.sp, fontWeight = FontWeight.Bold)
                                    c.phone?.let { Text("📞 $it", color = DragonColors.TextDim) }
                                }
                            }
                            if (c.notes.isNotBlank()) {
                                Spacer(Modifier.height(8.dp))
                                Text(c.notes, color = DragonColors.TextDim, fontSize = 14.sp)
                            }
                            val phone = c.phone
                            Spacer(Modifier.height(12.dp))
                            OutlinedButton(
                                onClick = {
                                    if (makingPdf) return@OutlinedButton
                                    makingPdf = true
                                    scope.launch {
                                        try {
                                            val file = withContext(Dispatchers.IO) {
                                                StatementPdf.create(context, c, StatementBuilder.build(reminders))
                                            }
                                            context.startActivity(StatementPdf.shareIntent(context, file, c))
                                        } catch (e: Exception) {
                                            Toast.makeText(context, "تعذّر إنشاء الكشف: ${e.message}", Toast.LENGTH_LONG).show()
                                        } finally {
                                            makingPdf = false
                                        }
                                    }
                                },
                                modifier = Modifier.fillMaxWidth(),
                                border = BorderStroke(1.dp, DragonColors.Gold),
                            ) {
                                Text(
                                    if (makingPdf) "⏳ جارٍ إنشاء الكشف…" else "📄 كشف حساب PDF وإرساله",
                                    color = DragonColors.GoldLight,
                                    fontWeight = FontWeight.Bold,
                                )
                            }
                            if (!phone.isNullOrBlank()) {
                                Spacer(Modifier.height(8.dp))
                                Row {
                                    Button(
                                        onClick = { Contact.call(context, phone, c.name, c.id) },
                                        modifier = Modifier.weight(1f),
                                        colors = ButtonDefaults.buttonColors(
                                            containerColor = DragonColors.GreenBright,
                                            contentColor = DragonColors.Text,
                                        ),
                                    ) { Text("📞 اتصال") }
                                    Spacer(Modifier.width(10.dp))
                                    Button(
                                        onClick = {
                                            val text = WhatsApp.fill(
                                                "السلام عليكم أستاذ {الاسم}، ", c.name, null, "", "",
                                            )
                                            Contact.whatsapp(context, phone, text)
                                        },
                                        modifier = Modifier.weight(1f),
                                        colors = ButtonDefaults.buttonColors(
                                            containerColor = Color(0xFF1FA855),
                                            contentColor = Color.White,
                                        ),
                                    ) { Text("💬 واتساب") }
                                }
                            }
                        }
                    }
                }
                item {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        StatBox("تذكيرات نشطة", summary.activeCount.toString(), Modifier.weight(1f))
                        StatBox("مستحق", Money.format(summary.due), Modifier.weight(1f), highlight = summary.due > 0)
                        StatBox("تم تحصيله", Money.format(summary.collected), Modifier.weight(1f))
                    }
                }
                if (calls.isNotEmpty()) {
                    item {
                        Text(
                            "📞 سجل المكالمات",
                            color = DragonColors.Gold,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(top = 6.dp),
                        )
                    }
                    items(calls, key = { "call_${it.id}" }) { log -> CallRow(log) }
                }
                item {
                    Text(
                        "سجل التذكيرات",
                        color = DragonColors.Gold,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(top = 6.dp),
                    )
                }
                if (reminders.isEmpty()) {
                    item {
                        Text(
                            "لا توجد تذكيرات لهذا العميل بعد.",
                            color = DragonColors.TextDim,
                            textAlign = TextAlign.Center,
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(20.dp),
                        )
                    }
                }
                items(reminders, key = { "rem_${it.id}" }) { r -> HistoryRow(r) { onEditReminder(r.id) } }
            }
        }
    }

    val current = client
    if (editing && current != null) {
        ClientEditDialog(
            initial = current,
            onDismiss = { editing = false },
            onSave = { updated ->
                editing = false
                scope.launch { app.clients.save(updated) }
            },
        )
    }
    if (confirmDelete && current != null) {
        AlertDialog(
            onDismissRequest = { confirmDelete = false },
            title = { Text("حذف العميل؟") },
            text = { Text("سيُحذف «${current.name}». تذكيراته ستبقى لكن بدون ربط بالعميل.") },
            confirmButton = {
                TextButton(onClick = {
                    confirmDelete = false
                    scope.launch {
                        app.clients.delete(current.id)
                        Toast.makeText(context, "تم حذف العميل", Toast.LENGTH_SHORT).show()
                        onBack()
                    }
                }) { Text("حذف", color = DragonColors.Danger) }
            },
            dismissButton = { TextButton(onClick = { confirmDelete = false }) { Text("إلغاء") } },
        )
    }
}

@Composable
private fun StatBox(label: String, value: String, modifier: Modifier = Modifier, highlight: Boolean = false) {
    Card(
        modifier = modifier,
        colors = CardDefaults.cardColors(containerColor = if (highlight) DragonColors.GreenDeep else DragonColors.Card),
        border = BorderStroke(1.dp, DragonColors.Outline),
        shape = RoundedCornerShape(14.dp),
    ) {
        Column(
            Modifier
                .fillMaxWidth()
                .padding(10.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text(label, fontSize = 11.sp, color = DragonColors.TextDim, maxLines = 1)
            Text(
                value,
                fontSize = 14.sp,
                fontWeight = FontWeight.Bold,
                color = if (highlight) DragonColors.Gold else DragonColors.Text,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
private fun HistoryRow(r: Reminder, onClick: () -> Unit) {
    val done = !r.isActive()
    val type = r.reminderType()
    Card(
        onClick = onClick,
        colors = CardDefaults.cardColors(containerColor = DragonColors.Card),
        shape = RoundedCornerShape(14.dp),
    ) {
        Row(Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(type.emoji, fontSize = 20.sp)
            Spacer(Modifier.width(10.dp))
            Column(Modifier.weight(1f)) {
                Text(
                    r.title,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    textDecoration = if (done) TextDecoration.LineThrough else null,
                    color = if (done) DragonColors.TextDim else DragonColors.Text,
                )
                Text(Fmt.dateTime(r.nextFireAt()), fontSize = 12.sp, color = DragonColors.TextDim)
            }
            val collected = r.collectedAmount
            val amount = r.amount
            when {
                collected != null -> Text("✅ " + Money.format(collected), fontSize = 13.sp, color = DragonColors.GreenBright)
                amount != null -> Text(Money.format(amount), fontSize = 13.sp, color = DragonColors.Gold, fontWeight = FontWeight.Bold)
                done -> Text("مكتمل", fontSize = 12.sp, color = DragonColors.TextDim)
            }
        }
    }
}

@Composable
private fun CallRow(log: CallLog) {
    val outcome = CallOutcome.from(log.outcome)
    Card(
        colors = CardDefaults.cardColors(containerColor = DragonColors.Card),
        shape = RoundedCornerShape(14.dp),
    ) {
        Column(Modifier.padding(12.dp).fillMaxWidth()) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(outcome?.emoji ?: "📞", fontSize = 18.sp)
                Spacer(Modifier.width(8.dp))
                Text(outcome?.label ?: log.outcome, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
                Text(Fmt.dateTime(log.at), fontSize = 12.sp, color = DragonColors.TextDim)
            }
            if (log.notes.isNotBlank()) {
                Text(log.notes, fontSize = 13.sp, color = DragonColors.TextDim)
            }
            log.followUpAt?.let {
                Text("🔔 متابعة: " + Fmt.dateTime(it), fontSize = 12.sp, color = DragonColors.GoldLight)
            }
        }
    }
}
