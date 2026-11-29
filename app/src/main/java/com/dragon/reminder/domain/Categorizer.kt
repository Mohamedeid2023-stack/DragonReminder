package com.dragon.reminder.domain

import com.dragon.reminder.data.Reminder
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.temporal.TemporalAdjusters
import java.time.DayOfWeek

sealed class DateFilter(val label: String) {
    data object All : DateFilter("كل التواريخ")
    data object Today : DateFilter("اليوم")
    data object Week : DateFilter("هذا الأسبوع")
    data object Month : DateFilter("هذا الشهر")
    data class OnDate(val date: LocalDate) : DateFilter("تاريخ محدد")
}

data class Categorized(
    val today: List<Reminder> = emptyList(),
    val upcoming: List<Reminder> = emptyList(),
    val overdue: List<Reminder> = emptyList(),
    val completed: List<Reminder> = emptyList(),
)

object Categorizer {

    fun matches(
        r: Reminder,
        query: String,
        type: ReminderType?,
        dateFilter: DateFilter,
        zone: ZoneId,
        today: LocalDate,
        clientNames: Map<Long, String> = emptyMap(),
    ): Boolean {
        if (type != null && r.reminderType() != type) return false
        val q = query.trim()
        if (q.isNotEmpty()) {
            val hit = r.title.contains(q, ignoreCase = true) ||
                r.message.contains(q, ignoreCase = true) ||
                (r.phone?.contains(q) == true) ||
                r.reminderType().label.contains(q) ||
                (r.clientId?.let { clientNames[it] }?.contains(q, ignoreCase = true) == true)
            if (!hit) return false
        }
        val d = Instant.ofEpochMilli(r.nextFireAt()).atZone(zone).toLocalDate()
        return when (dateFilter) {
            DateFilter.All -> true
            DateFilter.Today -> d == today
            DateFilter.Week -> {
                // Arab work week starts on Saturday.
                val start = today.with(TemporalAdjusters.previousOrSame(DayOfWeek.SATURDAY))
                !d.isBefore(start) && d.isBefore(start.plusDays(7))
            }
            DateFilter.Month -> d.year == today.year && d.month == today.month
            is DateFilter.OnDate -> d == dateFilter.date
        }
    }

    fun categorize(
        all: List<Reminder>,
        now: Long,
        query: String = "",
        type: ReminderType? = null,
        dateFilter: DateFilter = DateFilter.All,
        zone: ZoneId = ZoneId.systemDefault(),
        clientNames: Map<Long, String> = emptyMap(),
    ): Categorized {
        val today = Instant.ofEpochMilli(now).atZone(zone).toLocalDate()
        val endOfToday = today.plusDays(1).atStartOfDay(zone).toInstant().toEpochMilli()
        val filtered = all.filter { matches(it, query, type, dateFilter, zone, today, clientNames) }

        val active = filtered.filter { it.isActive() }.sortedBy { it.nextFireAt() }
        return Categorized(
            today = active.filter { it.nextFireAt() in (now + 1) until endOfToday },
            upcoming = active.filter { it.nextFireAt() >= endOfToday },
            overdue = active.filter { it.nextFireAt() <= now }.sortedByDescending { it.nextFireAt() },
            completed = filtered.filter { !it.isActive() }
                .sortedByDescending { it.completedAt ?: it.triggerAt },
        )
    }
}
