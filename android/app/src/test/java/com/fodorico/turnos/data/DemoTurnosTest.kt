package com.fodorico.turnos.data

import com.fodorico.turnos.data.demo.DemoTurnos
import com.fodorico.turnos.domain.BookingStatus
import com.fodorico.turnos.domain.CustomerInput
import com.fodorico.turnos.domain.Links
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Clock
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZoneOffset

/** The demo business books like the server: deposits hold the time, payments confirm it. */
class DemoTurnosTest {
    private val zone = ZoneId.of("America/Argentina/Buenos_Aires")

    /** Monday 1 March 2027, 8:00 in Buenos Aires. */
    private val clock = Clock.fixed(Instant.parse("2027-03-01T11:00:00Z"), ZoneOffset.UTC)
    private val tomorrow = LocalDate.of(2027, 3, 2)
    private val ana = CustomerInput("Ana Gómez", "+54 9 11 5555-0000")

    private fun at(hour: Int, minute: Int = 0): Instant = tomorrow.atTime(hour, minute).atZone(zone).toInstant()

    @Test
    fun aDepositHoldsTheTimeUntilItIsPaid() = runTest {
        val demo = DemoTurnos(clock)
        val corte = demo.business(DemoTurnos.SLUG).services.first { it.name == "Corte" }
        val before = demo.availability(DemoTurnos.SLUG, corte.id, tomorrow, null).first { it.startsAt == at(9) }
        assertEquals(2, before.resourceIds.size)

        val created = demo.book(DemoTurnos.SLUG, corte.id, before.resourceIds.first(), at(9), ana, "")
        assertEquals(BookingStatus.PENDING_DEPOSIT, created.booking.status)
        assertEquals(360_000, created.booking.depositMinor)
        val after = demo.availability(DemoTurnos.SLUG, corte.id, tomorrow, null).first { it.startsAt == at(9) }
        assertEquals(1, after.resourceIds.size)

        val reference = assertNotNull(Links.mockPaymentReference(assertNotNull(created.booking.checkoutUrl)))
        demo.completeMockPayment(reference, approved = true)
        val mine = demo.myBooking(created.token)
        assertEquals(BookingStatus.CONFIRMED, mine.status)
        assertTrue(mine.depositPaid)
    }

    @Test
    fun theBusinessSeesOnlineBookingsInItsAgenda() = runTest {
        val demo = DemoTurnos(clock)
        val barba = demo.services().first { it.name == "Barba" }
        demo.book(DemoTurnos.SLUG, barba.id, null, at(15), ana, "Primera vez")
        val day = demo.bookings(tomorrow)
        assertEquals(1, day.size)
        assertEquals(BookingStatus.CONFIRMED, day.single().status)
        assertEquals("Primera vez", day.single().note)
    }

    @Test
    fun cancellingInTimeMarksThePaidDepositToGiveBack() = runTest {
        val demo = DemoTurnos(clock)
        val corte = demo.services().first { it.name == "Corte" }
        val created = demo.book(DemoTurnos.SLUG, corte.id, null, at(10), ana, "")
        demo.completeMockPayment(Links.mockPaymentReference(created.booking.checkoutUrl!!)!!, approved = true)
        val cancelled = demo.cancel(created.token)
        assertEquals(BookingStatus.CANCELLED, cancelled.status)
        assertTrue(cancelled.refundDue)
        assertFalse(cancelled.canChange)
    }
}

private fun <T> assertNotNull(value: T?): T {
    org.junit.Assert.assertNotNull(value)
    return value!!
}
