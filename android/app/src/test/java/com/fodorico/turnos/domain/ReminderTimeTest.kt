package com.fodorico.turnos.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.time.Instant

class ReminderTimeTest {
    private val now = Instant.parse("2027-03-01T12:00:00Z")

    @Test
    fun remindsTwoHoursBefore() {
        assertEquals(Instant.parse("2027-03-02T13:00:00Z"), ReminderTime.of(Instant.parse("2027-03-02T15:00:00Z"), now))
    }

    @Test
    fun noReminderWhenItIsCloserThanThat() {
        assertNull(ReminderTime.of(Instant.parse("2027-03-01T13:30:00Z"), now))
    }
}

class BookingPriceTest {
    private val service = com.fodorico.turnos.domain.PublicService(
        id = 1, name = "Corte", description = "", durationMinutes = 30, priceMinor = 1000000, depositMinor = 0, resources = emptyList(),
        variants = listOf(com.fodorico.turnos.domain.VariantItem("Pelo largo", 15, 300000)),
    )

    @org.junit.Test
    fun theVariantAndTheZoneAddToThePrice() {
        assertEquals(1000000L, BookingPrice.of(service, null, null))
        assertEquals(1300000L, BookingPrice.of(service, 0, null))
        assertEquals(1800000L, BookingPrice.of(service, 0, ZoneItem("Palermo", 500000)))
        assertEquals(800000L, BookingPrice.of(service, null, null, option = 800000))
        assertEquals(45, BookingPrice.minutes(service, 0))
    }

    @org.junit.Test
    fun theReminderHoursAreTheCustomers() {
        val starts = Instant.parse("2027-03-02T15:00:00Z")
        assertEquals(Instant.parse("2027-03-01T15:00:00Z"), ReminderTime.of(starts, Instant.parse("2027-03-01T10:00:00Z"), 24))
    }
}
