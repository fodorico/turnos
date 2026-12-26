package com.fodorico.turnos.domain

import java.time.Instant
import java.time.LocalTime
import java.time.ZoneId

/** A booking's state, as the server names it. */
enum class BookingStatus(val api: String) {
    /** Holds its time until [Booking.holdExpiresAt], waiting for the deposit. */
    PENDING_DEPOSIT("pending_deposit"),
    CONFIRMED("confirmed"),
    CANCELLED("cancelled"),

    /** The deposit didn't come in time and the time was freed. */
    EXPIRED("expired"),
    COMPLETED("completed"),
    NO_SHOW("no_show"),
    ;

    val active: Boolean get() = this == PENDING_DEPOSIT || this == CONFIRMED

    companion object {
        fun from(api: String): BookingStatus = entries.first { it.api == api }
    }
}

enum class DepositKind(val api: String) {
    NONE("none"),

    /** [Service.depositValue] is an amount in minor units, never more than the price. */
    FIXED("fixed"),

    /** [Service.depositValue] is a percentage of the price, 1 to 100. */
    PERCENT("percent"),
    ;

    companion object {
        fun from(api: String): DepositKind = entries.first { it.api == api }
    }
}

enum class CancelledBy(val api: String) {
    CUSTOMER("customer"),
    BUSINESS("business"),
    ;

    companion object {
        fun from(api: String?): CancelledBy? = entries.firstOrNull { it.api == api }
    }
}

/** Anyone who takes bookings; customers find it by [slug]. */
data class Business(
    val id: Int,
    val name: String,
    val slug: String,
    val timezone: ZoneId,
    val currency: String,
    val slotStepMinutes: Int = 15,
    val minNoticeMinutes: Int = 60,
    val maxDaysAhead: Int = 60,
    val depositHoldMinutes: Int = 30,
    val cancelUntilHours: Int = 24,
)

/** One range of a resource's weekly hours in the business's local time; Monday is 0. */
data class HoursRange(val weekday: Int, val starts: LocalTime, val ends: LocalTime) {
    init {
        require(weekday in 0..6) { "weekday $weekday" }
        require(starts < ends) { "$starts is not before $ends" }
    }
}

/** What a booking takes up: a professional, a court, a room. [kind] is the business's own word. */
data class Resource(
    val id: Int,
    val name: String,
    val kind: String,
    val active: Boolean = true,
    val hours: List<HoursRange> = emptyList(),
)

data class Service(
    val id: Int,
    val name: String,
    val description: String,
    val durationMinutes: Int,
    val priceMinor: Long,
    val depositKind: DepositKind,
    val depositValue: Long,
    val active: Boolean,
    val resourceIds: List<Int>,
) {
    /** The deposit this service asks for, in minor units; the same rounding as the server. */
    val depositMinor: Long
        get() = Deposits.of(priceMinor, depositKind, depositValue)
}

data class Customer(val id: Int, val fullName: String, val phone: String, val email: String?)

/** Who books, as typed on the form. */
data class CustomerInput(val fullName: String, val phone: String, val email: String? = null)

/** A booking as the business sees it in its agenda. */
data class Booking(
    val id: Int,
    val status: BookingStatus,
    val serviceId: Int,
    val serviceName: String,
    val resourceId: Int,
    val resourceName: String,
    val customer: Customer,
    val startsAt: Instant,
    val endsAt: Instant,
    val priceMinor: Long,
    val depositMinor: Long,
    val currency: String,
    val depositPaid: Boolean,
    val refundDue: Boolean,
    val holdExpiresAt: Instant?,
    val note: String,
    val cancelledBy: CancelledBy?,
    val online: Boolean,
)

/** A free start time and who is free then. */
data class Slot(val startsAt: Instant, val endsAt: Instant, val resourceIds: List<Int>)

data class PublicResource(val id: Int, val name: String, val kind: String)

data class PublicService(
    val id: Int,
    val name: String,
    val description: String,
    val durationMinutes: Int,
    val priceMinor: Long,
    val depositMinor: Long,
    val resources: List<PublicResource>,
)

/** A business's booking page. */
data class PublicBusiness(
    val name: String,
    val slug: String,
    val timezone: ZoneId,
    val currency: String,
    val maxDaysAhead: Int,
    val cancelUntilHours: Int,
    val services: List<PublicService>,
)

/** A booking as its customer sees it with their private link. */
data class MyBooking(
    val businessName: String,
    val businessSlug: String,
    val serviceId: Int,
    val serviceName: String,
    val resourceId: Int,
    val resourceName: String,
    val customerName: String,
    val status: BookingStatus,
    val startsAt: Instant,
    val endsAt: Instant,
    val priceMinor: Long,
    val depositMinor: Long,
    val currency: String,
    val depositPaid: Boolean,
    val refundDue: Boolean,
    val holdExpiresAt: Instant?,
    val checkoutUrl: String?,
    val canChange: Boolean,
    val changeUntil: Instant,
)

/** A new booking: [token] is the customer's private key to it, shown only once. */
data class NewBooking(val token: String, val booking: MyBooking)

/** The simulated checkout's details, when the server charges nothing. */
data class MockPayment(
    val reference: String,
    val businessName: String,
    val serviceName: String,
    val amountMinor: Long,
    val currency: String,
    val status: String,
)

/** A new service, or the whole of an edited one. */
data class ServiceInput(
    val name: String,
    val description: String,
    val durationMinutes: Int,
    val priceMinor: Long,
    val depositKind: DepositKind,
    val depositValue: Long,
    val resourceIds: List<Int>,
    val active: Boolean = true,
)

/** A panel account. */
data class Account(val token: String, val email: String, val fullName: String)
