package com.dragon.reminder.domain

import com.dragon.reminder.data.Reminder
import java.time.Instant
import java.time.ZoneId

data class MoneySummary(
    /** Active amounts whose time is later today. */
    val dueToday: Double = 0.0,
    /** Active amounts whose time has already passed (not collected yet). */
    val overdue: Double = 0.0,
    /** Active amounts after today, within the current month. */
    val laterThisMonth: Double = 0.0,
    /** Collected during the current month. */
    val collectedThisMonth: Double = 0.0,
    /** True when at least one reminder carries an amount. */
    val hasAny: Boolean = false,
)

data class ClientSummary(
    val activeCount: Int = 0,
    val due: Double = 0.0,
    val collected: Double = 0.0,
    val nextAt: Long? = null,
)

object Stats {

    fun money(all: List<Reminder>, now: Long, zone: ZoneId = ZoneId.systemDefault()): MoneySummary {
        val today = Instant.ofEpochMilli(now).atZone(zone).toLocalDate()
        val endOfToday = today.plusDays(1).atStartOfDay(zone).toInstant().toEpochMilli()
        val endOfMonth = today.withDayOfMonth(1).plusMonths(1).atStartOfDay(zone).toInstant().toEpochMilli()
        val startOfMonth = today.withDayOfMonth(1).atStartOfDay(zone).toInstant().toEpochMilli()

        var dueToday = 0.0
        var overdue = 0.0
        var later = 0.0
        var collected = 0.0
        var any = false
        for (r in all) {
            val amount = r.amount
            if (amount != null || r.collectedAmount != null) any = true
            if (r.isActive() && amount != null) {
                val at = r.nextFireAt()
                when {
                    at <= now -> overdue += amount
                    at < endOfToday -> dueToday += amount
                    at < endOfMonth -> later += amount
                }
            }
            val c = r.collectedAmount
            val cAt = r.collectedAt
            if (c != null && cAt != null && cAt >= startOfMonth && cAt < endOfMonth) collected += c
        }
        return MoneySummary(dueToday, overdue, later, collected, any)
    }

    fun client(reminders: List<Reminder>, now: Long): ClientSummary {
        val active = reminders.filter { it.isActive() }
        return ClientSummary(
            activeCount = active.size,
            due = active.sumOf { it.amount ?: 0.0 },
            collected = reminders.sumOf { it.collectedAmount ?: 0.0 },
            nextAt = active.map { it.nextFireAt() }.filter { it > now }.minOrNull(),
        )
    }
}
