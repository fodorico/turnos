package com.fodorico.turnos.domain

import java.time.Duration
import java.time.Instant

/** When the phone reminds the customer of a booking: two hours before, or, when the booking is
 *  closer than that, nothing (they just booked or already know). */
object ReminderTime {
    val BEFORE: Duration = Duration.ofHours(2)

    /** The hours before a booking the customer can choose for the reminder. */
    val CHOICES: List<Int> = listOf(1, 2, 3, 6, 24)

    fun of(startsAt: Instant, now: Instant, hoursBefore: Int = 2): Instant? =
        startsAt.minus(Duration.ofHours(hoursBefore.coerceIn(1, 48).toLong())).takeIf { it.isAfter(now) }
}

/** What the customer sees as the price of a service with the options they picked. */
object BookingPrice {
    /** The service's price with a variant and a zone's surcharge; [option] replaces it when chosen. */
    fun of(service: PublicService, variant: Int?, zone: ZoneItem?, option: Long? = null): Long {
        val base = option ?: service.priceMinor
        val extra = variant?.let { service.variants.getOrNull(it)?.priceMinor } ?: 0
        return base + extra + (zone?.surchargeMinor ?: 0)
    }

    fun minutes(service: PublicService, variant: Int?): Int =
        service.durationMinutes + (variant?.let { service.variants.getOrNull(it)?.minutes } ?: 0)

    /** Booking [earlyDays] days or more ahead gets the early discount. */
    fun early(business: PublicBusiness, today: java.time.LocalDate, day: java.time.LocalDate): Int =
        if (business.earlyPercent > 0 && business.earlyDays > 0 && !day.isBefore(today.plusDays(business.earlyDays.toLong()))) business.earlyPercent else 0
}
