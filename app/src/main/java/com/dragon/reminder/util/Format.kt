package com.dragon.reminder.util

import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.math.abs

object Fmt {
    private val arabic: Locale = Locale.forLanguageTag("ar")
    private val dateFormat = DateTimeFormatter.ofPattern("EEEE، d MMMM yyyy", arabic)
    private val shortDateFormat = DateTimeFormatter.ofPattern("d MMMM", arabic)
    private val timeFormat = DateTimeFormatter.ofPattern("h:mm a", arabic)

    private fun zoned(ms: Long) = Instant.ofEpochMilli(ms).atZone(ZoneId.systemDefault())

    fun date(ms: Long): String = zoned(ms).format(dateFormat)
    fun date(d: LocalDate): String = d.format(dateFormat)
    fun shortDate(d: LocalDate): String = d.format(shortDateFormat)
    fun time(ms: Long): String = zoned(ms).format(timeFormat)
    fun time(hour: Int, minute: Int): String =
        java.time.LocalTime.of(hour, minute).format(timeFormat)

    /** "اليوم • 3:30 م" / "غداً • ..." / full date. */
    fun dateTime(ms: Long): String {
        val d = zoned(ms).toLocalDate()
        val today = LocalDate.now()
        val day = when (d) {
            today -> "اليوم"
            today.plusDays(1) -> "غداً"
            today.minusDays(1) -> "أمس"
            else -> date(ms)
        }
        return "$day • ${time(ms)}"
    }

    /** Human relative time: "بعد 5 دقائق" / "منذ ساعتين". */
    fun relative(ms: Long, now: Long): String {
        val diffMin = (ms - now) / 60_000L
        val m = abs(diffMin)
        val amount = when {
            m < 1 -> return if (diffMin >= 0) "الآن" else "قبل لحظات"
            m < 60 -> plural(m, "دقيقة", "دقيقتين", "دقائق")
            m < 60 * 24 -> plural(m / 60, "ساعة", "ساعتين", "ساعات")
            else -> plural(m / (60 * 24), "يوم", "يومين", "أيام")
        }
        return if (diffMin >= 0) "بعد $amount" else "منذ $amount"
    }

    private fun plural(n: Long, one: String, two: String, few: String): String = when {
        n == 1L -> one
        n == 2L -> two
        n in 3L..10L -> "$n $few"
        else -> "$n $one"
    }
}
