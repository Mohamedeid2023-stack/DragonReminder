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
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.compose.viewModel
import com.dragon.reminder.DragonApp
import com.dragon.reminder.data.Client
import com.dragon.reminder.domain.ClientSummary
import com.dragon.reminder.domain.Money
import com.dragon.reminder.domain.Stats
import com.dragon.reminder.dragonApp
import com.dragon.reminder.ui.theme.DragonColors
import com.dragon.reminder.util.Fmt
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class ClientRow(val client: Client, val summary: ClientSummary)

class ClientsViewModel(private val app: DragonApp) : ViewModel() {
    val rows: StateFlow<List<ClientRow>?> = combine(
        app.clients.observeAll(),
        app.repository.observeAll(),
    ) { clients, reminders ->
        val now = System.currentTimeMillis()
        val byClient = reminders.filter { it.clientId != null }.groupBy { it.clientId }
        clients.map { c -> ClientRow(c, Stats.client(byClient[c.id].orEmpty(), now)) }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    fun save(client: Client, onSaved: (Long) -> Unit = {}) = viewModelScope.launch {
        onSaved(app.clients.save(client))
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ClientsScreen(onBack: () -> Unit, onOpen: (Long) -> Unit) {
    val context = LocalContext.current
    val app = context.dragonApp
    val vm: ClientsViewModel = viewModel { ClientsViewModel(app) }
    val rows by vm.rows.collectAsStateWithLifecycle()
    var query by rememberSaveable { mutableStateOf("") }
    var adding by remember { mutableStateOf(false) }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            TopAppBar(
                title = { Text("👥 العملاء", color = DragonColors.Gold, fontWeight = FontWeight.Bold) },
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
                onClick = { adding = true },
                icon = { Icon(Icons.Filled.Add, contentDescription = null) },
                text = { Text("عميل جديد", fontWeight = FontWeight.Bold) },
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
            OutlinedTextField(
                value = query,
                onValueChange = { query = it },
                placeholder = { Text("ابحث باسم العميل أو رقمه…") },
                leadingIcon = { Icon(Icons.Filled.Search, null) },
                trailingIcon = {
                    if (query.isNotEmpty()) {
                        IconButton(onClick = { query = "" }) { Icon(Icons.Filled.Clear, "مسح") }
                    }
                },
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
                colors = dragonFieldColors(),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 6.dp),
            )

            val all = rows
            val q = query.trim()
            val list = all.orEmpty().filter {
                q.isEmpty() || it.client.name.contains(q, ignoreCase = true) ||
                    (it.client.phone?.contains(q) == true) || it.client.notes.contains(q, ignoreCase = true)
            }
            if (all != null && list.isEmpty()) {
                Column(
                    Modifier
                        .fillMaxSize()
                        .padding(32.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center,
                ) {
                    Text("👥", fontSize = 52.sp)
                    Spacer(Modifier.height(12.dp))
                    Text(
                        if (all.isEmpty()) "لا يوجد عملاء بعد.\nأضف عملاءك مرة واحدة ثم اختارهم عند إنشاء أي تذكير."
                        else "لا توجد نتائج للبحث.",
                        textAlign = TextAlign.Center,
                        color = DragonColors.TextDim,
                    )
                }
            } else {
                LazyColumn(
                    contentPadding = PaddingValues(start = 12.dp, end = 12.dp, top = 8.dp, bottom = 100.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    items(list, key = { it.client.id }) { row -> ClientCard(row) { onOpen(row.client.id) } }
                }
            }
        }
    }

    if (adding) {
        ClientEditDialog(
            initial = null,
            onDismiss = { adding = false },
            onSave = { c ->
                adding = false
                vm.save(c) { id ->
                    Toast.makeText(context, "تمت إضافة ${c.name}", Toast.LENGTH_SHORT).show()
                    onOpen(id)
                }
            },
        )
    }
}

@Composable
private fun ClientCard(row: ClientRow, onClick: () -> Unit) {
    val c = row.client
    val s = row.summary
    Card(
        onClick = onClick,
        colors = CardDefaults.cardColors(containerColor = DragonColors.Card),
        border = BorderStroke(1.dp, DragonColors.Outline),
        shape = RoundedCornerShape(16.dp),
    ) {
        Row(Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
            ClientAvatar(c.name)
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(
                    c.name,
                    style = MaterialTheme.typography.titleMedium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                c.phone?.let { Text("📞 $it", fontSize = 13.sp, color = DragonColors.TextDim) }
                val parts = buildList {
                    if (s.activeCount > 0) add("${s.activeCount} تذكير نشط")
                    s.nextAt?.let { add("التالي: " + Fmt.dateTime(it)) }
                }
                if (parts.isNotEmpty()) {
                    Text(parts.joinToString(" • "), fontSize = 12.sp, color = DragonColors.GoldLight, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            }
            if (s.due > 0) {
                Column(horizontalAlignment = Alignment.End) {
                    Text("مستحق", fontSize = 11.sp, color = DragonColors.TextDim)
                    Text(Money.format(s.due), color = DragonColors.Gold, fontWeight = FontWeight.Bold, fontSize = 14.sp)
                }
            }
        }
    }
}
