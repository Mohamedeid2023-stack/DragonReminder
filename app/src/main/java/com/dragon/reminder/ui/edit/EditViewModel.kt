package com.dragon.reminder.ui.edit

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.dragon.reminder.DragonApp
import com.dragon.reminder.alarm.Sounds
import com.dragon.reminder.data.Client
import com.dragon.reminder.data.Reminder
import com.dragon.reminder.domain.Money
import com.dragon.reminder.domain.ReminderStatus
import com.dragon.reminder.domain.ReminderType
import com.dragon.reminder.domain.RepeatMode
import kotlinx.coroutines.launch
import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.ZoneId

class EditViewModel(
    private val app: DragonApp,
    private val id: Long,
    private val initialClientId: Long? = null,
) : ViewModel() {
    val isNew = id == 0L

    var title by mutableStateOf("")
    var message by mutableStateOf("")
    var phone by mutableStateOf("")
    var date: LocalDate by mutableStateOf(LocalDate.now())
    var time: LocalTime by mutableStateOf(LocalTime.now())
    var type by mutableStateOf(ReminderType.GENERAL)
    var repeat by mutableStateOf(RepeatMode.NONE)
    var snoozeMinutes by mutableIntStateOf(5)
    var soundUri by mutableStateOf<String?>(null)
    var soundName by mutableStateOf(Sounds.BUILTIN_NAME)
    var error by mutableStateOf<String?>(null)
    var saving by mutableStateOf(false)
    var loaded by mutableStateOf(isNew)

    // ---- v2 ----
    var clientId by mutableStateOf<Long?>(null)
    var clientName by mutableStateOf<String?>(null)
    var amountText by mutableStateOf("")
    var whatsappMessage by mutableStateOf("")
    var preReminderMinutes by mutableIntStateOf(0)

    val clients = app.clients.observeAll()

    private var original: Reminder? = null

    init {
        val start = LocalDateTime.now().plusMinutes(5).withSecond(0).withNano(0)
        date = start.toLocalDate()
        time = start.toLocalTime()
        viewModelScope.launch {
            if (isNew) {
                snoozeMinutes = app.settings.current().defaultSnooze
                initialClientId?.let { cid -> app.clients.get(cid)?.let { selectClient(it) } }
            } else {
                app.repository.get(id)?.let { fill(it) }
                loaded = true
            }
        }
    }

    private fun fill(r: Reminder) {
        original = r
        title = r.title
        message = r.message
        phone = r.phone.orEmpty()
        val dt = Instant.ofEpochMilli(r.triggerAt).atZone(ZoneId.systemDefault()).toLocalDateTime()
        date = dt.toLocalDate()
        time = dt.toLocalTime().withSecond(0).withNano(0)
        type = r.reminderType()
        repeat = r.repeatMode()
        snoozeMinutes = r.snoozeMinutes
        soundUri = r.soundUri
        soundName = r.soundName ?: Sounds.BUILTIN_NAME
        amountText = r.amount?.let { if (it % 1.0 == 0.0) it.toLong().toString() else it.toString() }.orEmpty()
        whatsappMessage = r.whatsappMessage.orEmpty()
        preReminderMinutes = r.preReminderMinutes
        clientId = r.clientId
        r.clientId?.let { cid ->
            viewModelScope.launch { clientName = app.clients.get(cid)?.name }
        }
    }

    /** Links a client (null = none). Fills the phone from the client when empty. */
    fun selectClient(client: Client?) {
        clientId = client?.id
        clientName = client?.name
        if (client != null && phone.isBlank() && !client.phone.isNullOrBlank()) {
            phone = client.phone
        }
    }

    /** Saves a brand-new client from the picker and links it. */
    fun addClient(client: Client) {
        viewModelScope.launch {
            val newId = app.clients.save(client)
            selectClient(client.copy(id = newId))
        }
    }

    fun onAmountChange(value: String) {
        amountText = Money.sanitizeInput(value)
        error = null
    }

    fun setSound(uri: String?, name: String) {
        soundUri = uri
        soundName = name
    }

    fun onPhoneChange(value: String) {
        phone = value.filter { it.isDigit() || it == '+' || it == ' ' || it == '-' }.take(20)
    }

    fun triggerMillis(): Long =
        LocalDateTime.of(date, time).atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()

    /** Validates, saves and schedules. Calls [onSaved] with the new id on success. */
    fun save(onSaved: (Long) -> Unit) {
        if (saving) return
        if (title.isBlank()) {
            error = "اكتب عنوان التذكير أولاً"
            return
        }
        val at = triggerMillis()
        if (at <= System.currentTimeMillis()) {
            error = "الموعد المختار مضى. اختر تاريخاً ووقتاً في المستقبل."
            return
        }
        val amount = if (type == ReminderType.COLLECTION) Money.parse(amountText) else null
        if (type == ReminderType.COLLECTION && amountText.isNotBlank() && amount == null) {
            error = "المبلغ غير صحيح"
            return
        }
        error = null
        saving = true
        val base = original ?: Reminder(title = "", triggerAt = at)
        val reminder = base.copy(
            title = title.trim(),
            message = message.trim(),
            phone = phone.trim().ifBlank { null },
            triggerAt = at,
            type = type.name,
            repeat = repeat.name,
            soundUri = soundUri,
            soundName = soundName,
            snoozeMinutes = snoozeMinutes,
            status = ReminderStatus.ACTIVE,
            snoozedUntil = null,
            completedAt = null,
            clientId = clientId,
            amount = amount,
            collectedAmount = null,
            collectedAt = null,
            whatsappMessage = whatsappMessage.trim().ifBlank { null },
            preReminderMinutes = preReminderMinutes,
        )
        viewModelScope.launch {
            val newId = app.repository.save(reminder)
            saving = false
            onSaved(newId)
        }
    }
}
