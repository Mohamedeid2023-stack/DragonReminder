package com.dragon.reminder

import com.dragon.reminder.data.Reminder
import com.dragon.reminder.domain.ReminderStatus
import com.dragon.reminder.domain.ReminderType
import com.dragon.reminder.domain.Stats
import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.ZoneId
import java.time.ZonedDateTime

class StatsTest {
    private val zone = ZoneId.of("Africa/Cairo")
    private val now = ZonedDateTime.of(2026, 11, 10, 12, 0, 0, 0, zone).toInstant().toEpochMilli()
    private val hour = 3_600_000L

    private fun collection(id: Long, at: Long, amount: Double, clientId: Long? = null) = Reminder(
        id = id, title = "r$id", triggerAt = at, type = ReminderType.COLLECTION.name,
        amount = amount, clientId = clientId,
    )

    @Test
    fun moneySummary() {
        val list = listOf(
            collection(1, now + 2 * hour, 1000.0),              // due today
            collection(2, now - hour, 500.0),                   // overdue
            collection(3, now + 5 * 24 * hour, 2000.0),         // later this month
            collection(4, now + 40 * 24 * hour, 9999.0),        // next month: ignored
            collection(5, now - 3 * 24 * hour, 750.0).copy(     // collected this month
                status = ReminderStatus.COMPLETED, collectedAmount = 700.0, collectedAt = now - 3 * 24 * hour,
            ),
            Reminder(id = 6, title = "no money", triggerAt = now + hour),
        )
        val s = Stats.money(list, now, zone)
        assertEquals(1000.0, s.dueToday, 0.001)
        assertEquals(500.0, s.overdue, 0.001)
        assertEquals(2000.0, s.laterThisMonth, 0.001)
        assertEquals(700.0, s.collectedThisMonth, 0.001)
        assertEquals(true, s.hasAny)
    }

    @Test
    fun clientSummary() {
        val list = listOf(
            collection(1, now + hour, 300.0, 7),
            collection(2, now + 2 * hour, 200.0, 7),
            collection(3, now - 9 * hour, 100.0, 7).copy(
                status = ReminderStatus.COMPLETED, collectedAmount = 100.0, collectedAt = now,
            ),
        )
        val c = Stats.client(list, now)
        assertEquals(2, c.activeCount)
        assertEquals(500.0, c.due, 0.001)
        assertEquals(100.0, c.collected, 0.001)
        assertEquals(now + hour, c.nextAt)
    }
}
