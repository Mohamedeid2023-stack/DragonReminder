package com.dragon.reminder

import com.dragon.reminder.data.Reminder
import com.dragon.reminder.domain.ReminderStatus
import com.dragon.reminder.domain.StatementBuilder
import org.junit.Assert.assertEquals
import org.junit.Test

class StatementTest {
    @Test
    fun buildsTotalsAndOrder() {
        val list = listOf(
            Reminder(id = 1, title = "قسط 2", triggerAt = 3000, amount = 500.0),
            Reminder(id = 2, title = "قسط 1", triggerAt = 1000, amount = 500.0, collectedAmount = 450.0,
                collectedAt = 1500, status = ReminderStatus.COMPLETED),
            Reminder(id = 3, title = "مكالمة", triggerAt = 2000),
        )
        val s = StatementBuilder.build(list)
        assertEquals(listOf("قسط 1", "قسط 2"), s.lines.map { it.title })
        assertEquals(1000.0, s.totalDue, 0.001)
        assertEquals(450.0, s.totalCollected, 0.001)
        assertEquals(500.0, s.remaining, 0.001)
    }
}
