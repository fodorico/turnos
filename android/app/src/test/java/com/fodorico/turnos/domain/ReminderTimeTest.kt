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
