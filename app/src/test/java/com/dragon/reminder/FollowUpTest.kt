package com.dragon.reminder

import com.dragon.reminder.domain.CallOutcome
import com.dragon.reminder.domain.FollowUp
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.time.ZoneId
import java.time.ZonedDateTime

class FollowUpTest {
    private val zone = ZoneId.of("Africa/Cairo")
    private val now = ZonedDateTime.of(2026, 11, 30, 23, 30, 0, 0, zone).toInstant().toEpochMilli()

    private fun at(d: Int, h: Int) = ZonedDateTime.of(2026, 12, d, h, 0, 0, 0, zone).toInstant().toEpochMilli()

    @Test
    fun followUpTimes() {
        assertNull(FollowUp.NONE.at(now, zone))
        assertEquals(now + 3_600_000L, FollowUp.HOUR.at(now, zone))
        assertEquals(at(1, 10), FollowUp.TOMORROW.at(now, zone))
        assertEquals(at(3, 10), FollowUp.THREE_DAYS.at(now, zone))
        assertEquals(at(7, 10), FollowUp.WEEK.at(now, zone))
    }

    @Test
    fun outcomeDefaults() {
        assertEquals(FollowUp.HOUR, CallOutcome.NO_ANSWER.defaultFollowUp)
        assertEquals(FollowUp.TOMORROW, CallOutcome.CALL_BACK.defaultFollowUp)
        assertEquals(CallOutcome.BUSY, CallOutcome.from("BUSY"))
        assertNull(CallOutcome.from("???"))
    }
}
