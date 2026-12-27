package com.fodorico.turnos.domain

import java.time.Duration
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

/**
 * Which start times a resource can take on a day: the same rules as the server's
 * `app/availability.py`, so the demo on the phone books like a real business does.
 */
object Availability {
    /** When starts may fall: not before [earliest] (now plus the notice) and up to [lastDay]. */
    data class Window(val earliest: Instant, val lastDay: LocalDate)

    /** When customers can book online: from the notice ahead ([serviceNotice]) to the last day
     *  ahead ([serviceDays]), each the service's own when it has one, otherwise the business's. */
    fun window(business: Business, now: Instant, serviceNotice: Int? = null, serviceDays: Int? = null): Window = Window(
        earliest = now.plus(Duration.ofMinutes((serviceNotice ?: business.minNoticeMinutes).toLong())),
        lastDay = now.atZone(business.timezone).toLocalDate().plusDays((serviceDays ?: business.maxDaysAhead).toLong()),
    )

    /** Start times on [day] for a booking of [duration], every [step] from the start of each of
     *  [hours] (that day's ranges), fitting in its range, overlapping nothing [busy] with its
     *  [extra] time after it, and inside [window]. Sorted. */
    fun freeStarts(
        day: LocalDate,
        zone: ZoneId,
        hours: List<HoursRange>,
        busy: List<Pair<Instant, Instant>>,
        duration: Duration,
        step: Duration,
        window: Window,
        extra: Duration = Duration.ZERO,
    ): List<Instant> {
        if (day > window.lastDay) return emptyList()
        val starts = sortedSetOf<Instant>()
        for (range in hours) {
            val start = day.atTime(range.starts).atZone(zone).toInstant()
            val end = day.atTime(range.ends).atZone(zone).toInstant()
            var current = start
            while (!current.plus(duration).isAfter(end)) {
                val currentEnd = current.plus(duration).plus(extra)
                val free = busy.none { (busyStart, busyEnd) -> current < busyEnd && busyStart < currentEnd }
                if (!current.isBefore(window.earliest) && free) starts += current
                current = current.plus(step)
            }
        }
        return starts.toList()
    }

    /** Monday is 0, as on the server. */
    fun weekday(day: LocalDate): Int = day.dayOfWeek.value - 1
}
