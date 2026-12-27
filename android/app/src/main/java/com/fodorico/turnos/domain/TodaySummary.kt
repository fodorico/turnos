package com.fodorico.turnos.domain

import java.time.Instant

/** What the home screen widget says about the day: how many bookings are still on and who
 *  comes next. Cancelled, expired and no-show bookings don't count. */
data class TodaySummary(val count: Int, val next: Booking?) {
    companion object {
        fun of(bookings: List<Booking>, now: Instant): TodaySummary {
            val on = bookings.filter { it.status.active || it.status == BookingStatus.COMPLETED }
            val next = on.filter { it.status.active && it.endsAt.isAfter(now) }.minByOrNull { it.startsAt }
            return TodaySummary(on.size, next)
        }
    }
}
