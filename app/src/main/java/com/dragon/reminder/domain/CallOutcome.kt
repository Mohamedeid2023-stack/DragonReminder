package com.dragon.reminder.domain

import java.time.Instant
import java.time.LocalTime
import java.time.ZoneId

enum class CallOutcome(val label: String, val emoji: String, val defaultFollowUp: FollowUp) {
    ANSWERED("ردّ وتم الاتفاق", "✅", FollowUp.NONE),
    NO_ANSWER("لم يرد", "📵", FollowUp.HOUR),
    CALL_BACK("طلب معاودة الاتصال", "🔁", FollowUp.TOMORROW),
    BUSY("مشغول / مغلق", "⛔", FollowUp.THREE_HOURS),
    REFUSED("رفض / غير مهتم", "❌", FollowUp.NONE);

    companion object {
        fun from(name: String?): CallOutcome? = entries.firstOrNull { it.name == name }
    }
}

enum class FollowUp(val label: String) {
    NONE("بدون متابعة"),
    HOUR("بعد ساعة"),
    THREE_HOURS("بعد 3 ساعات"),
    TOMORROW("غداً 10 صباحاً"),
    THREE_DAYS("بعد 3 أيام"),
    WEEK("بعد أسبوع");

    /** Absolute time of the follow-up, or null for [NONE]. Day-based options land at 10:00. */
    fun at(now: Long, zone: ZoneId = ZoneId.systemDefault()): Long? {
        val base = Instant.ofEpochMilli(now).atZone(zone)
        val tenAm = LocalTime.of(10, 0)
        return when (this) {
            NONE -> null
            HOUR -> now + 60 * 60_000L
            THREE_HOURS -> now + 3 * 60 * 60_000L
            TOMORROW -> base.toLocalDate().plusDays(1).atTime(tenAm).atZone(zone).toInstant().toEpochMilli()
            THREE_DAYS -> base.toLocalDate().plusDays(3).atTime(tenAm).atZone(zone).toInstant().toEpochMilli()
            WEEK -> base.toLocalDate().plusDays(7).atTime(tenAm).atZone(zone).toInstant().toEpochMilli()
        }
    }
}
