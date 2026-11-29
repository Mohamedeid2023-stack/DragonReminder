package com.dragon.reminder.data

import android.content.ContentValues
import android.content.Context
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import androidx.room.withTransaction
import com.dragon.reminder.dragonApp
import org.json.JSONArray
import org.json.JSONObject

/** Everything the user owns, as stored in the backup file. */
data class BackupData(
    val exportedAt: Long,
    val clients: List<Client>,
    val reminders: List<Reminder>,
    val calls: List<CallLog>,
)

class BackupFormatException(message: String) : Exception(message)

/** JSON (de)serialisation of [BackupData]. Format is versioned so future app versions can still read it. */
object BackupCodec {
    const val APP = "DragonReminder"
    const val FORMAT = 1

    fun encode(data: BackupData): String {
        val root = JSONObject()
        root.put("app", APP)
        root.put("format", FORMAT)
        root.put("exportedAt", data.exportedAt)
        root.put("clients", JSONArray().apply { data.clients.forEach { put(client(it)) } })
        root.put("reminders", JSONArray().apply { data.reminders.forEach { put(reminder(it)) } })
        root.put("calls", JSONArray().apply { data.calls.forEach { put(call(it)) } })
        return root.toString(2)
    }

    fun decode(text: String): BackupData {
        val root = try {
            JSONObject(text)
        } catch (e: Exception) {
            throw BackupFormatException("الملف ليس نسخة احتياطية صالحة")
        }
        if (root.optString("app") != APP) throw BackupFormatException("هذا الملف ليس نسخة احتياطية من DRAGON REMINDER")
        if (root.optInt("format", 0) > FORMAT) {
            throw BackupFormatException("هذه النسخة من إصدار أحدث من التطبيق. حدّث التطبيق أولاً.")
        }
        return BackupData(
            exportedAt = root.optLong("exportedAt", 0L),
            clients = root.optJSONArray("clients").objects().map { readClient(it) },
            reminders = root.optJSONArray("reminders").objects().map { readReminder(it) },
            calls = root.optJSONArray("calls").objects().map { readCall(it) },
        )
    }

    // ---- writers ----
    private fun JSONObject.putOpt2(key: String, value: Any?): JSONObject = put(key, value ?: JSONObject.NULL)

    private fun client(c: Client) = JSONObject()
        .put("id", c.id).put("name", c.name).putOpt2("phone", c.phone)
        .put("notes", c.notes).put("createdAt", c.createdAt)

    private fun reminder(r: Reminder) = JSONObject()
        .put("id", r.id).put("title", r.title).put("message", r.message).putOpt2("phone", r.phone)
        .put("triggerAt", r.triggerAt).put("type", r.type).put("repeat", r.repeat)
        .putOpt2("soundUri", r.soundUri).putOpt2("soundName", r.soundName)
        .put("snoozeMinutes", r.snoozeMinutes).put("status", r.status)
        .putOpt2("snoozedUntil", r.snoozedUntil).put("createdAt", r.createdAt)
        .putOpt2("completedAt", r.completedAt).putOpt2("clientId", r.clientId)
        .putOpt2("amount", r.amount).putOpt2("collectedAmount", r.collectedAmount)
        .putOpt2("collectedAt", r.collectedAt).putOpt2("whatsappMessage", r.whatsappMessage)
        .put("preReminderMinutes", r.preReminderMinutes)

    private fun call(c: CallLog) = JSONObject()
        .put("id", c.id).putOpt2("clientId", c.clientId).putOpt2("reminderId", c.reminderId)
        .put("phone", c.phone).putOpt2("contactName", c.contactName).put("outcome", c.outcome)
        .put("notes", c.notes).put("at", c.at).putOpt2("followUpAt", c.followUpAt)

    // ---- readers ----
    private fun JSONArray?.objects(): List<JSONObject> =
        if (this == null) emptyList() else (0 until length()).map { getJSONObject(it) }

    private fun JSONObject.str(key: String): String? = if (isNull(key)) null else optString(key)
    private fun JSONObject.long(key: String): Long? = if (isNull(key) || !has(key)) null else getLong(key)
    private fun JSONObject.dbl(key: String): Double? = if (isNull(key) || !has(key)) null else getDouble(key)

    private fun readClient(o: JSONObject) = Client(
        id = o.getLong("id"),
        name = o.getString("name"),
        phone = o.str("phone"),
        notes = o.optString("notes", ""),
        createdAt = o.optLong("createdAt", System.currentTimeMillis()),
    )

    private fun readReminder(o: JSONObject) = Reminder(
        id = o.getLong("id"),
        title = o.getString("title"),
        message = o.optString("message", ""),
        phone = o.str("phone"),
        triggerAt = o.getLong("triggerAt"),
        type = o.optString("type", "GENERAL"),
        repeat = o.optString("repeat", "NONE"),
        soundUri = o.str("soundUri"),
        soundName = o.str("soundName"),
        snoozeMinutes = o.optInt("snoozeMinutes", 5),
        status = o.optString("status", "ACTIVE"),
        snoozedUntil = o.long("snoozedUntil"),
        createdAt = o.optLong("createdAt", System.currentTimeMillis()),
        completedAt = o.long("completedAt"),
        clientId = o.long("clientId"),
        amount = o.dbl("amount"),
        collectedAmount = o.dbl("collectedAmount"),
        collectedAt = o.long("collectedAt"),
        whatsappMessage = o.str("whatsappMessage"),
        preReminderMinutes = o.optInt("preReminderMinutes", 0),
    )

    private fun readCall(o: JSONObject) = CallLog(
        id = o.getLong("id"),
        clientId = o.long("clientId"),
        reminderId = o.long("reminderId"),
        phone = o.getString("phone"),
        contactName = o.str("contactName"),
        outcome = o.optString("outcome", "OTHER"),
        notes = o.optString("notes", ""),
        at = o.optLong("at", System.currentTimeMillis()),
        followUpAt = o.long("followUpAt"),
    )
}

/** Export / import of the whole database, plus the daily automatic copy. */
class BackupManager(private val context: Context) {
    private val db = AppDatabase.get(context)

    suspend fun snapshot(): BackupData = BackupData(
        exportedAt = System.currentTimeMillis(),
        clients = db.clientDao().getAll(),
        reminders = db.reminderDao().getAll(),
        calls = db.callLogDao().getAll(),
    )

    /** Writes a backup to a file the user picked. */
    suspend fun exportTo(uri: Uri): BackupData {
        val data = snapshot()
        val out = context.contentResolver.openOutputStream(uri, "wt")
            ?: throw BackupFormatException("تعذّر فتح الملف للكتابة")
        out.use { it.write(BackupCodec.encode(data).toByteArray(Charsets.UTF_8)) }
        context.dragonApp.settings.setLastBackupAt(data.exportedAt)
        return data
    }

    fun read(uri: Uri): BackupData {
        val text = context.contentResolver.openInputStream(uri)?.use { it.readBytes().toString(Charsets.UTF_8) }
            ?: throw BackupFormatException("تعذّر قراءة الملف")
        return BackupCodec.decode(text)
    }

    /** Replaces everything with [data] and re-registers all alarms. */
    suspend fun restore(data: BackupData) {
        val repo = context.dragonApp.repository
        repo.cancelAllAlarms()
        db.withTransaction {
            db.callLogDao().deleteAll()
            db.reminderDao().deleteAll()
            db.clientDao().deleteAll()
            db.clientDao().insertAll(data.clients)
            db.reminderDao().insertAll(data.reminders)
            db.callLogDao().insertAll(data.calls)
        }
        repo.rescheduleAll()
    }

    /**
     * Daily automatic copy to Downloads/DragonReminder (Android 10+, no permission needed).
     * The file survives uninstalling the app, so it can be restored on a new phone.
     */
    suspend fun autoBackupIfDue(force: Boolean = false): Boolean {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) return false
        val settings = context.dragonApp.settings
        val s = settings.current()
        if (!s.autoBackup && !force) return false
        val now = System.currentTimeMillis()
        if (!force && now - s.lastAutoBackupAt < 20 * 60 * 60 * 1000L) return false
        val data = snapshot()
        if (data.reminders.isEmpty() && data.clients.isEmpty()) return false

        val resolver = context.contentResolver
        val collection = MediaStore.Downloads.EXTERNAL_CONTENT_URI
        val relative = Environment.DIRECTORY_DOWNLOADS + "/DragonReminder/"
        val existing = resolver.query(
            collection,
            arrayOf(MediaStore.MediaColumns._ID),
            "${MediaStore.MediaColumns.DISPLAY_NAME}=? AND ${MediaStore.MediaColumns.RELATIVE_PATH}=?",
            arrayOf(AUTO_FILE, relative),
            null,
        )?.use { c -> if (c.moveToFirst()) Uri.withAppendedPath(collection, c.getLong(0).toString()) else null }

        val target = existing ?: resolver.insert(collection, ContentValues().apply {
            put(MediaStore.MediaColumns.DISPLAY_NAME, AUTO_FILE)
            put(MediaStore.MediaColumns.MIME_TYPE, "application/json")
            put(MediaStore.MediaColumns.RELATIVE_PATH, relative)
        }) ?: return false

        resolver.openOutputStream(target, "wt")?.use {
            it.write(BackupCodec.encode(data).toByteArray(Charsets.UTF_8))
        } ?: return false
        settings.setLastAutoBackupAt(now)
        return true
    }

    companion object {
        const val AUTO_FILE = "DragonReminder-auto-backup.json"
    }
}
