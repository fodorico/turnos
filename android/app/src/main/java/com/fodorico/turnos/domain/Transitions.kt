package com.fodorico.turnos.domain

/** Where a booking can go from each status in the panel; the server enforces the same. */
object Transitions {
    private val allowed: Map<BookingStatus, List<BookingStatus>> = mapOf(
        // Accepting confirms it, or asks the deposit when the service has one.
        BookingStatus.PENDING_APPROVAL to listOf(BookingStatus.CONFIRMED, BookingStatus.CANCELLED),
        BookingStatus.PENDING_DEPOSIT to listOf(BookingStatus.CONFIRMED, BookingStatus.CANCELLED),
        BookingStatus.CONFIRMED to listOf(BookingStatus.COMPLETED, BookingStatus.NO_SHOW, BookingStatus.CANCELLED),
        BookingStatus.COMPLETED to listOf(BookingStatus.NO_SHOW),
        BookingStatus.NO_SHOW to listOf(BookingStatus.COMPLETED),
        BookingStatus.CANCELLED to emptyList(),
        BookingStatus.EXPIRED to emptyList(),
    )

    fun from(status: BookingStatus): List<BookingStatus> = allowed.getValue(status)

    fun can(from: BookingStatus, to: BookingStatus): Boolean = to in from(from)
}
