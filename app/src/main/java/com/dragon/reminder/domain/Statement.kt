package com.dragon.reminder.domain

import com.dragon.reminder.data.Reminder

data class StatementLine(
    val at: Long,
    val title: String,
    /** Amount billed / due for this line. */
    val due: Double?,
    /** Amount collected for this line. */
    val collected: Double?,
    val pending: Boolean,
)

data class Statement(
    val lines: List<StatementLine>,
    val totalDue: Double,
    val totalCollected: Double,
    /** Still to collect (active reminders with an amount). */
    val remaining: Double,
)

object StatementBuilder {
    /** Account statement for one client from all of his reminders that carry money. */
    fun build(reminders: List<Reminder>): Statement {
        val lines = reminders
            .filter { it.amount != null || it.collectedAmount != null }
            .map {
                StatementLine(
                    at = it.collectedAt ?: it.nextFireAt(),
                    title = it.title,
                    due = it.amount,
                    collected = it.collectedAmount,
                    pending = it.isActive(),
                )
            }
            .sortedBy { it.at }
        return Statement(
            lines = lines,
            totalDue = lines.sumOf { it.due ?: 0.0 },
            totalCollected = lines.sumOf { it.collected ?: 0.0 },
            remaining = lines.filter { it.pending }.sumOf { it.due ?: 0.0 },
        )
    }
}
