package com.dragon.reminder

import com.dragon.reminder.domain.Recurrence
import com.dragon.reminder.domain.RepeatMode
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.time.ZoneId
import java.time.ZonedDateTime

class RecurrenceTest {
    private val zone = ZoneId.of("Africa/Cairo")

    private fun ms(y: Int, m: Int, d: Int, h: Int, min: Int): Long =
        ZonedDateTime.of(y, m, d, h, min, 0, 0, zone).toInstant().toEpochMilli()

    @Test
    fun noRepeatReturnsNull() {
        val t = ms(2026, 1, 1, 9, 0)
        assertNull(Recurrence.next(t, RepeatMode.NONE, t, zone))
    }

    @Test
    fun dailyGoesToNextDay() {
        val t = ms(2026, 1, 1, 9, 0)
        assertEquals(ms(2026, 1, 2, 9, 0), Recurrence.next(t, RepeatMode.DAILY, t, zone))
    }

    @Test
    fun dailySkipsMissedDays() {
        val t = ms(2026, 1, 1, 9, 0)
        val now = ms(2026, 1, 10, 10, 0)
        assertEquals(ms(2026, 1, 11, 9, 0), Recurrence.next(t, RepeatMode.DAILY, now, zone))
    }

    @Test
    fun weekly() {
        val t = ms(2026, 3, 5, 18, 30)
        assertEquals(ms(2026, 3, 12, 18, 30), Recurrence.next(t, RepeatMode.WEEKLY, t, zone))
    }

    @Test
    fun monthlyClampsToEndOfMonth() {
        val t = ms(2026, 1, 31, 8, 0)
        assertEquals(ms(2026, 2, 28, 8, 0), Recurrence.next(t, RepeatMode.MONTHLY, t, zone))
    }

    @Test
    fun resultIsAlwaysInFuture() {
        val t = ms(2026, 5, 1, 12, 0)
        val now = ms(2026, 5, 1, 12, 0) + 1
        val next = Recurrence.next(t, RepeatMode.DAILY, now, zone)!!
        assert(next > now)
    }
}
