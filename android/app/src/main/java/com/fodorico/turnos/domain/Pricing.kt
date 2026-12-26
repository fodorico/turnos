package com.fodorico.turnos.domain

import java.time.Instant
import java.time.LocalTime
import java.time.ZoneId

/** Something a customer can add to a service when booking: more price and maybe more time. */
data class Extra(
    val id: Int,
    val name: String,
    val priceMinor: Long,
    val minutes: Int = 0,
    val active: Boolean = true,
    val serviceId: Int = 0,
)

/** An extra as it was when booked. */
data class BookedExtra(val name: String, val priceMinor: Long, val minutes: Int)

/** A percentage up or down for bookings that start on [weekdays] (Monday is 0) between [starts]
 *  and [ends], local time; only for [serviceId], or every service when null. */
data class PriceRule(
    val id: Int,
    val name: String,
    val serviceId: Int?,
    val weekdays: List<Int>,
    val starts: LocalTime,
    val ends: LocalTime,
    val percent: Int,
    val active: Boolean = true,
)

data class PriceRuleInput(
    val name: String,
    val serviceId: Int?,
    val weekdays: List<Int>,
    val starts: LocalTime,
    val ends: LocalTime,
    val percent: Int,
)

object Pricing {
    /** What [rule] changes on [priceMinor], rounded half away from zero as the server does. */
    fun adjustment(priceMinor: Long, percent: Int?): Long {
        if (percent == null) return 0
        val change = priceMinor * percent
        val rounded = (kotlin.math.abs(change) + 50) / 100
        return if (change >= 0) rounded else -rounded
    }

    /** The rule for a booking of [serviceId] starting at [at]: the service's own rules first,
     *  then the business's; between two of the same kind, the older one. */
    fun ruleAt(rules: List<PriceRule>, serviceId: Int, zone: ZoneId, at: Instant): PriceRule? {
        val local = at.atZone(zone)
        val weekday = local.dayOfWeek.value - 1
        val clock = local.toLocalTime()
        return rules
            .filter { it.active && (it.serviceId == serviceId || it.serviceId == null) }
            .sortedWith(compareBy<PriceRule> { it.serviceId == null }.thenBy { it.id })
            .firstOrNull { weekday in it.weekdays && !clock.isBefore(it.starts) && clock.isBefore(it.ends) }
    }

    fun validate(input: PriceRuleInput): String? = when {
        input.name.isBlank() -> "invalid_name"
        input.weekdays.isEmpty() || input.weekdays.any { it !in 0..6 } -> "invalid_weekdays"
        !input.starts.isBefore(input.ends) -> "invalid_range"
        input.percent == 0 || input.percent !in -90..200 -> "invalid_percent"
        else -> null
    }
}
