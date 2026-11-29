package com.dragon.reminder.ui.farm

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
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.dragon.reminder.data.FarmBatch
import com.dragon.reminder.data.Reminder
import com.dragon.reminder.domain.AnimalType
import com.dragon.reminder.domain.FarmSchedule
import com.dragon.reminder.dragonApp
import com.dragon.reminder.ui.theme.DragonColors
import com.dragon.reminder.util.Fmt
import kotlinx.coroutines.flow.combine

private data class BatchRow(val batch: FarmBatch, val done: Int, val total: Int, val next: Reminder?)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FarmScreen(onBack: () -> Unit, onOpenBatch: (Long) -> Unit, onNewBatch: () -> Unit) {
    val app = LocalContext.current.dragonApp
    val flow = remember {
        combine(app.farm.observeBatches(), app.repository.observeAll()) { batches, reminders ->
            val byBatch = reminders.filter { it.batchId != null }.groupBy { it.batchId }
            batches.map { b ->
                val list = byBatch[b.id].orEmpty()
                BatchRow(
                    batch = b,
                    done = list.count { !it.isActive() },
                    total = list.size,
                    next = list.filter { it.isActive() }.minByOrNull { it.nextFireAt() },
                )
            }
        }
    }
    val rows by flow.collectAsStateWithLifecycle(initialValue = null)

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            TopAppBar(
                title = { Text("🐂 تحصينات المزرعة", color = DragonColors.Gold, fontWeight = FontWeight.Bold) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "رجوع")
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = DragonColors.Black),
            )
        },
        floatingActionButton = {
            ExtendedFloatingActionButton(
                onClick = onNewBatch,
                icon = { Icon(Icons.Filled.Add, contentDescription = null) },
                text = { Text("دفعة عجول جديدة", fontWeight = FontWeight.Bold) },
                containerColor = DragonColors.Gold,
                contentColor = DragonColors.Black,
            )
        },
    ) { padding ->
        val list = rows
        if (list != null && list.isEmpty()) {
            Column(
                Modifier
                    .padding(padding)
                    .fillMaxSize()
                    .padding(32.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center,
            ) {
                Text("🐂🐄💉", fontSize = 44.sp)
                Spacer(Modifier.height(12.dp))
                Text(
                    "سجّل كل دفعة عجول مع تاريخ دخولها المزرعة، واكتب برنامج التحصينات والتجريع الذي حدده الطبيب البيطري.\n" +
                        "سينشئ التطبيق كل المواعيد ويرن لك في موعد كل جرعة.",
                    textAlign = TextAlign.Center,
                    color = DragonColors.TextDim,
                )
            }
        } else {
            LazyColumn(
                modifier = Modifier
                    .padding(padding)
                    .fillMaxSize(),
                contentPadding = PaddingValues(start = 12.dp, end = 12.dp, top = 10.dp, bottom = 100.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                items(list.orEmpty(), key = { it.batch.id }) { row -> BatchCard(row) { onOpenBatch(row.batch.id) } }
            }
        }
    }
}

@Composable
private fun BatchCard(row: BatchRow, onClick: () -> Unit) {
    val b = row.batch
    val type = AnimalType.from(b.animalType)
    val age = FarmSchedule.ageInDays(b.startEpochDay, System.currentTimeMillis())
    Card(
        onClick = onClick,
        colors = CardDefaults.cardColors(containerColor = DragonColors.Card),
        border = BorderStroke(1.dp, DragonColors.Gold.copy(alpha = 0.3f)),
        shape = RoundedCornerShape(16.dp),
    ) {
        Column(Modifier.padding(14.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(type.emoji, fontSize = 28.sp)
                Spacer(Modifier.width(10.dp))
                Column(Modifier.weight(1f)) {
                    Text(b.name, style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    val info = buildList {
                        add(type.label)
                        add(if (age >= 0) "اليوم $age من الدخول" else "يدخل بعد ${-age} يوم")
                        b.count?.let { add("العدد: $it") }
                    }.joinToString(" • ")
                    Text(info, fontSize = 12.sp, color = DragonColors.TextDim)
                }
            }
            if (row.total > 0) {
                Spacer(Modifier.height(10.dp))
                LinearProgressIndicator(
                    progress = { row.done.toFloat() / row.total },
                    modifier = Modifier.fillMaxWidth(),
                    color = DragonColors.Gold,
                    trackColor = DragonColors.Outline,
                )
                Spacer(Modifier.height(6.dp))
                Text("تم ${row.done} من ${row.total} جرعة", fontSize = 12.sp, color = DragonColors.TextDim)
            }
            row.next?.let { n ->
                Spacer(Modifier.height(4.dp))
                val overdue = n.nextFireAt() <= System.currentTimeMillis()
                Text(
                    "${if (overdue) "⚠️ متأخر" else "التالي"}: ${n.title.removePrefix("💉 ")} — ${Fmt.dateTime(n.nextFireAt())}",
                    fontSize = 13.sp,
                    color = if (overdue) DragonColors.Danger else DragonColors.GoldLight,
                    fontWeight = FontWeight.SemiBold,
                )
            }
        }
    }
}
