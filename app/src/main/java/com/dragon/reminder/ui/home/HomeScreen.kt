package com.dragon.reminder.ui.home

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.AssistChipDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.TabRowDefaults
import androidx.compose.material3.TabRowDefaults.tabIndicatorOffset
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.dragon.reminder.data.Reminder
import com.dragon.reminder.domain.DateFilter
import com.dragon.reminder.domain.ReminderType
import com.dragon.reminder.dragonApp
import com.dragon.reminder.ui.components.DragonDatePickerDialog
import com.dragon.reminder.ui.components.DragonLogo
import com.dragon.reminder.ui.theme.DragonColors
import com.dragon.reminder.util.Fmt
import com.dragon.reminder.util.Contact
import com.dragon.reminder.domain.Money
import com.dragon.reminder.domain.MoneySummary
import androidx.compose.material.icons.filled.Person
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.ui.text.input.KeyboardType
import com.dragon.reminder.util.PermissionStatus
import com.dragon.reminder.util.Permissions
import java.time.LocalDate
import java.time.ZoneId

private data class TabInfo(val label: String, val count: Int)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HomeScreen(
    onAdd: () -> Unit,
    onEdit: (Long) -> Unit,
    onSettings: () -> Unit,
    onClients: () -> Unit = {},
    onFarm: () -> Unit = {},
    onBirthdays: () -> Unit = {},
) {
    val context = LocalContext.current
    val app = context.dragonApp
    val vm: HomeViewModel = viewModel { HomeViewModel(app.repository, app.clients) }
    val state by vm.state.collectAsStateWithLifecycle()
    val query by vm.query.collectAsStateWithLifecycle()
    val typeFilter by vm.typeFilter.collectAsStateWithLifecycle()
    val dateFilter by vm.dateFilter.collectAsStateWithLifecycle()

    var tab by rememberSaveable { mutableIntStateOf(0) }
    var permissions by remember { mutableStateOf(Permissions.status(context)) }
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) { permissions = Permissions.status(context) }

    var toDelete by remember { mutableStateOf<Reminder?>(null) }
    var toPostpone by remember { mutableStateOf<Reminder?>(null) }
    var toCollect by remember { mutableStateOf<Reminder?>(null) }
    var pickDate by remember { mutableStateOf(false) }

    val lists = state.lists
    val tabs = listOf(
        TabInfo("اليوم", lists.today.size),
        TabInfo("القادمة", lists.upcoming.size),
        TabInfo("المتأخرة", lists.overdue.size),
        TabInfo("المكتملة", lists.completed.size),
    )

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            TopAppBar(
                title = {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        DragonLogo(size = 40.dp)
                        Spacer(Modifier.width(10.dp))
                        Column {
                            Text(
                                "DRAGON REMINDER",
                                color = DragonColors.Gold,
                                fontWeight = FontWeight.Black,
                                fontSize = 19.sp,
                                letterSpacing = 1.sp,
                            )
                            Text(
                                "منبه وتذكير ذكي",
                                color = DragonColors.TextDim,
                                fontSize = 12.sp,
                            )
                        }
                    }
                },
                actions = {
                    IconButton(onClick = onClients) {
                        Icon(Icons.Filled.Person, contentDescription = "العملاء", tint = DragonColors.Gold)
                    }
                    IconButton(onClick = onSettings) {
                        Icon(Icons.Filled.Settings, contentDescription = "الإعدادات", tint = DragonColors.Gold)
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = DragonColors.Black),
            )
        },
        floatingActionButton = {
            ExtendedFloatingActionButton(
                onClick = onAdd,
                icon = { Icon(Icons.Filled.Add, contentDescription = null) },
                text = { Text("تذكير جديد", fontWeight = FontWeight.Bold) },
                containerColor = DragonColors.Gold,
                contentColor = DragonColors.Black,
            )
        },
    ) { padding ->
        Column(
            Modifier
                .padding(padding)
                .fillMaxSize()
        ) {
            LazyRow(
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                item { SectionButton("👥", "العملاء", onClients) }
                item { SectionButton("🐂", "تحصينات المزرعة", onFarm) }
                item { SectionButton("🎂", "أعياد الميلاد", onBirthdays) }
            }
            if (state.money.hasAny) {
                MoneyCard(state.money)
            }
            if (!permissions.criticalOk) {
                PermissionBanner(permissions, onFix = onSettings)
            }

            OutlinedTextField(
                value = query,
                onValueChange = { vm.query.value = it },
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 6.dp),
                placeholder = { Text("ابحث في التذكيرات، الأرقام، الأنواع…") },
                leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
                trailingIcon = {
                    if (query.isNotEmpty()) {
                        IconButton(onClick = { vm.query.value = "" }) {
                            Icon(Icons.Filled.Clear, contentDescription = "مسح")
                        }
                    }
                },
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = DragonColors.Gold,
                    unfocusedBorderColor = DragonColors.Outline,
                ),
            )

            TabRow(
                selectedTabIndex = tab,
                containerColor = DragonColors.Black,
                contentColor = DragonColors.Gold,
                indicator = { positions ->
                    if (tab < positions.size) {
                        TabRowDefaults.SecondaryIndicator(
                            modifier = Modifier.tabIndicatorOffset(positions[tab]),
                            color = DragonColors.Gold,
                        )
                    }
                },
            ) {
                tabs.forEachIndexed { i, info ->
                    Tab(
                        selected = tab == i,
                        onClick = { tab = i },
                        selectedContentColor = DragonColors.Gold,
                        unselectedContentColor = DragonColors.TextDim,
                        text = {
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                Text(info.label, maxLines = 1, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                                Text(
                                    info.count.toString(),
                                    fontSize = 12.sp,
                                    color = if (i == 2 && info.count > 0) DragonColors.Danger else DragonColors.TextDim,
                                )
                            }
                        },
                    )
                }
            }

            // Filters: type + date
            LazyRow(
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                val dateOptions = listOf(DateFilter.All, DateFilter.Today, DateFilter.Week, DateFilter.Month)
                items(dateOptions) { f ->
                    DragonChip(selected = dateFilter == f, label = f.label) { vm.dateFilter.value = f }
                }
                item {
                    val custom = dateFilter as? DateFilter.OnDate
                    DragonChip(
                        selected = custom != null,
                        label = custom?.let { "📅 " + Fmt.shortDate(it.date) } ?: "📅 تاريخ محدد",
                    ) { pickDate = true }
                }
            }
            LazyRow(
                contentPadding = PaddingValues(horizontal = 12.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                item {
                    DragonChip(selected = typeFilter == null, label = "كل الأنواع") { vm.typeFilter.value = null }
                }
                items(ReminderType.entries) { t ->
                    DragonChip(selected = typeFilter == t, label = "${t.emoji} ${t.label}") {
                        vm.typeFilter.value = if (typeFilter == t) null else t
                    }
                }
            }

            val list = when (tab) {
                0 -> lists.today
                1 -> lists.upcoming
                2 -> lists.overdue
                else -> lists.completed
            }
            if (state.loaded && list.isEmpty()) {
                EmptyState(tab)
            } else {
                LazyColumn(
                    contentPadding = PaddingValues(start = 12.dp, end = 12.dp, top = 10.dp, bottom = 100.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    items(list, key = { it.id }) { r ->
                        ReminderCard(
                            r = r,
                            now = state.now,
                            overdue = tab == 2,
                            onEdit = { onEdit(r.id) },
                            onDone = { vm.markCompleted(r.id) },
                            onDelete = { toDelete = r },
                            onPostpone = { toPostpone = r },
                            clientName = r.clientId?.let { state.clientNames[it] },
                            onCollect = { toCollect = r },
                        )
                    }
                }
            }
        }
    }

    toDelete?.let { r ->
        AlertDialog(
            onDismissRequest = { toDelete = null },
            title = { Text("حذف التذكير؟") },
            text = { Text("سيتم حذف «${r.title}» وإلغاء منبهه نهائياً.") },
            confirmButton = {
                TextButton(onClick = {
                    vm.delete(r.id); toDelete = null
                    Toast.makeText(context, "تم الحذف", Toast.LENGTH_SHORT).show()
                }) { Text("حذف", color = DragonColors.Danger) }
            },
            dismissButton = { TextButton(onClick = { toDelete = null }) { Text("إلغاء") } },
        )
    }

    toCollect?.let { r ->
        CollectDialog(
            reminder = r,
            onDismiss = { toCollect = null },
            onConfirm = { amount ->
                vm.markCollected(r.id, amount)
                toCollect = null
                Toast.makeText(context, "تم تسجيل تحصيل ${Money.format(amount)} ✓", Toast.LENGTH_SHORT).show()
            },
        )
    }

    toPostpone?.let { r ->
        PostponeDialog(
            reminder = r,
            onDismiss = { toPostpone = null },
            onPick = { at ->
                vm.postponeTo(r.id, at); toPostpone = null
                Toast.makeText(context, "تم التأجيل إلى ${Fmt.dateTime(at)}", Toast.LENGTH_SHORT).show()
            },
        )
    }

    if (pickDate) {
        val initial = (dateFilter as? DateFilter.OnDate)?.date ?: LocalDate.now()
        DragonDatePickerDialog(
            initial = initial,
            allowPast = true,
            onDismiss = { pickDate = false },
            onPicked = { vm.dateFilter.value = DateFilter.OnDate(it) },
        )
    }
}

@Composable
private fun DragonChip(selected: Boolean, label: String, onClick: () -> Unit) {
    FilterChip(
        selected = selected,
        onClick = onClick,
        label = { Text(label, maxLines = 1) },
        colors = FilterChipDefaults.filterChipColors(
            selectedContainerColor = DragonColors.Green,
            selectedLabelColor = DragonColors.GoldLight,
            labelColor = DragonColors.TextDim,
        ),
    )
}

@Composable
private fun PermissionBanner(status: PermissionStatus, onFix: () -> Unit) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = 6.dp),
        colors = CardDefaults.cardColors(containerColor = Color3.bannerBg),
        border = BorderStroke(1.dp, DragonColors.Danger.copy(alpha = 0.6f)),
        onClick = onFix,
    ) {
        Row(Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Filled.Warning, contentDescription = null, tint = DragonColors.Danger)
            Spacer(Modifier.width(10.dp))
            Column(Modifier.weight(1f)) {
                Text("المنبه قد لا يرن!", fontWeight = FontWeight.Bold, color = DragonColors.Text)
                val missing = buildList {
                    if (!status.notifications) add("الإشعارات")
                    if (!status.exactAlarms) add("المنبهات الدقيقة")
                }.joinToString(" و")
                Text(
                    "صلاحية $missing غير مفعّلة. اضغط هنا لإصلاحها.",
                    fontSize = 13.sp,
                    color = DragonColors.TextDim,
                )
            }
        }
    }
}

private object Color3 {
    val bannerBg = androidx.compose.ui.graphics.Color(0xFF2A1214)
}

@Composable
private fun EmptyState(tab: Int) {
    val (emoji, text) = when (tab) {
        0 -> "🐉" to "لا توجد تذكيرات متبقية اليوم.\nاضغط «تذكير جديد» لإضافة موعد."
        1 -> "📅" to "لا توجد تذكيرات قادمة."
        2 -> "✅" to "رائع! لا توجد تذكيرات متأخرة."
        else -> "📭" to "لم تُكمل أي تذكير بعد."
    }
    Column(
        Modifier
            .fillMaxSize()
            .padding(32.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Text(emoji, fontSize = 52.sp)
        Spacer(Modifier.height(12.dp))
        Text(text, textAlign = TextAlign.Center, color = DragonColors.TextDim)
    }
}

@Composable
private fun ReminderCard(
    r: Reminder,
    now: Long,
    overdue: Boolean,
    onEdit: () -> Unit,
    onDone: () -> Unit,
    onDelete: () -> Unit,
    onPostpone: () -> Unit,
    clientName: String?,
    onCollect: () -> Unit,
) {
    val context = LocalContext.current
    val type = r.reminderType()
    val completed = !r.isActive()
    var menu by remember { mutableStateOf(false) }
    val borderColor = when {
        overdue -> DragonColors.Danger.copy(alpha = 0.7f)
        completed -> DragonColors.Outline
        else -> DragonColors.Gold.copy(alpha = 0.35f)
    }

    Card(
        onClick = onEdit,
        colors = CardDefaults.cardColors(containerColor = DragonColors.Card),
        border = BorderStroke(1.dp, borderColor),
        shape = RoundedCornerShape(16.dp),
    ) {
        Column(Modifier.padding(start = 14.dp, end = 4.dp, top = 10.dp, bottom = 12.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(type.emoji, fontSize = 24.sp)
                Spacer(Modifier.width(10.dp))
                Column(Modifier.weight(1f)) {
                    Text(
                        r.title,
                        style = MaterialTheme.typography.titleMedium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        textDecoration = if (completed) TextDecoration.LineThrough else null,
                        color = if (completed) DragonColors.TextDim else DragonColors.Text,
                    )
                    Text(
                        if (clientName != null) "${type.label} • 👤 $clientName" else type.label,
                        fontSize = 12.sp,
                        color = DragonColors.Gold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                Box {
                    IconButton(onClick = { menu = true }) {
                        Icon(Icons.Filled.MoreVert, contentDescription = "خيارات")
                    }
                    DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
                        DropdownMenuItem(
                            text = { Text("تعديل") },
                            leadingIcon = { Icon(Icons.Filled.Edit, null) },
                            onClick = { menu = false; onEdit() },
                        )
                        DropdownMenuItem(
                            text = { Text(if (completed) "إعادة تفعيل / تأجيل" else "تأجيل") },
                            leadingIcon = { Icon(Icons.Filled.Refresh, null) },
                            onClick = { menu = false; onPostpone() },
                        )
                        if (!completed && r.isCollection()) {
                            DropdownMenuItem(
                                text = { Text("💰 تم التحصيل", color = DragonColors.Gold) },
                                onClick = { menu = false; onCollect() },
                            )
                        }
                        if (r.hasPhone()) {
                            DropdownMenuItem(
                                text = { Text("💬 واتساب") },
                                onClick = {
                                    menu = false
                                    Contact.whatsapp(context, r.phone!!, Contact.whatsappText(r, clientName))
                                },
                            )
                        }
                        if (!completed) {
                            DropdownMenuItem(
                                text = { Text("تحديد كمكتمل") },
                                leadingIcon = { Icon(Icons.Filled.Check, null) },
                                onClick = { menu = false; onDone() },
                            )
                        }
                        DropdownMenuItem(
                            text = { Text("حذف", color = DragonColors.Danger) },
                            leadingIcon = { Icon(Icons.Filled.Delete, null, tint = DragonColors.Danger) },
                            onClick = { menu = false; onDelete() },
                        )
                    }
                }
            }
            if (r.message.isNotBlank()) {
                Spacer(Modifier.height(4.dp))
                Text(
                    r.message,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    color = DragonColors.TextDim,
                    style = MaterialTheme.typography.bodyMedium,
                    modifier = Modifier.padding(end = 10.dp),
                )
            }
            val collected = r.collectedAmount
            val amount = r.amount
            if (collected != null) {
                Spacer(Modifier.height(4.dp))
                Text("✅ تم تحصيل " + Money.format(collected), fontSize = 14.sp, color = DragonColors.GreenBright, fontWeight = FontWeight.SemiBold)
            } else if (amount != null) {
                Spacer(Modifier.height(4.dp))
                Text("💰 " + Money.format(amount), fontSize = 16.sp, color = DragonColors.Gold, fontWeight = FontWeight.Bold)
            }
            Spacer(Modifier.height(8.dp))
            val at = r.nextFireAt()
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(end = 10.dp)) {
                Text(
                    "🕒 " + Fmt.dateTime(at),
                    fontSize = 13.sp,
                    color = if (overdue) DragonColors.Danger else DragonColors.GoldLight,
                    modifier = Modifier.weight(1f),
                )
                if (!completed) {
                    Text(Fmt.relative(at, now), fontSize = 12.sp, color = DragonColors.TextDim)
                }
            }
            val showChips = r.repeatMode().name != "NONE" || r.snoozedUntil != null || r.hasPhone() ||
                r.preReminderMinutes > 0
            if (showChips) {
                Spacer(Modifier.height(6.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    if (r.repeatMode().name != "NONE") SmallTag("🔁 " + r.repeatMode().label)
                    if (r.snoozedUntil != null && !completed) SmallTag("💤 مؤجل")
                    if (r.preReminderMinutes > 0 && !completed) SmallTag("⏳")
                    if (r.hasPhone()) {
                        AssistChip(
                            onClick = { Contact.call(context, r.phone!!, clientName ?: r.title, r.clientId, r.id, r.title) },
                            label = { Text("اتصال", fontSize = 12.sp) },
                            leadingIcon = {
                                Icon(Icons.Filled.Call, null, tint = DragonColors.GreenBright)
                            },
                            colors = AssistChipDefaults.assistChipColors(labelColor = DragonColors.Text),
                            modifier = Modifier.height(30.dp),
                        )
                        AssistChip(
                            onClick = {
                                Contact.whatsapp(context, r.phone!!, Contact.whatsappText(r, clientName))
                            },
                            label = { Text("💬 واتساب", fontSize = 12.sp) },
                            colors = AssistChipDefaults.assistChipColors(labelColor = DragonColors.Text),
                            modifier = Modifier.height(30.dp),
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun SmallTag(text: String) {
    Box(
        Modifier
            .padding(top = 2.dp)
    ) {
        Text(
            text,
            fontSize = 12.sp,
            color = DragonColors.GoldLight,
            modifier = Modifier
                .background(DragonColors.GreenDeep, RoundedCornerShape(8.dp))
                .padding(horizontal = 8.dp, vertical = 4.dp),
        )
    }
}

@Composable
private fun PostponeDialog(reminder: Reminder, onDismiss: () -> Unit, onPick: (Long) -> Unit) {
    val now = System.currentTimeMillis()
    val zone = ZoneId.systemDefault()
    val tomorrowSameTime = run {
        val base = java.time.Instant.ofEpochMilli(reminder.triggerAt).atZone(zone).toLocalTime()
        LocalDate.now().plusDays(1).atTime(base).atZone(zone).toInstant().toEpochMilli()
    }
    val options = listOf(
        "5 دقائق" to now + 5 * 60_000L,
        "10 دقائق" to now + 10 * 60_000L,
        "15 دقيقة" to now + 15 * 60_000L,
        "30 دقيقة" to now + 30 * 60_000L,
        "ساعة" to now + 60 * 60_000L,
        "3 ساعات" to now + 3 * 60 * 60_000L,
        "غداً في نفس الوقت" to tomorrowSameTime,
    )
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("تأجيل «${reminder.title}»") },
        text = {
            Column {
                options.forEach { (label, at) ->
                    TextButton(onClick = { onPick(at) }, modifier = Modifier.fillMaxWidth()) {
                        Text(label, modifier = Modifier.fillMaxWidth(), textAlign = TextAlign.Start)
                    }
                }
            }
        },
        confirmButton = {},
        dismissButton = { TextButton(onClick = onDismiss) { Text("إلغاء") } },
    )
}

/** Opens the dialer with the number; the user presses call himself (no automatic calls). */
fun dial(context: Context, phone: String) {
    try {
        context.startActivity(
            Intent(Intent.ACTION_DIAL, Uri.fromParts("tel", phone, null))
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        )
    } catch (e: ActivityNotFoundException) {
        Toast.makeText(context, "لا يوجد تطبيق اتصال على الهاتف", Toast.LENGTH_SHORT).show()
    }
}

@Composable
private fun MoneyCard(m: MoneySummary) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = 4.dp),
        colors = CardDefaults.cardColors(containerColor = DragonColors.GreenDeep),
        border = BorderStroke(1.dp, DragonColors.Gold.copy(alpha = 0.4f)),
        shape = RoundedCornerShape(16.dp),
    ) {
        Row(Modifier.padding(horizontal = 8.dp, vertical = 10.dp)) {
            MoneyCell("مستحق اليوم", m.dueToday, DragonColors.Gold, Modifier.weight(1f))
            MoneyCell("متأخر", m.overdue, if (m.overdue > 0) DragonColors.Danger else DragonColors.TextDim, Modifier.weight(1f))
            MoneyCell("حُصّل هذا الشهر", m.collectedThisMonth, DragonColors.GreenBright, Modifier.weight(1f))
        }
    }
}

@Composable
private fun MoneyCell(label: String, value: Double, color: androidx.compose.ui.graphics.Color, modifier: Modifier) {
    Column(modifier, horizontalAlignment = Alignment.CenterHorizontally) {
        Text(label, fontSize = 11.sp, color = DragonColors.TextDim, maxLines = 1)
        Text(Money.format(value), fontSize = 14.sp, color = color, fontWeight = FontWeight.Bold, maxLines = 1)
    }
}

@Composable
private fun CollectDialog(reminder: Reminder, onDismiss: () -> Unit, onConfirm: (Double) -> Unit) {
    val initial = reminder.amount?.let { if (it % 1.0 == 0.0) it.toLong().toString() else it.toString() }.orEmpty()
    var text by remember { mutableStateOf(initial) }
    var error by remember { mutableStateOf(false) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("💰 تسجيل التحصيل") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("«${reminder.title}»", color = DragonColors.TextDim)
                OutlinedTextField(
                    value = text,
                    onValueChange = { text = Money.sanitizeInput(it); error = false },
                    label = { Text("المبلغ المُحصَّل") },
                    suffix = { Text(Money.CURRENCY) },
                    singleLine = true,
                    isError = error,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    modifier = Modifier.fillMaxWidth(),
                )
                if (reminder.repeatMode().name != "NONE") {
                    Text(
                        "التذكير متكرر: سيُسجَّل هذا التحصيل وينتقل التذكير لموعده القادم.",
                        fontSize = 12.sp,
                        color = DragonColors.TextDim,
                    )
                }
            }
        },
        confirmButton = {
            TextButton(onClick = {
                val v = Money.parse(text)
                if (v == null) error = true else onConfirm(v)
            }) { Text("تأكيد", fontWeight = FontWeight.Bold) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("إلغاء") } },
    )
}

@Composable
private fun SectionButton(emoji: String, label: String, onClick: () -> Unit) {
    Card(
        onClick = onClick,
        colors = CardDefaults.cardColors(containerColor = DragonColors.Card),
        border = BorderStroke(1.dp, DragonColors.Gold.copy(alpha = 0.35f)),
        shape = RoundedCornerShape(14.dp),
    ) {
        Row(Modifier.padding(horizontal = 14.dp, vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(emoji, fontSize = 20.sp)
            Spacer(Modifier.width(8.dp))
            Text(label, color = DragonColors.Text, fontWeight = FontWeight.SemiBold, fontSize = 14.sp)
        }
    }
}
