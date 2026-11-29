package com.dragon.reminder.domain

import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import java.time.temporal.ChronoUnit

enum class AnimalType(val label: String, val emoji: String) {
    BROILER("دواجن تسمين", "🐔"),
    LAYER("دواجن بياض", "🥚"),
    DUCK("بط ورومي", "🦆"),
    CATTLE("أبقار وجاموس", "🐄"),
    SHEEP("أغنام وماعز", "🐑"),
    RABBIT("أرانب", "🐇"),
    OTHER("أخرى", "🌾");

    companion object {
        fun from(name: String?): AnimalType = entries.firstOrNull { it.name == name } ?: OTHER
    }
}

/** One vaccination of a program, given at [dayAge] days of age. */
data class VaccineStep(
    val dayAge: Int,
    val name: String,
    val method: String = "",
) {
    val isValid: Boolean get() = name.isNotBlank() && dayAge >= 0
}

/** Steps are stored as simple text lines: "day<TAB>name<TAB>method". */
object VaccineSteps {
    private fun clean(s: String) = s.replace('\t', ' ').replace('\n', ' ').replace('\r', ' ').trim()

    fun encode(steps: List<VaccineStep>): String =
        steps.filter { it.isValid }
            .sortedBy { it.dayAge }
            .joinToString("\n") { "${it.dayAge}\t${clean(it.name)}\t${clean(it.method)}" }

    fun decode(text: String): List<VaccineStep> =
        text.lines().mapNotNull { line ->
            val parts = line.split('\t')
            val day = parts.getOrNull(0)?.trim()?.toIntOrNull() ?: return@mapNotNull null
            val name = parts.getOrNull(1)?.trim().orEmpty()
            if (name.isEmpty()) return@mapNotNull null
            VaccineStep(day, name, parts.getOrNull(2)?.trim().orEmpty())
        }.sortedBy { it.dayAge }
}

object FarmSchedule {
    /** Date + reminder time of a vaccination given at [dayAge] for a batch that started on [startEpochDay]. */
    fun dueAt(startEpochDay: Long, dayAge: Int, hour: Int, minute: Int, zone: ZoneId = ZoneId.systemDefault()): Long =
        LocalDate.ofEpochDay(startEpochDay + dayAge)
            .atTime(LocalTime.of(hour, minute))
            .atZone(zone).toInstant().toEpochMilli()

    /** Age of the batch in days today (day of arrival / hatching = day 0). */
    fun ageInDays(startEpochDay: Long, now: Long, zone: ZoneId = ZoneId.systemDefault()): Long {
        val today = Instant.ofEpochMilli(now).atZone(zone).toLocalDate()
        return ChronoUnit.DAYS.between(LocalDate.ofEpochDay(startEpochDay), today)
    }

    fun title(step: VaccineStep): String = "💉 ${step.name}"

    fun message(batchName: String, step: VaccineStep): String = buildString {
        append(batchName).append(" • عمر ").append(step.dayAge).append(" يوم")
        if (step.method.isNotBlank()) append(" • ").append(step.method)
    }
}

object Birthdays {
    /** Next time (strictly after [now]) a birthday on [month]/[day] rings at [hour]:[minute]. 29 Feb → 28 Feb. */
    fun nextOccurrence(
        month: Int,
        day: Int,
        hour: Int,
        minute: Int,
        now: Long,
        zone: ZoneId = ZoneId.systemDefault(),
    ): Long {
        val today = Instant.ofEpochMilli(now).atZone(zone).toLocalDate()
        var year = today.year
        while (true) {
            val date = safeDate(year, month, day)
            val at = date.atTime(hour, minute).atZone(zone).toInstant().toEpochMilli()
            if (at > now) return at
            year++
        }
    }

    fun safeDate(year: Int, month: Int, day: Int): LocalDate {
        val first = LocalDate.of(year, month, 1)
        return first.withDayOfMonth(day.coerceAtMost(first.lengthOfMonth()))
    }

    /** Age the person turns on the birthday at [at], or null if the birth year is unknown. */
    fun ageOn(birthYear: Int?, at: Long, zone: ZoneId = ZoneId.systemDefault()): Int? {
        if (birthYear == null) return null
        val year = Instant.ofEpochMilli(at).atZone(zone).year
        return (year - birthYear).takeIf { it in 0..150 }
    }

    /** Whole days from today until [at]. */
    fun daysUntil(at: Long, now: Long, zone: ZoneId = ZoneId.systemDefault()): Long {
        val today = Instant.ofEpochMilli(now).atZone(zone).toLocalDate()
        val day = Instant.ofEpochMilli(at).atZone(zone).toLocalDate()
        return ChronoUnit.DAYS.between(today, day)
    }
}
