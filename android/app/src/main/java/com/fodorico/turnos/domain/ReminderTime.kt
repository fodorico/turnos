package com.fodorico.turnos.domain

import java.time.Duration
import java.time.Instant

/** When the phone reminds the customer of a booking: two hours before, or, when the booking is
 *  closer than that, nothing (they just booked or already know). */
object ReminderTime {
    val BEFORE: Duration = Duration.ofHours(2)

    fun of(startsAt: Instant, now: Instant): Instant? = startsAt.minus(BEFORE).takeIf { it.isAfter(now) }
}
