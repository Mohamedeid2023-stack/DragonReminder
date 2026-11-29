package com.dragon.reminder.ui.components

import android.widget.Toast
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import com.dragon.reminder.alarm.Notifications
import com.dragon.reminder.domain.CallOutcome
import com.dragon.reminder.domain.FollowUp
import com.dragon.reminder.ui.theme.DragonColors
import com.dragon.reminder.util.CallTracker
import com.dragon.reminder.util.Fmt
import com.dragon.reminder.util.PendingCall
import kotlinx.coroutines.launch

/** Placed at the app root: asks for the result of the last call started from the app. */
@Composable
fun CallOutcomePrompt() {
    val context = LocalContext.current
    var pending by remember { mutableStateOf<PendingCall?>(null) }
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) {
        val p = CallTracker.pending(context)
        // Give the dialer a moment to open before asking.
        pending = if (p != null && System.currentTimeMillis() - p.at > 4_000L) p else null
    }
    pending?.let { call ->
        CallOutcomeDialog(call = call, onClose = { pending = null })
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun CallOutcomeDialog(call: PendingCall, onClose: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var outcome by remember { mutableStateOf<CallOutcome?>(null) }
    var followUp by remember { mutableStateOf(FollowUp.NONE) }
    var notes by remember { mutableStateOf("") }
    var saving by remember { mutableStateOf(false) }
    val who = call.name?.takeIf { it.isNotBlank() } ?: call.phone

    val chipColors = FilterChipDefaults.filterChipColors(
        selectedContainerColor = DragonColors.Green,
        selectedLabelColor = DragonColors.GoldLight,
    )

    AlertDialog(
        onDismissRequest = { },
        title = { Text("📞 نتيجة المكالمة") },
        text = {
            Column(
                Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Text("$who • ${Fmt.dateTime(call.at)}", color = DragonColors.TextDim, fontSize = 13.sp)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    CallOutcome.entries.forEach { o ->
                        FilterChip(
                            selected = outcome == o,
                            onClick = { outcome = o; followUp = o.defaultFollowUp },
                            label = { Text("${o.emoji} ${o.label}") },
                            colors = chipColors,
                        )
                    }
                }
                OutlinedTextField(
                    value = notes,
                    onValueChange = { notes = it },
                    label = { Text("ماذا اتفقتما؟ (اختياري)") },
                    minLines = 2,
                    maxLines = 4,
                    modifier = Modifier.fillMaxWidth(),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = DragonColors.Gold,
                        focusedLabelColor = DragonColors.Gold,
                    ),
                )
                Text("متابعة تلقائية", color = DragonColors.Gold, fontWeight = FontWeight.Bold, fontSize = 14.sp)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    FollowUp.entries.forEach { f ->
                        FilterChip(
                            selected = followUp == f,
                            onClick = { followUp = f },
                            label = { Text(f.label) },
                            colors = chipColors,
                        )
                    }
                }
            }
        },
        confirmButton = {
            TextButton(
                enabled = outcome != null && !saving,
                onClick = {
                    val o = outcome ?: return@TextButton
                    saving = true
                    scope.launch {
                        val at = CallTracker.record(context, call, o, notes, followUp)
                        Notifications.cancelCallPrompt(context)
                        val msg = if (at != null) "تم الحفظ ✓ وأُنشئت متابعة ${Fmt.dateTime(at)}" else "تم حفظ نتيجة المكالمة ✓"
                        Toast.makeText(context, msg, Toast.LENGTH_LONG).show()
                        onClose()
                    }
                },
            ) { Text("حفظ", fontWeight = FontWeight.Bold) }
        },
        dismissButton = {
            TextButton(onClick = {
                CallTracker.clear(context)
                Notifications.cancelCallPrompt(context)
                onClose()
            }) { Text("تخطي") }
        },
    )
}
