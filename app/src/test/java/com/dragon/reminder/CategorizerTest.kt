package com.dragon.reminder

import com.dragon.reminder.data.Reminder
import com.dragon.reminder.domain.Categorizer
import com.dragon.reminder.domain.DateFilter
import com.dragon.reminder.domain.ReminderStatus
import com.dragon.reminder.domain.ReminderType
import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.ZoneId
import java.time.ZonedDateTime

class CategorizerTest {
    private val zone = ZoneId.of("Africa/Cairo")
    private val now = ZonedDateTime.of(2026, 11, 29, 12, 0, 0, 0, zone).toInstant().toEpochMilli()
    private val hour = 3_600_000L

    private fun r(id: Long, at: Long, status: String = ReminderStatus.ACTIVE, type: ReminderType = ReminderType.GENERAL, title: String = "t$id") =
        Reminder(id = id, title = title, triggerAt = at, status = status, type = type.name)

    private val data = listOf(
        r(1, now + hour),                  // today
        r(2, now + 30 * hour),             // upcoming (tomorrow)
        r(3, now - hour),                  // overdue
        r(4, now - 2 * hour, ReminderStatus.COMPLETED), // completed
        r(5, now + 2 * hour, type = ReminderType.CALL_CLIENT, title = "اتصال أحمد"),
    )

    @Test
    fun bucketsAreCorrect() {
        val c = Categorizer.categorize(data, now, zone = zone)
        assertEquals(listOf(1L, 5L), c.today.map { it.id })
        assertEquals(listOf(2L), c.upcoming.map { it.id })
        assertEquals(listOf(3L), c.overdue.map { it.id })
        assertEquals(listOf(4L), c.completed.map { it.id })
    }

    @Test
    fun snoozedReminderUsesSnoozeTime() {
        val snoozed = r(6, now - hour).copy(snoozedUntil = now + 10 * 60_000L)
        val c = Categorizer.categorize(listOf(snoozed), now, zone = zone)
        assertEquals(listOf(6L), c.today.map { it.id })
    }

    @Test
    fun searchAndTypeFilter() {
        val bySearch = Categorizer.categorize(data, now, query = "أحمد", zone = zone)
        assertEquals(listOf(5L), bySearch.today.map { it.id })
        val byType = Categorizer.categorize(data, now, type = ReminderType.CALL_CLIENT, zone = zone)
        assertEquals(1, byType.today.size + byType.upcoming.size + byType.overdue.size + byType.completed.size)
    }

    @Test
    fun dateFilterToday() {
        val c = Categorizer.categorize(data, now, dateFilter = DateFilter.Today, zone = zone)
        assertEquals(0, c.upcoming.size)
    }
}
