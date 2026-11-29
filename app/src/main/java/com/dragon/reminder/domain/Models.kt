package com.dragon.reminder.domain

enum class ReminderType(val label: String, val emoji: String) {
    PERSONAL("موعد شخصي", "👤"),
    CALL_CLIENT("اتصال بعميل", "📞"),
    FOLLOW_UP("متابعة عميل", "🔁"),
    COLLECTION("تحصيل مبلغ", "💰"),
    MEETING("اجتماع", "🤝"),
    WORK_TASK("مهمة عمل", "💼"),
    VACCINATION("تحصين المزرعة", "💉"),
    BIRTHDAY("عيد ميلاد", "🎂"),
    GENERAL("تذكير عام", "🔔");

    companion object {
        fun from(name: String?): ReminderType = entries.firstOrNull { it.name == name } ?: GENERAL
    }
}

enum class RepeatMode(val label: String) {
    NONE("بدون تكرار"),
    DAILY("يومياً"),
    WEEKLY("أسبوعياً"),
    MONTHLY("شهرياً"),
    YEARLY("سنوياً");

    companion object {
        fun from(name: String?): RepeatMode = entries.firstOrNull { it.name == name } ?: NONE
    }
}

object ReminderStatus {
    const val ACTIVE = "ACTIVE"
    const val COMPLETED = "COMPLETED"
}

val SNOOZE_OPTIONS = listOf(5, 10, 15)
