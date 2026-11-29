package com.dragon.reminder.domain

import java.time.Instant
import java.time.ZoneId

object Recurrence {
    /**
     * Next occurrence strictly after [now] for a repeating reminder whose last
     * scheduled time was [triggerAt]. Returns null when the reminder does not repeat.
     */
    fun next(
        triggerAt: Long,
        mode: RepeatMode,
        now: Long,
        zone: ZoneId = ZoneId.systemDefault(),
    ): Long? {
        if (mode == RepeatMode.NONE) return null
        val base = Instant.ofEpochMilli(triggerAt).atZone(zone)
        var n = 1L
        while (n < 100_000L) {
            val candidate = when (mode) {
                RepeatMode.DAILY -> base.plusDays(n)
                RepeatMode.WEEKLY -> base.plusWeeks(n)
                RepeatMode.MONTHLY -> base.plusMonths(n)
                RepeatMode.YEARLY -> base.plusYears(n)
                RepeatMode.NONE -> return null
            }.toInstant().toEpochMilli()
            if (candidate > now) return candidate
            n++
        }
        return null
    }
}
