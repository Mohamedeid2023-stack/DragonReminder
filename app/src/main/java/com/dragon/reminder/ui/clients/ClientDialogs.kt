package com.dragon.reminder.ui.clients

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.background
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.dragon.reminder.data.Client
import com.dragon.reminder.ui.theme.DragonColors

fun sanitizePhone(value: String): String =
    value.filter { it.isDigit() || it == '+' || it == ' ' || it == '-' }.take(20)

@Composable
fun dragonFieldColors() = OutlinedTextFieldDefaults.colors(
    focusedBorderColor = DragonColors.Gold,
    focusedLabelColor = DragonColors.Gold,
    unfocusedBorderColor = DragonColors.Outline,
    cursorColor = DragonColors.Gold,
)

/** Round avatar with the client's first letter. */
@Composable
fun ClientAvatar(name: String, size: Dp = 44.dp) {
    Box(
        Modifier
            .size(size)
            .background(DragonColors.Green, CircleShape),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            name.trim().take(1).ifEmpty { "؟" },
            color = DragonColors.GoldLight,
            fontWeight = FontWeight.Bold,
            fontSize = (size.value * 0.42f).sp,
        )
    }
}

/** Add / edit a client. [initial] null = new client. */
@Composable
fun ClientEditDialog(
    initial: Client?,
    onDismiss: () -> Unit,
    onSave: (Client) -> Unit,
) {
    var name by remember { mutableStateOf(initial?.name.orEmpty()) }
    var phone by remember { mutableStateOf(initial?.phone.orEmpty()) }
    var notes by remember { mutableStateOf(initial?.notes.orEmpty()) }
    var error by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (initial == null) "عميل جديد" else "تعديل بيانات العميل") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it; error = null },
                    label = { Text("اسم العميل *") },
                    singleLine = true,
                    colors = dragonFieldColors(),
                    modifier = Modifier.fillMaxWidth(),
                )
                OutlinedTextField(
                    value = phone,
                    onValueChange = { phone = sanitizePhone(it) },
                    label = { Text("رقم الهاتف / واتساب") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                    colors = dragonFieldColors(),
                    modifier = Modifier.fillMaxWidth(),
                )
                OutlinedTextField(
                    value = notes,
                    onValueChange = { notes = it },
                    label = { Text("ملاحظات (العنوان، الشركة، ...)") },
                    minLines = 2,
                    maxLines = 4,
                    colors = dragonFieldColors(),
                    modifier = Modifier.fillMaxWidth(),
                )
                error?.let { Text(it, color = DragonColors.Danger, fontSize = 13.sp) }
            }
        },
        confirmButton = {
            TextButton(onClick = {
                if (name.isBlank()) {
                    error = "اكتب اسم العميل"
                } else {
                    val base = initial ?: Client(name = "")
                    onSave(
                        base.copy(
                            name = name.trim(),
                            phone = phone.trim().ifBlank { null },
                            notes = notes.trim(),
                        )
                    )
                }
            }) { Text("حفظ", fontWeight = FontWeight.Bold) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("إلغاء") } },
    )
}

/** Pick a client for a reminder, or add a new one on the spot. */
@Composable
fun ClientPickerDialog(
    clients: List<Client>,
    selectedId: Long?,
    onDismiss: () -> Unit,
    onPick: (Client?) -> Unit,
    onAddNew: () -> Unit,
) {
    var query by remember { mutableStateOf("") }
    val filtered = clients.filter {
        query.isBlank() || it.name.contains(query.trim(), ignoreCase = true) ||
            (it.phone?.contains(query.trim()) == true)
    }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("اختر العميل") },
        text = {
            Column {
                OutlinedTextField(
                    value = query,
                    onValueChange = { query = it },
                    placeholder = { Text("بحث بالاسم أو الرقم") },
                    singleLine = true,
                    colors = dragonFieldColors(),
                    modifier = Modifier.fillMaxWidth(),
                )
                Spacer(Modifier.width(8.dp))
                TextButton(onClick = onAddNew, modifier = Modifier.fillMaxWidth()) {
                    Text("➕ إضافة عميل جديد", color = DragonColors.Gold, fontWeight = FontWeight.Bold)
                }
                HorizontalDivider(color = DragonColors.Outline)
                if (filtered.isEmpty()) {
                    Text(
                        if (clients.isEmpty()) "لا يوجد عملاء بعد" else "لا توجد نتائج",
                        color = DragonColors.TextDim,
                        textAlign = TextAlign.Center,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                    )
                } else {
                    LazyColumn(Modifier.heightIn(max = 320.dp)) {
                        items(filtered, key = { it.id }) { c ->
                            Row(
                                Modifier
                                    .fillMaxWidth()
                                    .clickable { onPick(c) }
                                    .padding(vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                ClientAvatar(c.name, 36.dp)
                                Spacer(Modifier.width(10.dp))
                                Column(Modifier.weight(1f)) {
                                    Text(
                                        c.name,
                                        fontWeight = if (c.id == selectedId) FontWeight.Bold else FontWeight.Normal,
                                        color = if (c.id == selectedId) DragonColors.Gold else DragonColors.Text,
                                    )
                                    c.phone?.let { Text(it, fontSize = 12.sp, color = DragonColors.TextDim) }
                                }
                                if (c.id == selectedId) Text("✓", color = DragonColors.Gold, fontSize = 18.sp)
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            if (selectedId != null) {
                TextButton(onClick = { onPick(null) }) { Text("بدون عميل", color = DragonColors.Danger) }
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("إغلاق") } },
    )
}
