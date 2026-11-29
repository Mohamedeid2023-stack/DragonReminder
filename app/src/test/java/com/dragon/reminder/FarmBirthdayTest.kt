package com.dragon.reminder

import com.dragon.reminder.domain.Birthdays
import com.dragon.reminder.domain.FarmSchedule
import com.dragon.reminder.domain.Recurrence
import com.dragon.reminder.domain.RepeatMode
import com.dragon.reminder.domain.VaccineStep
import com.dragon.reminder.domain.VaccineSteps
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZonedDateTime

class FarmBirthdayTest {
    private val zone = ZoneId.of("Africa/Cairo")
    private fun ms(y: Int, m: Int, d: Int, h: Int = 0, min: Int = 0) =
        ZonedDateTime.of(y, m, d, h, min, 0, 0, zone).toInstant().toEpochMilli()

    @Test
    fun stepsRoundTripAndSort() {
        val steps = listOf(
            VaccineStep(14, "جمبورو", "مياه الشرب"),
            VaccineStep(7, "هتشنر\tB1", "تقطير"),
            VaccineStep(3, "", "ignored"),
        )
        val decoded = VaccineSteps.decode(VaccineSteps.encode(steps))
        assertEquals(listOf(VaccineStep(7, "هتشنر B1", "تقطير"), VaccineStep(14, "جمبورو", "مياه الشرب")), decoded)
    }

    @Test
    fun repeatedDosesAndMethod() {
        val steps = FarmSchedule.repeatedSteps("تجريع ديدان", "بالفم", 0, 90, 200)
        assertEquals(listOf(0, 90, 180), steps.map { it.dayAge })
        assertEquals("بالفم", FarmSchedule.methodFrom(FarmSchedule.message("دفعة 1", steps[1])))
        assertEquals("", FarmSchedule.methodFrom("دفعة 1 • اليوم 7"))
    }

    @Test
    fun vaccinationDateFromBatchStart() {
        val start = LocalDate.of(2026, 11, 25).toEpochDay()
        assertEquals(ms(2026, 12, 2, 8, 0), FarmSchedule.dueAt(start, 7, 8, 0, zone))
        assertEquals(5L, FarmSchedule.ageInDays(start, ms(2026, 11, 30, 23, 0), zone))
    }

    @Test
    fun birthdayNextOccurrence() {
        val now = ms(2026, 11, 30, 12, 0)
        assertEquals(ms(2027, 3, 15, 9, 0), Birthdays.nextOccurrence(3, 15, 9, 0, now, zone))
        assertEquals(ms(2026, 12, 5, 9, 0), Birthdays.nextOccurrence(12, 5, 9, 0, now, zone))
        // Today, but the time already passed -> next year
        assertEquals(ms(2027, 11, 30, 9, 0), Birthdays.nextOccurrence(11, 30, 9, 0, now, zone))
        // 29 Feb in a non-leap year
        assertEquals(ms(2027, 2, 28, 9, 0), Birthdays.nextOccurrence(2, 29, 9, 0, now, zone))
    }

    @Test
    fun ageAndDays() {
        assertEquals(31, Birthdays.ageOn(1996, ms(2027, 3, 15), zone))
        assertNull(Birthdays.ageOn(null, ms(2027, 3, 15), zone))
        assertEquals(5L, Birthdays.daysUntil(ms(2026, 12, 5, 9, 0), ms(2026, 11, 30, 23, 0), zone))
    }

    @Test
    fun yearlyRepeat() {
        val t = ms(2026, 12, 5, 9, 0)
        assertEquals(ms(2027, 12, 5, 9, 0), Recurrence.next(t, RepeatMode.YEARLY, t, zone))
    }
}
