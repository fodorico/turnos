package com.fodorico.turnos.data

import com.fodorico.turnos.data.TurnosException
import com.fodorico.turnos.data.demo.DemoTurnos
import com.fodorico.turnos.domain.ReviewSort
import com.fodorico.turnos.domain.PackageInput
import com.fodorico.turnos.domain.CouponKind
import com.fodorico.turnos.domain.QueueTool
import com.fodorico.turnos.domain.QueueAction
import com.fodorico.turnos.domain.NoShowsBy
import com.fodorico.turnos.domain.CounterMethod
import com.fodorico.turnos.domain.QuoteLine
import com.fodorico.turnos.domain.PriceQuoteInput
import com.fodorico.turnos.domain.MembershipAction
import com.fodorico.turnos.domain.PlanInput
import com.fodorico.turnos.domain.ResourcePrice
import com.fodorico.turnos.domain.BookingCodes
import com.fodorico.turnos.domain.BookingStatus
import com.fodorico.turnos.domain.BusyHour
import com.fodorico.turnos.domain.CustomerInput
import com.fodorico.turnos.domain.CustomerUpdate
import com.fodorico.turnos.domain.Links
import com.fodorico.turnos.domain.MessageStatus
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Clock
import java.time.Instant
import java.time.YearMonth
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
    fun eachServiceSaysItsFirstFreeTime() = runTest {
        val demo = DemoTurnos(clock)
        val page = demo.business(DemoTurnos.SLUG)
        val soonest = demo.soonest(DemoTurnos.SLUG)
        val corte = page.services.first { it.name == "Corte" }
        val today = LocalDate.of(2027, 3, 1)
        assertEquals(demo.availability(DemoTurnos.SLUG, corte.id, today, null).first().startsAt, soonest.getValue(corte.id))
    }

    @Test
    fun eachDaySaysHowManyTimesAreFree() = runTest {
        val demo = DemoTurnos(clock)
        val corte = demo.business(DemoTurnos.SLUG).services.first { it.name == "Corte" }
        val days = demo.freeDays(DemoTurnos.SLUG, corte.id, tomorrow, 3, null)
        assertEquals(listOf(tomorrow, tomorrow.plusDays(1), tomorrow.plusDays(2)), days.keys.toList())
        assertEquals(demo.availability(DemoTurnos.SLUG, corte.id, tomorrow, null).size, days.getValue(tomorrow))
    }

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

/** The business's rules in the demo: approval, closures, time off and extra time. */
class DemoRulesTest {
    private val zone = ZoneId.of("America/Argentina/Buenos_Aires")
    private val clock = Clock.fixed(Instant.parse("2027-03-01T11:00:00Z"), ZoneOffset.UTC)
    private val tomorrow = LocalDate.of(2027, 3, 2)
    private val ana = CustomerInput("Ana Gómez", "+54 9 11 5555-0000")

    private fun at(hour: Int, minute: Int = 0): Instant = tomorrow.atTime(hour, minute).atZone(zone).toInstant()

    @Test
    fun withApprovalABookingWaitsAndThenAsksTheDeposit() = runTest {
        val demo = DemoTurnos(clock)
        val business = demo.business()
        demo.updateBusiness(
            com.fodorico.turnos.domain.BusinessSettings(
                business.name, business.profile, true, business.slotStepMinutes, business.minNoticeMinutes,
                business.maxDaysAhead, business.depositHoldMinutes, business.cancelUntilHours,
            ),
        )
        val corte = demo.services().first { it.name == "Corte" }
        val created = demo.book(DemoTurnos.SLUG, corte.id, null, at(9), ana, "")
        assertEquals(BookingStatus.PENDING_APPROVAL, created.booking.status)
        val booking = demo.bookings(tomorrow).single()
        assertEquals(BookingStatus.PENDING_DEPOSIT, demo.setStatus(booking.id, BookingStatus.CONFIRMED).status)
        assertNotNull(demo.myBooking(created.token).checkoutUrl)
    }

    @Test
    fun aClosureLeavesNoTimesAndTimeOffOnlyItsResource() = runTest {
        val demo = DemoTurnos(clock)
        val corte = demo.services().first { it.name == "Corte" }
        val rosa = demo.resources().first { it.name == "Rosa" }
        demo.addTimeOff(rosa.id, at(0), at(23, 59), "Médico")
        val slot = demo.availability(DemoTurnos.SLUG, corte.id, tomorrow, null).first { it.startsAt == at(9) }
        assertEquals(1, slot.resourceIds.size)
        demo.addClosure(at(0), at(23, 59), "Feriado")
        assertTrue(demo.availability(DemoTurnos.SLUG, corte.id, tomorrow, null).isEmpty())
    }

    @Test
    fun extraTimeBlocksTheNextStart() = runTest {
        val demo = DemoTurnos(clock)
        val barba = demo.services().first { it.name == "Barba" }
        demo.updateService(
            barba.id,
            com.fodorico.turnos.domain.ServiceInput(
                barba.name, barba.description, barba.durationMinutes, barba.priceMinor, barba.depositKind,
                barba.depositValue, barba.resourceIds, bufferMinutes = 10,
            ),
        )
        demo.book(DemoTurnos.SLUG, barba.id, null, at(9), ana, "")
        val starts = demo.availability(DemoTurnos.SLUG, barba.id, tomorrow, null).map { it.startsAt }
        assertFalse(at(9, 15) in starts)
        assertTrue(at(9, 30) in starts)
    }
}

/** The customer file and the questions of a service, as the server keeps them. */
class DemoCustomersTest {
    private val zone = ZoneId.of("America/Argentina/Buenos_Aires")
    private val clock = Clock.fixed(Instant.parse("2027-03-01T11:00:00Z"), ZoneOffset.UTC)
    private val tomorrow = LocalDate.of(2027, 3, 2)
    private val ana = CustomerInput("Ana Gómez", "+54 9 11 5555-0000")

    private fun at(hour: Int, minute: Int = 0): Instant = tomorrow.atTime(hour, minute).atZone(zone).toInstant()

    @Test
    fun aTrustedCustomerBooksWithoutDepositAndABlockedOneCant() = runTest {
        val demo = DemoTurnos(clock)
        val corte = demo.services().first { it.name == "Corte" }
        assertEquals(BookingStatus.PENDING_DEPOSIT, demo.book(DemoTurnos.SLUG, corte.id, null, at(9), ana, "").booking.status)
        val card = demo.customers(search = "5555-0000".filter { it.isDigit() }).single()
        assertEquals(1, card.bookings)

        demo.updateCustomer(card.id, CustomerUpdate(trusted = true, notes = "Paga siempre", tags = listOf("VIP")))
        val trusted = demo.book(DemoTurnos.SLUG, corte.id, null, at(10), ana, "")
        assertEquals(BookingStatus.CONFIRMED, trusted.booking.status)
        assertEquals(0, trusted.booking.depositMinor)
        assertEquals(listOf("VIP"), demo.bookings(tomorrow).first().customer.tags)
        assertEquals(card.id, demo.customers(tag = "VIP").single().id)

        demo.updateCustomer(card.id, CustomerUpdate(blocked = true))
        val refused = runCatching { demo.book(DemoTurnos.SLUG, corte.id, null, at(11), ana, "") }.exceptionOrNull()
        assertEquals("customer_blocked", (refused as TurnosException).code)
        assertEquals(2, demo.customer(card.id).history.size)
        assertEquals("Paga siempre", demo.customer(card.id).notes)
    }

    @Test
    fun theCardCountsVisitsAndSpend() = runTest {
        val demo = DemoTurnos(clock)
        val barba = demo.services().first { it.name == "Barba" }
        demo.book(DemoTurnos.SLUG, barba.id, null, at(15), ana, "")
        demo.book(DemoTurnos.SLUG, barba.id, null, at(16), ana, "")
        val (first, second) = demo.bookings(tomorrow)
        demo.setStatus(first.id, BookingStatus.COMPLETED)
        demo.setStatus(second.id, BookingStatus.NO_SHOW)
        val card = demo.customer(first.customer.id)
        assertEquals(1, card.completed)
        assertEquals(1, card.noShows)
        assertEquals(600_000, card.spentMinor)
        assertEquals(first.startsAt, card.lastVisit)
    }

    @Test
    fun aRequiredQuestionMustBeAnswered() = runTest {
        val demo = DemoTurnos(clock)
        val color = demo.business(DemoTurnos.SLUG).services.first { it.name == "Color" }
        assertEquals(listOf(true, false), color.questions.map { it.required })
        val missing = runCatching { demo.book(DemoTurnos.SLUG, color.id, null, at(9), ana, "") }.exceptionOrNull()
        assertEquals("missing_answer", (missing as TurnosException).code)
        demo.book(DemoTurnos.SLUG, color.id, null, at(9), ana, "", answers = listOf("Ninguna"))
        val answers = demo.bookings(tomorrow).single().answers
        assertEquals(listOf("Ninguna", ""), answers.map { it.answer })
        assertEquals("¿Tenés alguna alergia?", answers.first().question)
    }
}

/** The outbox, reminders, attendance and the waitlist, as the server keeps them. */
class DemoMessagesTest {
    private val zone = ZoneId.of("America/Argentina/Buenos_Aires")
    private val clock = Clock.fixed(Instant.parse("2027-03-01T11:00:00Z"), ZoneOffset.UTC)
    private val day = LocalDate.of(2027, 3, 3)
    private val ana = CustomerInput("Ana Gómez", "+54 9 11 5555-0000")
    private val bruno = CustomerInput("Bruno Díaz", "1155550002")

    private fun at(hour: Int, minute: Int = 0): Instant = day.atTime(hour, minute).atZone(zone).toInstant()

    @Test
    fun aBookingSendsItsMessageAndSchedulesAReminder() = runTest {
        val demo = DemoTurnos(clock)
        val barba = demo.services().first { it.name == "Barba" }
        val created = demo.book(DemoTurnos.SLUG, barba.id, null, at(15), ana, "")
        val mine = demo.messages().filter { it.customerName == "Ana Gómez" && it.body.contains("Barba") }
        assertEquals(setOf("booked", "reminder"), mine.map { it.kind }.toSet())
        assertTrue(mine.first { it.kind == "booked" }.body.contains(created.token))
        assertEquals(MessageStatus.SCHEDULED, mine.first { it.kind == "reminder" }.status)

        demo.move(created.token, at(16), null)
        val reminders = demo.messages().filter { it.kind == "reminder" && it.body.contains("Barba") && it.customerName == "Ana Gómez" }
        assertEquals(setOf(MessageStatus.SCHEDULED, MessageStatus.CANCELLED), reminders.map { it.status }.toSet())
        demo.cancel(created.token)
        assertTrue(demo.messages().any { it.kind == "cancelled" && it.body.contains("cancelaste") })
    }

    @Test
    fun theCustomerConfirmsTheyAreComing() = runTest {
        val demo = DemoTurnos(clock)
        val barba = demo.services().first { it.name == "Barba" }
        val created = demo.book(DemoTurnos.SLUG, barba.id, null, at(15), ana, "")
        assertNotNull(demo.confirmAttendance(created.token).attendanceConfirmedAt)
        assertNotNull(demo.bookings(day).single().attendanceConfirmedAt)
    }

    @Test
    fun theWaitlistHearsOnceWhenATimeFreesUp() = runTest {
        val demo = DemoTurnos(clock)
        val barba = demo.services().first { it.name == "Barba" }
        val first = demo.book(DemoTurnos.SLUG, barba.id, null, at(15), ana, "")
        demo.joinWaitlist(DemoTurnos.SLUG, barba.id, day, bruno)
        assertEquals("Bruno Díaz", demo.waitlist().single().customerName)
        demo.cancel(first.token)
        assertEquals(1, demo.messages().count { it.kind == "waitlist" })
        assertNotNull(demo.waitlist().single().notifiedAt)
        val second = demo.book(DemoTurnos.SLUG, barba.id, null, at(16), ana, "")
        demo.cancel(second.token)
        assertEquals(1, demo.messages().count { it.kind == "waitlist" })
        demo.deleteWaitlistEntry(demo.waitlist().single().id)
        assertTrue(demo.waitlist().isEmpty())
    }
}

/** Reviews, the report, the team and the calendar link in the demo. */
class DemoInsightsTest {
    private val zone = ZoneId.of("America/Argentina/Buenos_Aires")
    private val clock = Clock.fixed(Instant.parse("2027-03-01T11:00:00Z"), ZoneOffset.UTC)
    private val today = LocalDate.of(2027, 3, 1)

    @Test
    fun aCompletedBookingCanBeReviewedOnceAndHidden() = runTest {
        val demo = DemoTurnos(clock)
        val barba = demo.services().first { it.name == "Barba" }
        val day = LocalDate.of(2027, 3, 3)
        val start = demo.availability(DemoTurnos.SLUG, barba.id, day, null).first().startsAt
        val created = demo.book(DemoTurnos.SLUG, barba.id, null, start, CustomerInput("Dora Paz", "1155550009"), "")
        val early = runCatching { demo.review(created.token, 5, "") }.exceptionOrNull()
        assertEquals("not_completed", (early as TurnosException).code)
        demo.setStatus(demo.bookings(day).single().id, BookingStatus.COMPLETED)
        assertTrue(demo.messages().any { it.kind == "review_request" })
        assertEquals(4, demo.review(created.token, 4, "Muy bien").reviewRating)
        val again = runCatching { demo.review(created.token, 1, "") }.exceptionOrNull()
        assertEquals("already_reviewed", (again as TurnosException).code)
        val page = demo.business(DemoTurnos.SLUG)
        assertEquals(4.0, page.ratingAverage!!, 0.0)
        assertEquals("Dora", page.reviews.single().firstName)
        val id = demo.reviews().single().id
        val answered = demo.replyToReview(id, "  ¡Gracias, Dora!  ").single()
        assertEquals("¡Gracias, Dora!", answered.reply)
        assertTrue(answered.repliedAt != null)
        assertEquals("¡Gracias, Dora!", demo.business(DemoTurnos.SLUG).reviews.single().reply)
        assertEquals("", demo.replyToReview(id, "").single().reply)
        demo.setReviewHidden(demo.reviews().single().id, true)
        assertEquals(0, demo.business(DemoTurnos.SLUG).ratingCount)
    }

    @Test
    fun theReportCountsTodaysAgenda() = runTest {
        val demo = DemoTurnos(clock)
        val day = demo.bookings(today)
        demo.setStatus(day[0].id, BookingStatus.COMPLETED)
        demo.setStatus(day[1].id, BookingStatus.NO_SHOW)
        val report = demo.report(today, today)
        assertEquals(3, report.bookings)
        assertEquals(1, report.completed)
        assertEquals(0.5, report.noShowRate!!, 0.0)
        assertEquals(day[0].priceMinor, report.revenueMinor)
        // Two people working 9 to 13 and 15 to 19 on a Monday: 960 minutes.
        assertEquals(960, report.resources.sumOf { it.workingMinutes })
        assertTrue(report.occupancy!! > 0)
    }

    @Test
    fun theOwnerAddsStaffAndChangesTheCalendarLink() = runTest {
        val demo = DemoTurnos(clock)
        val julian = demo.addStaff("Julian@Example.com", "Julián", "correct horse battery")
        assertEquals("julian@example.com", julian.email)
        assertEquals(409, (runCatching { demo.addStaff("julian@example.com", "Otro", "correct horse battery") }.exceptionOrNull() as TurnosException).status)
        assertFalse(demo.setStaffActive(julian.id, false).active)
        val owner = demo.staff().first { it.owner }
        assertEquals(409, (runCatching { demo.setStaffActive(owner.id, false) }.exceptionOrNull() as TurnosException).status)
        val first = demo.calendarUrl()
        assertTrue(demo.rotateCalendar() != first)
    }
}

/** Weekly series ("turno fijo") in the demo, as the server books them. */
class DemoSeriesTest {
    private val zone = ZoneId.of("America/Argentina/Buenos_Aires")
    private val clock = Clock.fixed(Instant.parse("2027-03-01T11:00:00Z"), ZoneOffset.UTC)

    @Test
    fun aSeriesSkipsTakenTimesAndCancelsFromOneOn() = runTest {
        val demo = DemoTurnos(clock)
        val barba = demo.services().first { it.name == "Barba" }
        val julian = demo.resources().first { it.name == "Julián" }
        val tuesday = LocalDate.of(2027, 3, 2)
        // Someone already has the third Tuesday at 15:00.
        val third = tuesday.plusWeeks(2).atTime(15, 0).atZone(zone).toInstant()
        demo.book(barba.id, julian.id, third, CustomerInput("Otra", "1155550001"), "")
        val series = demo.bookWeekly(barba.id, julian.id, tuesday.atTime(15, 0).atZone(zone).toInstant(), CustomerInput("Bruno", "1155550002"), "", count = 4)
        assertEquals(3, series.created.size)
        assertEquals(listOf(third), series.skipped)
        assertTrue(series.created.all { it.startsAt.atZone(zone).hour == 15 && it.seriesId == series.seriesId })
        assertEquals(1, demo.messages().count { it.kind == "booked" && it.customerName == "Bruno" })
        assertEquals(2, demo.cancelSeries(series.created[1].id))
        assertEquals(BookingStatus.CONFIRMED, demo.bookings(tuesday).first { it.seriesId != null }.status)
    }
}

/** Coupons, packages and gift cards in the demo, with the server's rules. */
class DemoSalesTest {
    private val zone = ZoneId.of("America/Argentina/Buenos_Aires")
    private val clock = Clock.fixed(Instant.parse("2027-03-01T11:00:00Z"), ZoneOffset.UTC)
    private val day = LocalDate.of(2027, 3, 3)
    private val ana = CustomerInput("Ana Gómez", "+54 9 11 5555-0000")

    private fun at(hour: Int): Instant = day.atTime(hour, 0).atZone(zone).toInstant()

    @Test
    fun aCouponLowersThePriceAndItsUseComesBackOnCancel() = runTest {
        val demo = DemoTurnos(clock)
        val corte = demo.services().first { it.name == "Corte" }
        val quote = demo.quote(DemoTurnos.SLUG, corte.id, "bienvenida10", "")
        assertEquals(1_080_000, quote.priceMinor)
        assertEquals(120_000, quote.discountMinor)
        assertEquals(324_000, quote.toPayMinor)
        val booked = demo.book(DemoTurnos.SLUG, corte.id, null, at(9), ana, "", codes = BookingCodes(coupon = "Bienvenida10"))
        assertEquals(324_000, booked.booking.depositMinor)
        assertEquals(120_000, booked.booking.discountMinor)
        assertEquals(1, demo.coupons().first { it.code == "BIENVENIDA10" }.uses)
        demo.cancel(booked.token)
        assertEquals(0, demo.coupons().first { it.code == "BIENVENIDA10" }.uses)
        val wrong = runCatching { demo.quote(DemoTurnos.SLUG, corte.id, "NOEXISTE", "") }.exceptionOrNull() as TurnosException
        assertEquals("invalid_coupon", wrong.code)
    }

    @Test
    fun aPackageSessionBooksWithoutADeposit() = runTest {
        val demo = DemoTurnos(clock)
        val corte = demo.services().first { it.name == "Corte" }
        demo.book(DemoTurnos.SLUG, corte.id, null, at(9), ana, "")
        val customer = demo.customers("Ana Gómez").first { it.phone.filter(Char::isDigit).endsWith("0000") }
        val none = runCatching { demo.book(DemoTurnos.SLUG, corte.id, null, at(10), ana, "", codes = BookingCodes(usePackage = true)) }
        assertEquals("no_package", (none.exceptionOrNull() as TurnosException).code)
        val pack = demo.packages().first { it.name == "4 cortes" }
        assertEquals(4, demo.sellPackage(customer.id, pack.id).sessionsLeft)
        val booked = demo.book(DemoTurnos.SLUG, corte.id, null, at(11), ana, "", codes = BookingCodes(usePackage = true))
        assertEquals(BookingStatus.CONFIRMED, booked.booking.status)
        assertEquals(0, booked.booking.depositMinor)
        assertTrue(booked.booking.paidWithPackage)
        assertEquals(3, demo.customerPackages(customer.id).single().sessionsLeft)
        demo.cancel(booked.token)
        assertEquals(4, demo.customerPackages(customer.id).single().sessionsLeft)
    }

    @Test
    fun aGiftCardPaysPartOfTheDeposit() = runTest {
        val demo = DemoTurnos(clock)
        val corte = demo.services().first { it.name == "Corte" }
        val card = demo.createGiftCard(200_000, "Ana", null)
        assertEquals(14, card.code.length)
        val booked = demo.book(DemoTurnos.SLUG, corte.id, null, at(9), ana, "", codes = BookingCodes(giftCard = card.code.lowercase()))
        assertEquals(BookingStatus.PENDING_DEPOSIT, booked.booking.status)
        assertEquals(200_000, booked.booking.giftCardMinor)
        val reference = assertNotNull(Links.mockPaymentReference(assertNotNull(booked.booking.checkoutUrl)))
        assertEquals(160_000, demo.mockPayment(reference).amountMinor)
        assertEquals(0, demo.giftCards().single().balanceMinor)
        val empty = runCatching { demo.quote(DemoTurnos.SLUG, corte.id, "", card.code) }.exceptionOrNull() as TurnosException
        assertEquals("invalid_gift_card", empty.code)
        demo.cancel(booked.token)
        assertEquals(200_000, demo.giftCards().single().balanceMinor)
        assertFalse(demo.myBooking(booked.token).refundDue)
    }
}

/** Group classes in the demo: seats shared at one time, as the server counts them. */
class DemoClassesTest {
    private val zone = ZoneId.of("America/Argentina/Buenos_Aires")
    private val clock = Clock.fixed(Instant.parse("2027-03-01T11:00:00Z"), ZoneOffset.UTC)
    private val day = LocalDate.of(2027, 3, 3)

    private fun at(hour: Int, minute: Int = 0): Instant = day.atTime(hour, minute).atZone(zone).toInstant()

    @Test
    fun aClassTakesPeopleUntilItIsFull() = runTest {
        val demo = DemoTurnos(clock)
        val taller = demo.business(DemoTurnos.SLUG).services.first { it.name == "Taller de peinados" }
        assertEquals(6, taller.capacity)
        assertEquals(6, demo.availability(DemoTurnos.SLUG, taller.id, day, null).first { it.startsAt == at(10) }.seatsLeft)
        val four = demo.book(DemoTurnos.SLUG, taller.id, null, at(10), CustomerInput("Ana", "1155550001"), "", seats = 4)
        assertEquals(3_200_000, four.booking.priceMinor)
        assertEquals(800_000, four.booking.depositMinor)
        assertEquals(4, four.booking.seats)
        val slots = demo.availability(DemoTurnos.SLUG, taller.id, day, null)
        assertEquals(2, slots.first { it.startsAt == at(10) }.seatsLeft)
        // Another time of the class can't overlap the one booked.
        assertTrue(slots.none { it.startsAt == at(10, 30) })
        assertTrue(demo.availability(DemoTurnos.SLUG, taller.id, day, null, seats = 3).none { it.startsAt == at(10) })
        demo.book(DemoTurnos.SLUG, taller.id, null, at(10), CustomerInput("Bruno", "1155550002"), "", seats = 2)
        val full = runCatching {
            demo.book(DemoTurnos.SLUG, taller.id, null, at(10), CustomerInput("Carla", "1155550003"), "")
        }.exceptionOrNull() as TurnosException
        assertEquals("slot_unavailable", full.code)
        // Nothing else fits on Rosa while the class is on.
        val corte = demo.services().first { it.name == "Corte" }
        val rosa = demo.resources().first { it.name == "Rosa" }
        assertTrue(demo.availability(DemoTurnos.SLUG, corte.id, day, rosa.id).none { it.startsAt == at(10) })
        demo.cancel(four.token)
        assertEquals(4, demo.availability(DemoTurnos.SLUG, taller.id, day, null).first { it.startsAt == at(10) }.seatsLeft)
    }

    @Test
    fun aOnePersonServiceTakesOneSeat() = runTest {
        val demo = DemoTurnos(clock)
        val barba = demo.services().first { it.name == "Barba" }
        val error = runCatching {
            demo.book(DemoTurnos.SLUG, barba.id, null, at(15), CustomerInput("Ana", "1155550001"), "", seats = 2)
        }.exceptionOrNull() as TurnosException
        assertEquals("one_seat", error.code)
    }

    @Test
    fun thePanelFillsAClass() = runTest {
        val demo = DemoTurnos(clock)
        val taller = demo.services().first { it.name == "Taller de peinados" }
        val rosa = demo.resources().first { it.name == "Rosa" }
        demo.book(taller.id, rosa.id, at(10), CustomerInput("Ana", "1155550001"), "", seats = 5)
        demo.book(taller.id, rosa.id, at(10), CustomerInput("Bruno", "1155550002"), "")
        val full = runCatching { demo.book(taller.id, rosa.id, at(10), CustomerInput("Carla", "1155550003"), "") }
        assertEquals("class_full", (full.exceptionOrNull() as TurnosException).code)
        assertEquals(2, demo.bookings(day).count { it.serviceId == taller.id })
    }
}

/** Loyalty card, inactive customers, campaigns and the CSV export in the demo. */
class DemoCustomersTanda8Test {
    private val zone = ZoneId.of("America/Argentina/Buenos_Aires")
    private val clock = Clock.fixed(Instant.parse("2027-03-01T11:00:00Z"), ZoneOffset.UTC)
    private val today = LocalDate.of(2027, 3, 1)

    private suspend fun visit(demo: DemoTurnos, daysAgo: Long, who: CustomerInput): Int {
        val barba = demo.services().first { it.name == "Barba" }
        val julian = demo.resources().first { it.name == "Julián" }
        val start = today.minusDays(daysAgo).atTime(18, 0).atZone(zone).toInstant()
        val booking = demo.book(barba.id, julian.id, start, who, "")
        demo.setStatus(booking.id, BookingStatus.COMPLETED)
        return booking.customer.id
    }

    @Test
    fun theLoyaltyCardFillsAndTheRewardIsGiven() = runTest {
        val demo = DemoTurnos(clock)
        val dora = CustomerInput("Dora Paz", "1155550009")
        var id = 0
        for (days in listOf(50L, 40, 30, 20, 10)) id = visit(demo, days, dora)
        val card = demo.customer(id)
        assertEquals(5, card.loyaltyStamps)
        assertTrue(card.rewardReady)
        assertEquals(1, demo.messages().count { it.kind == "loyalty" && it.customerName == "Dora Paz" })
        val given = demo.giveReward(id)
        assertEquals(0, given.loyaltyStamps)
        assertFalse(given.rewardReady)
        assertEquals("no_reward", (runCatching { demo.giveReward(id) }.exceptionOrNull() as TurnosException).code)
    }

    @Test
    fun campaignsReachOnlyCustomersWhoAcceptPromotions() = runTest {
        val demo = DemoTurnos(clock)
        visit(demo, 90, CustomerInput("Eva Sol", "1155550011", acceptsMarketing = true))
        visit(demo, 5, CustomerInput("Flor Sosa", "1155550012", acceptsMarketing = true))
        visit(demo, 90, CustomerInput("Gabi Luna", "1155550013"))
        assertEquals(2, demo.campaignAudience(null, null))
        assertEquals(1, demo.campaignAudience(null, 60))
        assertEquals(listOf("Eva Sol", "Gabi Luna"), demo.customers(inactiveDays = 60).map { it.fullName })
        val sent = demo.sendCampaign("Hola {nombre}, te extrañamos: 15% off", null, 60)
        assertEquals(1, sent.recipients)
        val message = demo.messages().single { it.kind == "campaign" }
        assertTrue(message.body.startsWith("Hola Eva, te extrañamos"))
        assertTrue("BAJA" in message.body)
        val none = runCatching { demo.sendCampaign("Promo para VIP", "VIP", null) }.exceptionOrNull() as TurnosException
        assertEquals("no_recipients", none.code)
    }

    @Test
    fun theExportCantRunFormulas() = runTest {
        val demo = DemoTurnos(clock)
        visit(demo, 3, CustomerInput("=HYPERLINK(1)", "1155550014"))
        val csv = demo.exportCustomers()
        assertTrue(csv.startsWith("nombre,telefono"))
        assertTrue("\"'=HYPERLINK(1)\"" in csv || "'=HYPERLINK(1)" in csv)
    }
}

/** Professionals in the demo: an agenda of their own and their commission in the report. */
class DemoProfessionalsTest {
    private val clock = Clock.fixed(Instant.parse("2027-03-01T11:00:00Z"), ZoneOffset.UTC)

    @Test
    fun theOwnerLinksTheirAgendaAndSeesCommissions() = runTest {
        val demo = DemoTurnos(clock)
        assertEquals(null, demo.myResourceId())
        val rosa = demo.resources().first { it.name == "Rosa" }
        val owner = demo.staff().first { it.owner }
        assertEquals(rosa.id, demo.linkStaff(owner.id, rosa.id).resourceId)
        assertEquals(rosa.id, demo.myResourceId())
        assertEquals(40, demo.setResourceCommission(rosa.id, 40).commissionPercent)
        val today = LocalDate.of(2027, 3, 1)
        val ana = demo.bookings(today).first { it.resourceId == rosa.id }
        demo.setStatus(ana.id, BookingStatus.COMPLETED)
        val row = demo.report(today, today).resources.first { it.resourceId == rosa.id }
        assertEquals(ana.priceMinor, row.revenueMinor)
        assertEquals((ana.priceMinor * 40 + 50) / 100, row.commissionMinor)
        assertEquals(422, (runCatching { demo.setResourceCommission(rosa.id, 120) }.exceptionOrNull() as TurnosException).status)
    }
}

/** Extras and price rules in the demo, as the server works them out. */
class DemoPricingTest {
    private val zone = ZoneId.of("America/Argentina/Buenos_Aires")
    private val clock = Clock.fixed(Instant.parse("2027-03-01T11:00:00Z"), ZoneOffset.UTC)
    private val tomorrow = LocalDate.of(2027, 3, 2)
    private fun at(hour: Int, minute: Int = 0): Instant = tomorrow.atTime(hour, minute).atZone(zone).toInstant()

    @Test
    fun extrasAddPriceAndTimeAndRulesChangeThePrice() = runTest {
        val demo = DemoTurnos(clock)
        val corte = demo.business(DemoTurnos.SLUG).services.first { it.name == "Corte" }
        val extra = corte.extras.single()
        assertEquals(15, extra.minutes)
        val plain = demo.availability(DemoTurnos.SLUG, corte.id, tomorrow, null).map { it.startsAt }
        val longer = demo.availability(DemoTurnos.SLUG, corte.id, tomorrow, null, extraIds = listOf(extra.id)).map { it.startsAt }
        assertTrue(at(12, 30) in plain)
        assertFalse(at(12, 30) in longer)
        val quote = demo.quote(DemoTurnos.SLUG, corte.id, "", "", extraIds = listOf(extra.id))
        assertEquals(1_500_000, quote.priceMinor)
        assertEquals(450_000, quote.depositMinor)
        assertEquals(15, quote.extraMinutes)

        val rule = demo.createPriceRule(
            com.fodorico.turnos.domain.PriceRuleInput("Mañanas", null, listOf(1), java.time.LocalTime.of(9, 0), java.time.LocalTime.of(11, 0), -20),
        )
        assertTrue(demo.business(DemoTurnos.SLUG).services.first { it.id == corte.id }.hasPriceRules)
        val nine = demo.availability(DemoTurnos.SLUG, corte.id, tomorrow, null).first { it.startsAt == at(9) }
        assertEquals(960_000L, nine.priceMinor)
        assertEquals("Mañanas", nine.ruleName)
        val booked = demo.book(DemoTurnos.SLUG, corte.id, null, at(9), CustomerInput("Ana Gómez", "1155550000"), "", extraIds = listOf(extra.id)).booking
        assertEquals(1_260_000, booked.priceMinor)
        assertEquals(-240_000, booked.adjustmentMinor)
        assertEquals(at(9, 45), booked.endsAt)
        assertEquals(listOf("Hidratación"), booked.extras.map { it.name })
        demo.setPriceRuleActive(rule.id, false)
        val afternoon = demo.book(corte.id, demo.resources().first().id, at(16), CustomerInput("Bruno Díaz", "1155550002"), "", extraIds = listOf(extra.id))
        assertEquals(1_500_000, afternoon.priceMinor)
        assertEquals(at(16, 45), afternoon.endsAt)
        val taller = demo.services().first { it.isClass }
        assertEquals(422, (runCatching { demo.createExtra(taller.id, "Hora extra", 1, 60) }.exceptionOrNull() as TurnosException).status)
    }
}

/** Paying the whole price online, and the booking's receipt, in the demo. */
class DemoReceiptTest {
    private val zone = ZoneId.of("America/Argentina/Buenos_Aires")
    private val clock = Clock.fixed(Instant.parse("2027-03-01T11:00:00Z"), ZoneOffset.UTC)
    private val tomorrow = LocalDate.of(2027, 3, 2)
    private fun at(hour: Int, minute: Int = 0): Instant = tomorrow.atTime(hour, minute).atZone(zone).toInstant()

    @Test
    fun aCustomerPaysInFullAndTheReceiptAddsUp() = runTest {
        val demo = DemoTurnos(clock)
        val corte = demo.services().first { it.name == "Corte" }
        val ana = CustomerInput("Ana Gómez", "1155550000")
        val refused = runCatching { demo.book(DemoTurnos.SLUG, corte.id, null, at(9), ana, "", payInFull = true) }.exceptionOrNull()
        assertEquals("full_payment_off", (refused as TurnosException).code)
        val business = demo.business()
        demo.updateBusiness(
            com.fodorico.turnos.domain.BusinessSettings(
                business.name, business.profile, business.requiresApproval, business.slotStepMinutes, business.minNoticeMinutes,
                business.maxDaysAhead, business.depositHoldMinutes, business.cancelUntilHours, business.reminderHours,
                business.loyaltyVisits, business.loyaltyReward, allowFullPayment = true,
            ),
        )
        assertTrue(demo.business(DemoTurnos.SLUG).allowFullPayment)
        assertEquals(1_200_000, demo.quote(DemoTurnos.SLUG, corte.id, "", "", payInFull = true).depositMinor)
        val created = demo.book(DemoTurnos.SLUG, corte.id, null, at(9), ana, "", payInFull = true)
        assertTrue(created.booking.paidInFull)
        assertEquals(1_200_000, created.booking.depositMinor)
        val reference = Links.mockPaymentReference(created.booking.checkoutUrl!!)!!
        assertTrue(demo.mockPayment(reference).paidInFull)
        demo.completeMockPayment(reference, approved = true)
        val receipt = demo.receipt(created.token)
        assertEquals(1_200_000, receipt.paidOnlineMinor)
        assertEquals(0, receipt.dueMinor)
        assertEquals(listOf("Corte" to 1_200_000L), receipt.lines.map { it.label to it.amountMinor })
        assertEquals(BookingStatus.CONFIRMED, receipt.status)

        // A deposit leaves the rest to pay at the business, and the panel sees the same receipt.
        val coupon = demo.book(DemoTurnos.SLUG, corte.id, null, at(10), CustomerInput("Bruno Díaz", "1155550002"), "", codes = BookingCodes(coupon = "bienvenida10"))
        demo.completeMockPayment(Links.mockPaymentReference(coupon.booking.checkoutUrl!!)!!, approved = true)
        val withCoupon = demo.receipt(coupon.token)
        assertEquals(listOf("Corte" to 1_200_000L, "Cupón BIENVENIDA10" to -120_000L), withCoupon.lines.map { it.label to it.amountMinor })
        assertEquals(324_000, withCoupon.paidOnlineMinor)
        assertEquals(756_000, withCoupon.dueMinor)
        val booked = demo.bookings(tomorrow).first { it.customer.fullName == "Bruno Díaz" }
        assertEquals(withCoupon.number, demo.receipt(booked.id).number)
    }
}

/** Payments at the business and the day's cash in the demo. */
class DemoCashTest {
    private val zone = ZoneId.of("America/Argentina/Buenos_Aires")
    private val clock = Clock.fixed(Instant.parse("2027-03-01T11:00:00Z"), ZoneOffset.UTC)
    private val today = LocalDate.of(2027, 3, 1)

    @Test
    fun theRestIsPaidHereAndTheDayAddsUp() = runTest {
        val demo = DemoTurnos(clock)
        val ana = demo.bookings(today).first { it.customer.fullName == "Ana Gómez" }
        val due = demo.receipt(ana.id).dueMinor
        assertTrue(due > 0)
        demo.takePayment(ana.id, com.fodorico.turnos.domain.CounterMethod.CASH, due - 100_000, 50_000)
        val transfer = demo.takePayment(ana.id, com.fodorico.turnos.domain.CounterMethod.TRANSFER, 100_000, 0)
        val receipt = demo.receipt(ana.id)
        assertEquals(0, receipt.dueMinor)
        assertEquals(due, receipt.paidHereMinor)
        assertEquals(50_000, receipt.tipsMinor)
        assertEquals(due, demo.bookings(today).first { it.id == ana.id }.counterPaidMinor)
        val cash = demo.cash(today)
        assertEquals(due, cash.counterMinor)
        assertEquals(due + 50_000, cash.totalMinor)
        assertEquals(listOf("cash", "transfer"), cash.methods.map { it.method.api })
        assertEquals(listOf("Rosa"), cash.resources.map { it.name })
        demo.deleteCounterPayment(transfer.id)
        assertEquals(100_000, demo.receipt(ana.id).dueMinor)
        assertEquals(0, demo.cash(today.plusDays(1)).totalMinor)
    }
}

/** Paying what's left after the deposit online, in the demo. */
class DemoRestTest {
    private val zone = ZoneId.of("America/Argentina/Buenos_Aires")
    private val clock = Clock.fixed(Instant.parse("2027-03-01T11:00:00Z"), ZoneOffset.UTC)
    private val tomorrow = LocalDate.of(2027, 3, 2)
    private fun at(hour: Int): Instant = tomorrow.atTime(hour, 0).atZone(zone).toInstant()

    @Test
    fun theRestIsPaidOnlineWhereTheBusinessAllowsIt() = runTest {
        val demo = DemoTurnos(clock)
        val corte = demo.services().first { it.name == "Corte" }
        val created = demo.book(DemoTurnos.SLUG, corte.id, null, at(9), CustomerInput("Ana Gómez", "1155550000"), "")
        demo.completeMockPayment(Links.mockPaymentReference(created.booking.checkoutUrl!!)!!, approved = true)
        val paid = demo.myBooking(created.token)
        assertEquals(840_000, paid.restDueMinor)
        assertFalse(paid.canPayRest)
        assertEquals(409, (runCatching { demo.payRest(created.token) }.exceptionOrNull() as TurnosException).status)
        val b = demo.business()
        demo.updateBusiness(
            com.fodorico.turnos.domain.BusinessSettings(
                b.name, b.profile, b.requiresApproval, b.slotStepMinutes, b.minNoticeMinutes, b.maxDaysAhead,
                b.depositHoldMinutes, b.cancelUntilHours, b.reminderHours, b.loyaltyVisits, b.loyaltyReward, allowFullPayment = true,
            ),
        )
        assertTrue(demo.myBooking(created.token).canPayRest)
        val asked = demo.payRest(created.token)
        val reference = Links.mockPaymentReference(asked.restCheckoutUrl!!)!!
        val checkout = demo.mockPayment(reference)
        assertTrue(checkout.rest)
        assertEquals(840_000, checkout.amountMinor)
        demo.completeMockPayment(reference, approved = true)
        val done = demo.myBooking(created.token)
        assertEquals(0, done.restDueMinor)
        assertFalse(done.canPayRest)
        assertEquals(BookingStatus.CONFIRMED, done.status)
        assertEquals(0, demo.receipt(created.token).dueMinor)
    }
}


/** Customers with too many no-shows pay a deposit or can't book online, in the demo. */
class DemoNoShowRuleTest {
    private val zone = ZoneId.of("America/Argentina/Buenos_Aires")
    private val clock = Clock.fixed(Instant.parse("2027-03-01T11:00:00Z"), ZoneOffset.UTC)
    private val day = LocalDate.of(2027, 3, 3)

    private suspend fun missed(demo: DemoTurnos, serviceId: Int, phone: String) {
        val start = demo.availability(DemoTurnos.SLUG, serviceId, day, null).first().startsAt
        val created = demo.book(DemoTurnos.SLUG, serviceId, null, start, CustomerInput("Dora Paz", phone), "")
        demo.setStatus(demo.bookings(day).first { it.startsAt == created.booking.startsAt && it.customer.phone == phone }.id, BookingStatus.NO_SHOW)
    }

    private suspend fun rule(demo: DemoTurnos, limit: Int, rule: com.fodorico.turnos.domain.NoShowRule) {
        val b = demo.business()
        demo.updateBusiness(
            com.fodorico.turnos.domain.BusinessSettings(
                b.name, b.profile, b.requiresApproval, b.slotStepMinutes, b.minNoticeMinutes, b.maxDaysAhead,
                b.depositHoldMinutes, b.cancelUntilHours, b.reminderHours, b.loyaltyVisits, b.loyaltyReward, b.allowFullPayment,
                noShowLimit = limit, noShowRule = rule,
            ),
        )
    }

    @Test
    fun aDepositIsDueAfterTheLimit() = runTest {
        val demo = DemoTurnos(clock)
        val barba = demo.services().first { it.name == "Barba" }
        rule(demo, 1, com.fodorico.turnos.domain.NoShowRule.DEPOSIT)
        assertEquals(1, demo.business().noShowLimit)
        missed(demo, barba.id, "1155550009")
        val start = demo.availability(DemoTurnos.SLUG, barba.id, day, null).first().startsAt
        val next = demo.book(DemoTurnos.SLUG, barba.id, null, start, CustomerInput("Dora Paz", "1155550009"), "")
        assertEquals(BookingStatus.PENDING_DEPOSIT, next.booking.status)
        val expected = barba.depositFor(barba.priceMinor, 1).takeIf { it > 0 } ?: (barba.priceMinor / 2)
        assertEquals(expected, next.booking.depositMinor)
    }

    @Test
    fun onlineBookingStopsAfterTheLimit() = runTest {
        val demo = DemoTurnos(clock)
        val barba = demo.services().first { it.name == "Barba" }
        rule(demo, 1, com.fodorico.turnos.domain.NoShowRule.BLOCK)
        missed(demo, barba.id, "1155550009")
        val start = demo.availability(DemoTurnos.SLUG, barba.id, day, null).first().startsAt
        val error = runCatching { demo.book(DemoTurnos.SLUG, barba.id, null, start, CustomerInput("Dora Paz", "1155550009"), "") }.exceptionOrNull()
        assertEquals("too_many_no_shows", (error as TurnosException).code)
    }
}


/** Customers who accept promotions are invited back after a visit, in the demo. */
class DemoRebookTest {
    private val clock = Clock.fixed(Instant.parse("2027-03-01T11:00:00Z"), ZoneOffset.UTC)
    private val day = LocalDate.of(2027, 3, 3)

    @Test
    fun aVisitSchedulesAnInvitationThatBookingAgainTakesBack() = runTest {
        val demo = DemoTurnos(clock)
        val barba = demo.services().first { it.name == "Barba" }
        demo.updateService(
            barba.id,
            com.fodorico.turnos.domain.ServiceInput(
                barba.name, barba.description, barba.durationMinutes, barba.priceMinor, barba.depositKind, barba.depositValue,
                barba.resourceIds, barba.active, barba.bufferMinutes, barba.questions, barba.capacity, rebookDays = 21,
            ),
        )
        assertEquals(21, demo.services().first { it.id == barba.id }.rebookDays)
        val start = demo.availability(DemoTurnos.SLUG, barba.id, day, null).first().startsAt
        val created = demo.book(DemoTurnos.SLUG, barba.id, null, start, CustomerInput("Dora Paz", "1155550009", acceptsMarketing = true), "")
        demo.setStatus(demo.bookings(day).first { it.startsAt == created.booking.startsAt && it.customer.fullName == "Dora Paz" }.id, BookingStatus.COMPLETED)
        val invite = demo.messages().single { it.kind == "rebook" }
        assertEquals(com.fodorico.turnos.domain.MessageStatus.SCHEDULED, invite.status)
        assertTrue(invite.body.contains("21 días"))
        val later = demo.availability(DemoTurnos.SLUG, barba.id, day.plusDays(1), null).first().startsAt
        demo.book(DemoTurnos.SLUG, barba.id, null, later, CustomerInput("Dora Paz", "1155550009"), "")
        assertEquals(com.fodorico.turnos.domain.MessageStatus.CANCELLED, demo.messages().single { it.kind == "rebook" }.status)
    }
}


/** A date with its own hours replaces the weekly ones, in the demo. */
class DemoSpecialHoursTest {
    private val zone = ZoneId.of("America/Argentina/Buenos_Aires")
    private val clock = Clock.fixed(Instant.parse("2027-03-01T11:00:00Z"), ZoneOffset.UTC)
    private val day = LocalDate.of(2027, 3, 3)

    @Test
    fun aSpecialDayChangesTheTimesOnOffer() = runTest {
        val demo = DemoTurnos(clock)
        val corte = demo.services().first { it.name == "Corte" }
        val rosa = demo.resources().first { it.name == "Rosa" }
        val weekly = demo.availability(DemoTurnos.SLUG, corte.id, day, rosa.id)
        assertTrue(weekly.isNotEmpty())
        val saved = demo.setSpecialDay(rosa.id, day, listOf(com.fodorico.turnos.domain.SpecialRange(java.time.LocalTime.of(20, 0), java.time.LocalTime.of(22, 0))))
        assertEquals(listOf(day), saved.map { it.day })
        val special = demo.availability(DemoTurnos.SLUG, corte.id, day, rosa.id)
        assertTrue(special.isNotEmpty())
        assertTrue(special.all { it.startsAt.atZone(zone).hour >= 20 })
        assertEquals(emptyList<com.fodorico.turnos.domain.SpecialDay>(), demo.setSpecialDay(rosa.id, day, emptyList()))
        assertEquals(weekly.map { it.startsAt }, demo.availability(DemoTurnos.SLUG, corte.id, day, rosa.id).map { it.startsAt })
    }
}


/** Products sold at the counter count in the day's cash, in the demo. */
class DemoProductsTest {
    private val clock = Clock.fixed(Instant.parse("2027-03-01T11:00:00Z"), ZoneOffset.UTC)

    @Test
    fun salesLowerTheStockAndCountInTheCash() = runTest {
        val demo = DemoTurnos(clock)
        val today = LocalDate.of(2027, 3, 1)
        val before = demo.cash(today).totalMinor
        val shampoo = demo.createProduct("Shampoo", 800_000, 2)
        val sale = demo.sellProduct(shampoo.id, 1, com.fodorico.turnos.domain.CounterMethod.CASH)
        assertEquals(800_000, sale.totalMinor)
        assertEquals(1, demo.products().single().stock)
        val error = runCatching { demo.sellProduct(shampoo.id, 2, com.fodorico.turnos.domain.CounterMethod.CARD) }.exceptionOrNull()
        assertEquals("out_of_stock", (error as TurnosException).code)
        val cash = demo.cash(today)
        assertEquals(800_000, cash.productsMinor)
        assertEquals(before + 800_000, cash.totalMinor)
        demo.undoSale(sale.id)
        assertEquals(2, demo.products().single().stock)
        demo.updateProduct(shampoo.id, active = false)
        val paused = runCatching { demo.sellProduct(shampoo.id, 1, com.fodorico.turnos.domain.CounterMethod.CASH) }.exceptionOrNull()
        assertEquals("product_inactive", (paused as TurnosException).code)
    }
}


/** Expenses lower the day's net and the period's results, in the demo. */
class DemoExpensesTest {
    private val clock = Clock.fixed(Instant.parse("2027-03-01T11:00:00Z"), ZoneOffset.UTC)

    @Test
    fun expensesShowInTheCashAndTheResults() = runTest {
        val demo = DemoTurnos(clock)
        val today = LocalDate.of(2027, 3, 1)
        val cash = com.fodorico.turnos.domain.CounterMethod.CASH
        val shampoo = demo.createProduct("Shampoo", 1_000_000, null)
        demo.sellProduct(shampoo.id, 1, cash)
        val before = demo.results(today, today)
        val rent = demo.addExpense(today, "Alquiler", "", 300_000, cash)
        demo.addExpense(today.minusDays(1), "Insumos", "Tinturas", 200_000, com.fodorico.turnos.domain.CounterMethod.TRANSFER)
        val day = demo.cash(today)
        assertEquals(300_000, day.expensesMinor)
        assertEquals(day.counterMinor + day.onlineMinor + day.productsMinor - 300_000, day.netMinor)
        val results = demo.results(today.minusDays(1), today)
        assertEquals(500_000, results.expensesMinor)
        assertEquals(before.incomeMinor, results.incomeMinor - results.days.filter { it.day != today }.sumOf { it.incomeMinor })
        assertEquals(results.incomeMinor - 500_000, results.netMinor)
        assertEquals(listOf("Alquiler", "Insumos"), results.categories.map { it.category })
        assertEquals(listOf("Alquiler", "Insumos"), demo.expenses(today.minusDays(1), today).map { it.category })
        demo.deleteExpense(rent.id)
        assertEquals(0, demo.cash(today).expensesMinor)
        val error = runCatching { demo.results(today, today.minusDays(1)) }.exceptionOrNull()
        assertEquals(422, (error as TurnosException).status)
    }
}


/** Birthdays and their greeting, in the demo. */
class DemoBirthdaysTest {
    private val clock = Clock.fixed(Instant.parse("2027-03-01T11:00:00Z"), ZoneOffset.UTC)

    @Test
    fun aBirthdayShowsThisWeekAndGetsAGreeting() = runTest {
        val demo = DemoTurnos(clock)
        val barba = demo.services().first { it.name == "Barba" }
        val day = LocalDate.of(2027, 3, 3)
        val start = demo.availability(DemoTurnos.SLUG, barba.id, day, null).first().startsAt
        demo.book(DemoTurnos.SLUG, barba.id, null, start, CustomerInput("Dora Paz", "1155550009", acceptsMarketing = true), "")
        val dora = demo.customers().first { it.fullName == "Dora Paz" }
        val b = demo.business()
        demo.updateBusiness(
            com.fodorico.turnos.domain.BusinessSettings(
                b.name, b.profile, b.requiresApproval, b.slotStepMinutes, b.minNoticeMinutes, b.maxDaysAhead,
                b.depositHoldMinutes, b.cancelUntilHours, b.reminderHours, b.loyaltyVisits, b.loyaltyReward, b.allowFullPayment,
                birthdayGreeting = true, birthdayMessage = "¡Feliz cumple, {nombre}!",
            ),
        )
        assertEquals("03-04", demo.updateCustomer(dora.id, com.fodorico.turnos.domain.CustomerUpdate(birthday = "03-04")).birthday)
        assertEquals(listOf(3), demo.birthdays(7).map { it.daysUntil })
        val greeting = demo.messages().single { it.kind == "birthday" }
        assertEquals("¡Feliz cumple, Dora Paz!", greeting.body)
        assertEquals(com.fodorico.turnos.domain.MessageStatus.SCHEDULED, greeting.status)
        val bad = runCatching { demo.updateCustomer(dora.id, com.fodorico.turnos.domain.CustomerUpdate(birthday = "02-30")) }.exceptionOrNull()
        assertEquals(422, (bad as TurnosException).status)
        demo.updateCustomer(dora.id, com.fodorico.turnos.domain.CustomerUpdate(birthday = ""))
        assertEquals(emptyList<com.fodorico.turnos.domain.UpcomingBirthday>(), demo.birthdays(7))
        assertTrue(demo.messages().filter { it.kind == "birthday" }.all { it.status == com.fodorico.turnos.domain.MessageStatus.CANCELLED })
    }
}


/** The team's own note on a booking, in the demo. */
class DemoStaffNoteTest {
    private val clock = Clock.fixed(Instant.parse("2027-03-01T11:00:00Z"), ZoneOffset.UTC)

    @Test
    fun theNoteIsKeptAndNeverShownToTheCustomer() = runTest {
        val demo = DemoTurnos(clock)
        val barba = demo.services().first { it.name == "Barba" }
        val day = LocalDate.of(2027, 3, 3)
        val start = demo.availability(DemoTurnos.SLUG, barba.id, day, null).first().startsAt
        val created = demo.book(DemoTurnos.SLUG, barba.id, null, start, CustomerInput("Dora Paz", "1155550009"), "")
        val id = demo.bookings(day).first { it.customer.fullName == "Dora Paz" }.id
        assertEquals("Prefiere tijera", demo.setStaffNote(id, "  Prefiere tijera ").staffNote)
        assertEquals("Prefiere tijera", demo.bookings(day).first { it.id == id }.staffNote)
        assertEquals(false, demo.myBooking(created.token).toString().contains("Prefiere tijera"))
        assertEquals("", demo.setStaffNote(id, "").staffNote)
    }
}


/** The cash as a CSV, in the demo. */
class DemoCashExportTest {
    private val clock = Clock.fixed(Instant.parse("2027-03-01T11:00:00Z"), ZoneOffset.UTC)

    @Test
    fun everyMovementGoesInTimeOrder() = runTest {
        val demo = DemoTurnos(clock)
        val today = LocalDate.of(2027, 3, 1)
        val cash = com.fodorico.turnos.domain.CounterMethod.CASH
        val gel = demo.createProduct("=Gel", 300_000, null)
        demo.sellProduct(gel.id, 2, cash)
        demo.addExpense(today, "Alquiler", "Marzo", 400_000, com.fodorico.turnos.domain.CounterMethod.TRANSFER)
        val lines = demo.exportCash(today, today).trim().lines()
        assertEquals("fecha,hora,tipo,medio,detalle,ingreso,gasto,propina", lines.first())
        assertEquals("2027-03-01,,gasto,transferencia,Alquiler · Marzo,,4000.00,", lines[1])
        assertEquals(true, lines.any { it.contains(",venta,efectivo,'=Gel x2,6000.00,,") })
        val error = runCatching { demo.exportCash(today, today.minusDays(1)) }.exceptionOrNull()
        assertEquals(422, (error as TurnosException).status)
    }
}


/** The most upcoming bookings one customer can make online, in the demo. */
class DemoBookingLimitTest {
    private val clock = Clock.fixed(Instant.parse("2027-03-01T11:00:00Z"), ZoneOffset.UTC)

    @Test
    fun aCustomerBooksAtMostTheLimit() = runTest {
        val demo = DemoTurnos(clock)
        val business = demo.business()
        demo.updateBusiness(
            com.fodorico.turnos.domain.BusinessSettings(
                business.name, business.profile, business.requiresApproval, business.slotStepMinutes, business.minNoticeMinutes,
                business.maxDaysAhead, business.depositHoldMinutes, business.cancelUntilHours, business.reminderHours,
                business.loyaltyVisits, business.loyaltyReward, maxActiveBookings = 1,
            ),
        )
        assertEquals(1, demo.business().maxActiveBookings)
        val barba = demo.services().first { it.name == "Barba" }
        val day = LocalDate.of(2027, 3, 3)
        val slots = demo.availability(DemoTurnos.SLUG, barba.id, day, null)
        val lia = CustomerInput("Lía Sur", "1155550777")
        demo.book(DemoTurnos.SLUG, barba.id, null, slots[0].startsAt, lia, "")
        val refused = runCatching { demo.book(DemoTurnos.SLUG, barba.id, null, slots.last().startsAt, lia, "") }.exceptionOrNull()
        assertEquals("too_many_bookings", (refused as TurnosException).code)
        demo.book(DemoTurnos.SLUG, barba.id, null, slots.last().startsAt, CustomerInput("Otro Cliente", "1155550778"), "")
    }
}


/** Finding a customer's bookings, in the demo. */
class DemoBookingSearchTest {
    private val clock = Clock.fixed(Instant.parse("2027-03-01T11:00:00Z"), ZoneOffset.UTC)

    @Test
    fun bookingsAreFoundByNameOrPhone() = runTest {
        val demo = DemoTurnos(clock)
        val barba = demo.services().first { it.name == "Barba" }
        val day = LocalDate.of(2027, 3, 3)
        val slot = demo.availability(DemoTurnos.SLUG, barba.id, day, null).first().startsAt
        demo.book(DemoTurnos.SLUG, barba.id, null, slot, CustomerInput("Ximena Ruiz", "11 4321-9876"), "")
        assertEquals(listOf("Ximena Ruiz"), demo.searchBookings("ximena").map { it.customer.fullName })
        assertEquals(listOf("Ximena Ruiz"), demo.searchBookings("4321-98").map { it.customer.fullName })
        assertEquals(emptyList<String>(), demo.searchBookings("nadie así").map { it.customer.fullName })
        val error = runCatching { demo.searchBookings("x") }.exceptionOrNull()
        assertEquals(422, (error as TurnosException).status)
    }
}


/** The most booked weekday and hour pairs, in the demo and the domain. */
class BusyHoursTest {
    private val clock = Clock.fixed(Instant.parse("2027-03-01T11:00:00Z"), ZoneOffset.UTC)

    @Test
    fun theBusiestHoursComeFirst() = runTest {
        val demo = DemoTurnos(clock)
        val barba = demo.services().first { it.name == "Barba" }
        val zone = demo.business().timezone
        // Two Wednesdays, one week apart, at the same first free time.
        val first = demo.availability(DemoTurnos.SLUG, barba.id, LocalDate.of(2027, 3, 3), null).first().startsAt
        val second = first.plus(java.time.Duration.ofDays(7))
        demo.book(DemoTurnos.SLUG, barba.id, null, first, CustomerInput("Uno", "1155550801"), "")
        demo.book(DemoTurnos.SLUG, barba.id, null, second, CustomerInput("Dos", "1155550802"), "")
        val report = demo.report(LocalDate.of(2027, 3, 2), LocalDate.of(2027, 3, 12))
        val at = first.atZone(zone)
        assertEquals(BusyHour(at.dayOfWeek.value - 1, at.hour, 2), report.busyHours.first())
        assertEquals(report.busyHours.sortedByDescending { it.bookings }, report.busyHours)
    }
}


/** The team's activity, in the demo. */
class DemoActivityTest {
    private val clock = Clock.fixed(Instant.parse("2027-03-01T11:00:00Z"), ZoneOffset.UTC)

    @Test
    fun panelChangesAreLoggedNewestFirst() = runTest {
        val demo = DemoTurnos(clock)
        val today = LocalDate.of(2027, 3, 1)
        val ana = demo.bookings(today).first { it.customer.fullName == "Ana Gómez" }
        demo.takePayment(ana.id, com.fodorico.turnos.domain.CounterMethod.CASH, 500_000, 50_000)
        demo.setStaffNote(ana.id, "Trae foto")
        demo.setStaffNote(ana.id, "Trae foto")
        demo.setStatus(ana.id, BookingStatus.COMPLETED)
        val entries = demo.activity(today, today)
        assertEquals(listOf("status_changed", "staff_note", "payment_taken"), entries.map { it.action })
        assertEquals("completed", entries.first().status)
        assertEquals(550_000L, entries.last().amountMinor)
        assertEquals(setOf("Ana Gómez"), entries.map { it.customerName }.toSet())
        assertEquals("Rosa (dueña)", entries.first().userName)
        val error = runCatching { demo.activity(today, today.plusDays(40)) }.exceptionOrNull()
        assertEquals(422, (error as TurnosException).status)
    }
}


/** A service only for someone's first visit, in the demo. */
class DemoFirstVisitTest {
    private val clock = Clock.fixed(Instant.parse("2027-03-01T11:00:00Z"), ZoneOffset.UTC)

    @Test
    fun onlyNewCustomersBookIt() = runTest {
        val demo = DemoTurnos(clock)
        val barba = demo.services().first { it.name == "Barba" }
        demo.updateService(
            barba.id,
            com.fodorico.turnos.domain.ServiceInput(
                barba.name, barba.description, barba.durationMinutes, barba.priceMinor, barba.depositKind, barba.depositValue,
                barba.resourceIds, barba.active, barba.bufferMinutes, barba.questions, barba.capacity, barba.rebookDays, newCustomersOnly = true,
            ),
        )
        assertEquals(true, demo.business(DemoTurnos.SLUG).services.first { it.id == barba.id }.newCustomersOnly)
        val slots = demo.availability(DemoTurnos.SLUG, barba.id, LocalDate.of(2027, 3, 3), null)
        val refused = runCatching {
            demo.book(DemoTurnos.SLUG, barba.id, null, slots.first().startsAt, CustomerInput("Ana Gómez", "+5491155550001"), "")
        }.exceptionOrNull()
        assertEquals("new_customers_only", (refused as TurnosException).code)
        demo.book(DemoTurnos.SLUG, barba.id, null, slots.first().startsAt, CustomerInput("Nueva Persona", "1155550555"), "")
    }
}


/** The heads-up before an unpaid deposit frees the time, in the demo. */
class DemoDepositReminderTest {
    private val clock = Clock.fixed(Instant.parse("2027-03-01T11:00:00Z"), ZoneOffset.UTC)

    @Test
    fun theReminderGoesAndPayingTakesItOff() = runTest {
        val demo = DemoTurnos(clock)
        val corte = demo.services().first { it.name == "Corte" }
        val slot = demo.availability(DemoTurnos.SLUG, corte.id, LocalDate.of(2027, 3, 3), null).first().startsAt
        val created = demo.book(DemoTurnos.SLUG, corte.id, null, slot, CustomerInput("Lola Paz", "1155550666"), "")
        assertEquals(BookingStatus.PENDING_DEPOSIT, created.booking.status)
        val reminder = demo.messages().single { it.kind == "deposit_reminder" }
        assertEquals(com.fodorico.turnos.domain.MessageStatus.SCHEDULED, reminder.status)
        assertEquals(true, reminder.body.contains("sigue reservado hasta las"))
        demo.completeMockPayment(Links.mockPaymentReference(created.booking.checkoutUrl!!)!!, approved = true)
        assertEquals(com.fodorico.turnos.domain.MessageStatus.CANCELLED, demo.messages().single { it.kind == "deposit_reminder" }.status)
    }
}


/** The line at the top of a day in the agenda. */
class DaySummaryTest {
    private val clock = Clock.fixed(Instant.parse("2027-03-01T11:00:00Z"), ZoneOffset.UTC)

    @Test
    fun theDayIsCountedWithoutCancelledOnes() = runTest {
        val demo = DemoTurnos(clock)
        val today = LocalDate.of(2027, 3, 1)
        val first = demo.bookings(today).first()
        demo.setStatus(first.id, BookingStatus.CANCELLED)
        val day = demo.bookings(today)
        val summary = com.fodorico.turnos.domain.DaySummary.of(day)
        val live = day.filter { it.status != BookingStatus.CANCELLED && it.status != BookingStatus.EXPIRED }
        assertEquals(live.size, summary.bookings)
        assertEquals(live.filter { it.status != BookingStatus.NO_SHOW }.sumOf { it.priceMinor }, summary.expectedMinor)
        assertEquals(summary.bookings, summary.confirmed + summary.pending + summary.completed + summary.noShows)
    }
}


/** A service's color in the agenda, in the demo. */
class DemoServiceColorTest {
    private val clock = Clock.fixed(Instant.parse("2027-03-01T11:00:00Z"), ZoneOffset.UTC)

    @Test
    fun theColorReachesTheAgenda() = runTest {
        val demo = DemoTurnos(clock)
        val today = LocalDate.of(2027, 3, 1)
        val first = demo.bookings(today).first()
        val service = demo.services().first { it.id == first.serviceId }
        demo.updateService(
            service.id,
            com.fodorico.turnos.domain.ServiceInput(
                service.name, service.description, service.durationMinutes, service.priceMinor, service.depositKind, service.depositValue,
                service.resourceIds, service.active, service.bufferMinutes, service.questions, service.capacity, service.rebookDays,
                service.newCustomersOnly, color = "#1E88E5",
            ),
        )
        assertEquals("#1E88E5", demo.services().first { it.id == service.id }.color)
        assertEquals("#1E88E5", demo.bookings(today).first { it.id == first.id }.serviceColor)
        assertEquals(0xFF1E88E5L, com.fodorico.turnos.domain.ServiceColors.argb("#1E88E5"))
        assertEquals(null, com.fodorico.turnos.domain.ServiceColors.argb("azul"))
    }
}


/** A customer alert on every booking of theirs, in the demo. */
class DemoCustomerAlertTest {
    private val clock = Clock.fixed(Instant.parse("2027-03-01T11:00:00Z"), ZoneOffset.UTC)

    @Test
    fun theAlertReachesTheAgenda() = runTest {
        val demo = DemoTurnos(clock)
        val today = LocalDate.of(2027, 3, 1)
        val first = demo.bookings(today).first()
        val card = demo.updateCustomer(first.customer.id, com.fodorico.turnos.domain.CustomerUpdate(alert = " Alérgica al látex "))
        assertEquals("Alérgica al látex", card.alert)
        assertEquals("Alérgica al látex", demo.bookings(today).first { it.id == first.id }.customer.alert)
        assertEquals("", demo.updateCustomer(first.customer.id, com.fodorico.turnos.domain.CustomerUpdate(alert = "")).alert)
    }
}


/** The WhatsApp link with the booking message. */
class WhatsappMessageTest {
    @Test
    fun theLinkCarriesTheMessage() {
        val text = com.fodorico.turnos.domain.Contact.bookingMessage("Ana Gómez", "Rosa", "Corte", "lunes 1 de marzo", "09:00")
        assertEquals("Hola Ana Gómez, te escribo de Rosa por tu turno de Corte del lunes 1 de marzo a las 09:00.", text)
        val url = com.fodorico.turnos.domain.Contact.whatsappUrl("+54 9 11 5555-0001", "Hola Ana & cía")
        assertEquals("https://wa.me/5491155550001?text=Hola%20Ana%20%26%20c%C3%ADa", url)
        assertEquals("https://wa.me/5491155550001", com.fodorico.turnos.domain.Contact.whatsappUrl("5491155550001"))
        assertEquals(null, com.fodorico.turnos.domain.Contact.whatsappUrl("123"))
    }
}


/** The business's booking policy, in the demo. */
class DemoBookingPolicyTest {
    private val clock = Clock.fixed(Instant.parse("2027-03-01T11:00:00Z"), ZoneOffset.UTC)

    @Test
    fun customersAcceptItToBook() = runTest {
        val demo = DemoTurnos(clock)
        val business = demo.business()
        demo.updateBusiness(
            com.fodorico.turnos.domain.BusinessSettings(
                business.name, business.profile, business.requiresApproval, business.slotStepMinutes, business.minNoticeMinutes,
                business.maxDaysAhead, business.depositHoldMinutes, business.cancelUntilHours, business.reminderHours,
                business.loyaltyVisits, business.loyaltyReward, bookingPolicy = "Cancelá con 24 h.",
            ),
        )
        assertEquals("Cancelá con 24 h.", demo.business(DemoTurnos.SLUG).bookingPolicy)
        val barba = demo.services().first { it.name == "Barba" }
        val slot = demo.availability(DemoTurnos.SLUG, barba.id, LocalDate.of(2027, 3, 3), null).first().startsAt
        val who = CustomerInput("Pía Sol", "1155550888")
        val refused = runCatching { demo.book(DemoTurnos.SLUG, barba.id, null, slot, who, "") }.exceptionOrNull()
        assertEquals("policy_not_accepted", (refused as TurnosException).code)
        demo.book(DemoTurnos.SLUG, barba.id, null, slot, who, "", codes = com.fodorico.turnos.domain.BookingCodes(acceptPolicy = true))
    }
}


/** Copying a service, in the demo. */
class DemoDuplicateServiceTest {
    private val clock = Clock.fixed(Instant.parse("2027-03-01T11:00:00Z"), ZoneOffset.UTC)

    @Test
    fun theCopyKeepsItsExtrasAndStartsOff() = runTest {
        val demo = DemoTurnos(clock)
        val corte = demo.services().first { it.name == "Corte" }
        demo.createExtra(corte.id, "Lavado", 200_000, 10)
        val copy = demo.duplicateService(corte.id)
        assertEquals("Corte (copia)", copy.name)
        assertEquals(false, copy.active)
        assertEquals(corte.resourceIds, copy.resourceIds)
        assertEquals(corte.priceMinor, copy.priceMinor)
        assertEquals(demo.extras(corte.id).map { it.name }.sorted(), demo.extras(copy.id).map { it.name }.sorted())
        assertEquals(true, demo.extras(copy.id).any { it.name == "Lavado" })
        val missing = runCatching { demo.duplicateService(999_999) }.exceptionOrNull()
        assertEquals(404, (missing as TurnosException).status)
    }
}


/** The week that holds a day, for the agenda's week view. */
class WeekTest {
    @Test
    fun theWeekRunsMondayToSunday() {
        val wednesday = LocalDate.of(2027, 3, 3)
        assertEquals(LocalDate.of(2027, 3, 1), com.fodorico.turnos.domain.Week.start(wednesday))
        assertEquals(LocalDate.of(2027, 3, 1), com.fodorico.turnos.domain.Week.start(LocalDate.of(2027, 3, 1)))
        val days = com.fodorico.turnos.domain.Week.days(LocalDate.of(2027, 3, 7))
        assertEquals(7, days.size)
        assertEquals(LocalDate.of(2027, 3, 1), days.first())
        assertEquals(LocalDate.of(2027, 3, 7), days.last())
    }
}


/** Copying one professional's hours into another's dialog. */
class HoursShapeTest {
    @Test
    fun theShapeTakesTheOpenDaysAndTheFirstDaysRanges() {
        val nine = java.time.LocalTime.of(9, 0)
        val one = java.time.LocalTime.of(13, 0)
        val four = java.time.LocalTime.of(16, 0)
        val eight = java.time.LocalTime.of(20, 0)
        val hours = listOf(
            com.fodorico.turnos.domain.HoursRange(2, four, eight),
            com.fodorico.turnos.domain.HoursRange(2, nine, one),
            com.fodorico.turnos.domain.HoursRange(4, nine, one),
            com.fodorico.turnos.domain.HoursRange(4, four, eight),
        )
        val shape = com.fodorico.turnos.domain.HoursShape.of(hours)
        assertEquals(setOf(2, 4), shape.days)
        assertEquals(listOf(nine to one, four to eight), shape.ranges)
        assertEquals(emptySet<Int>(), com.fodorico.turnos.domain.HoursShape.of(emptyList()).days)
    }
}


/** A professional who charges their own price for a service. */
class DemoResourcePriceTest {
    private val zone = ZoneId.of("America/Argentina/Buenos_Aires")
    private val clock = Clock.fixed(Instant.parse("2027-03-01T11:00:00Z"), ZoneOffset.UTC)
    private val tomorrow = LocalDate.of(2027, 3, 2)
    private val ana = CustomerInput("Ana Gómez", "+54 9 11 5555-0000")

    private fun at(hour: Int): Instant = tomorrow.atTime(hour, 0).atZone(zone).toInstant()

    @Test
    fun theProfessionalsPriceIsChargedWhenPicked() = runTest {
        val demo = DemoTurnos(clock)
        val corte = demo.services().first { it.name == "Corte" }
        val (first, second) = corte.resourceIds
        assertEquals(emptyList<ResourcePrice>(), demo.resourcePrices(corte.id))
        demo.setResourcePrices(corte.id, listOf(ResourcePrice(second, 1_500_000)))
        assertEquals(listOf(ResourcePrice(second, 1_500_000)), demo.resourcePrices(corte.id))

        val page = demo.business(DemoTurnos.SLUG).services.first { it.id == corte.id }
        assertEquals(mapOf(first to null, second to 1_500_000L), page.resources.associate { it.id to it.priceMinor })
        val slot = demo.availability(DemoTurnos.SLUG, corte.id, tomorrow, second).first { it.startsAt == at(9) }
        assertEquals(1_500_000L, slot.priceMinor)
        assertEquals(1_500_000L, demo.quote(DemoTurnos.SLUG, corte.id, "", "", resourceId = second).priceMinor)
        assertEquals(1_200_000L, demo.quote(DemoTurnos.SLUG, corte.id, "", "").priceMinor)

        val withSecond = demo.book(DemoTurnos.SLUG, corte.id, second, at(9), ana, "")
        assertEquals(1_500_000L, withSecond.booking.priceMinor)
        assertEquals(450_000L, withSecond.booking.depositMinor)
        val anyone = demo.book(DemoTurnos.SLUG, corte.id, null, at(10), ana, "")
        assertEquals(1_200_000L, anyone.booking.priceMinor)
        val panel = demo.book(corte.id, second, at(11), ana, "")
        assertEquals(1_500_000L, panel.priceMinor)

        val copy = demo.duplicateService(corte.id)
        assertEquals(listOf(ResourcePrice(second, 1_500_000)), demo.resourcePrices(copy.id))
        val refused = runCatching { demo.setResourcePrices(corte.id, listOf(ResourcePrice(999_999, 1))) }.exceptionOrNull()
        assertEquals(422, (refused as TurnosException).status)
        demo.setResourcePrices(corte.id, emptyList())
        assertEquals(emptyList<ResourcePrice>(), demo.resourcePrices(corte.id))
    }
}


/** What needs a look at the top of the agenda. */
class DemoReviewTest {
    private val zone = ZoneId.of("America/Argentina/Buenos_Aires")
    private val clock = Clock.fixed(Instant.parse("2027-03-01T11:00:00Z"), ZoneOffset.UTC)
    private val ana = CustomerInput("Ana Gómez", "+54 9 11 5555-0000")

    @Test
    fun endedBookingsAndRefundsNeedALook() = runTest {
        val demo = DemoTurnos(clock)
        val corte = demo.services().first { it.name == "Corte" }
        val resource = corte.resourceIds.first()
        val yesterday = LocalDate.of(2027, 2, 28).atTime(19, 0).atZone(zone).toInstant()
        val ended = demo.book(corte.id, resource, yesterday, ana, "")
        val later = demo.book(corte.id, resource, LocalDate.of(2027, 3, 3).atTime(19, 0).atZone(zone).toInstant(), ana, "")
        demo.setStatus(later.id, BookingStatus.CANCELLED, refundDue = true)
        val items = demo.reviewBookings()
        assertEquals(com.fodorico.turnos.domain.ReviewReason.CLOSE, items.first { it.booking.id == ended.id }.reason)
        assertEquals(com.fodorico.turnos.domain.ReviewReason.REFUND, items.first { it.booking.id == later.id }.reason)
        val order = items.map { it.reason.ordinal }
        assertEquals(order.sorted(), order)
        demo.setStatus(ended.id, BookingStatus.COMPLETED)
        demo.setStatus(later.id, BookingStatus.CANCELLED, refundDue = false)
        val after = demo.reviewBookings().map { it.booking.id }
        assertEquals(false, ended.id in after)
        assertEquals(false, later.id in after)
    }
}


/** The day's agenda as text to send the team. */
class AgendaTextTest {
    private val clock = Clock.fixed(Instant.parse("2027-03-01T11:00:00Z"), ZoneOffset.UTC)
    private val zone = ZoneId.of("America/Argentina/Buenos_Aires")

    @Test
    fun theTextListsTheDayInOrderWithoutCancelled() = runTest {
        val demo = DemoTurnos(clock)
        val day = LocalDate.of(2027, 3, 1)
        val bookings = demo.bookings(day)
        val text = com.fodorico.turnos.domain.AgendaText.of("Hoy", bookings, zone)
        val lines = text.lines()
        assertEquals("Hoy", lines.first())
        val kept = bookings.filter { it.status != BookingStatus.CANCELLED && it.status != BookingStatus.EXPIRED }
        assertEquals(kept.size, lines.size - 1)
        assertEquals(lines.drop(1).sorted(), lines.drop(1))
        val first = kept.minByOrNull { it.startsAt }!!
        assertEquals(true, lines[1].contains(first.customer.fullName))
        demo.setStatus(first.id, BookingStatus.CANCELLED)
        assertEquals(kept.size - 1, com.fodorico.turnos.domain.AgendaText.lines(demo.bookings(day), zone).size)
    }
}


/** A cancel keeps why it happened. */
class DemoCancelReasonTest {
    private val zone = ZoneId.of("America/Argentina/Buenos_Aires")
    private val clock = Clock.fixed(Instant.parse("2027-03-01T11:00:00Z"), ZoneOffset.UTC)
    private val ana = CustomerInput("Ana Gómez", "+54 9 11 5555-0000")

    @Test
    fun bothSidesCanSayWhy() = runTest {
        val demo = DemoTurnos(clock)
        val corte = demo.services().first { it.name == "Corte" }
        val day = LocalDate.of(2027, 3, 4)
        val mine = demo.book(DemoTurnos.SLUG, corte.id, null, day.atTime(10, 0).atZone(zone).toInstant(), ana, "")
        val cancelled = demo.cancel(mine.token, "  Me surgió un viaje ")
        assertEquals(BookingStatus.CANCELLED, cancelled.status)
        assertEquals("Me surgió un viaje", cancelled.cancelReason)
        val panel = demo.book(corte.id, corte.resourceIds.first(), day.atTime(12, 0).atZone(zone).toInstant(), ana, "")
        assertEquals("Rosa está enferma", demo.setStatus(panel.id, BookingStatus.CANCELLED, cancelReason = "Rosa está enferma").cancelReason)
        val done = demo.book(corte.id, corte.resourceIds.first(), day.atTime(14, 0).atZone(zone).toInstant(), ana, "")
        assertEquals("", demo.setStatus(done.id, BookingStatus.COMPLETED, cancelReason = "no aplica").cancelReason)
    }
}


/** Services grouped by category on the booking page. */
class CategoriesTest {
    private val clock = Clock.fixed(Instant.parse("2027-03-01T11:00:00Z"), ZoneOffset.UTC)

    @Test
    fun groupsKeepTheirFirstOrderAndUncategorizedComeFirst() {
        val groups = com.fodorico.turnos.domain.Categories.group(listOf("Color" to 1, "" to 2, "Cortes" to 3, "Color" to 4)) { it.first }
        assertEquals(listOf("", "Color", "Cortes"), groups.map { it.first })
        assertEquals(listOf(1, 4), groups[1].second.map { it.second })
        assertEquals(emptyList<Pair<String, List<Int>>>(), com.fodorico.turnos.domain.Categories.group(emptyList<Int>()) { "" })
    }

    @Test
    fun theDemoKeepsAServicesCategory() = runTest {
        val demo = DemoTurnos(clock)
        val corte = demo.services().first { it.name == "Corte" }
        val input = com.fodorico.turnos.domain.ServiceInput(corte.name, corte.description, corte.durationMinutes, corte.priceMinor, corte.depositKind, corte.depositValue, corte.resourceIds, category = " Cortes ")
        assertEquals("Cortes", demo.updateService(corte.id, input).category)
        assertEquals("Cortes", demo.business(DemoTurnos.SLUG).services.first { it.id == corte.id }.category)
        assertEquals("Cortes", demo.duplicateService(corte.id).category)
    }
}


/** A service only the team books, from the panel. */
class DemoPanelOnlyServiceTest {
    private val zone = ZoneId.of("America/Argentina/Buenos_Aires")
    private val clock = Clock.fixed(Instant.parse("2027-03-01T11:00:00Z"), ZoneOffset.UTC)
    private val ana = CustomerInput("Ana Gómez", "+54 9 11 5555-0000")

    @Test
    fun itLeavesTheBookingPageButThePanelBooksIt() = runTest {
        val demo = DemoTurnos(clock)
        val corte = demo.services().first { it.name == "Corte" }
        val input = com.fodorico.turnos.domain.ServiceInput(corte.name, corte.description, corte.durationMinutes, corte.priceMinor, corte.depositKind, corte.depositValue, corte.resourceIds, online = false)
        assertEquals(false, demo.updateService(corte.id, input).online)
        assertEquals(false, demo.business(DemoTurnos.SLUG).services.any { it.id == corte.id })
        val at = LocalDate.of(2027, 3, 2).atTime(10, 0).atZone(zone).toInstant()
        val refused = runCatching { demo.book(DemoTurnos.SLUG, corte.id, null, at, ana, "") }.exceptionOrNull()
        assertEquals(404, (refused as TurnosException).status)
        assertEquals(corte.id, demo.book(corte.id, corte.resourceIds.first(), at, ana, "").serviceId)
    }
}


/** A service that takes only so many online bookings a day. */
class DemoDailyLimitTest {
    private val zone = ZoneId.of("America/Argentina/Buenos_Aires")
    private val clock = Clock.fixed(Instant.parse("2027-03-01T11:00:00Z"), ZoneOffset.UTC)
    private val ana = CustomerInput("Ana Gómez", "+54 9 11 5555-0000")

    @Test
    fun theDayFillsUpOnlineButNotFromThePanel() = runTest {
        val demo = DemoTurnos(clock)
        val corte = demo.services().first { it.name == "Corte" }
        val input = com.fodorico.turnos.domain.ServiceInput(corte.name, corte.description, corte.durationMinutes, corte.priceMinor, corte.depositKind, corte.depositValue, corte.resourceIds, dailyLimit = 1)
        assertEquals(1, demo.updateService(corte.id, input).dailyLimit)
        val day = LocalDate.of(2027, 3, 8)
        fun at(hour: Int) = day.atTime(hour, 0).atZone(zone).toInstant()
        val first = demo.book(DemoTurnos.SLUG, corte.id, null, at(10), ana, "")
        assertEquals(emptyList<com.fodorico.turnos.domain.Slot>(), demo.availability(DemoTurnos.SLUG, corte.id, day, null))
        val refused = runCatching { demo.book(DemoTurnos.SLUG, corte.id, null, at(11), ana, "") }.exceptionOrNull()
        assertEquals(409, (refused as TurnosException).status)
        assertEquals("day_full", refused.code)
        demo.book(corte.id, corte.resourceIds.first(), at(12), ana, "")
        demo.cancel(first.token)
        assertEquals(true, demo.availability(DemoTurnos.SLUG, corte.id, day.plusDays(1), null).isNotEmpty())
    }
}


/** A service offered online on some weekdays only. */
class DemoServiceWeekdaysTest {
    private val zone = ZoneId.of("America/Argentina/Buenos_Aires")
    private val clock = Clock.fixed(Instant.parse("2027-03-01T11:00:00Z"), ZoneOffset.UTC)
    private val ana = CustomerInput("Ana Gómez", "+54 9 11 5555-0000")

    @Test
    fun otherDaysHaveNoTimesOnline() = runTest {
        val demo = DemoTurnos(clock)
        val corte = demo.services().first { it.name == "Corte" }
        // Tuesdays and Thursdays.
        val input = com.fodorico.turnos.domain.ServiceInput(corte.name, corte.description, corte.durationMinutes, corte.priceMinor, corte.depositKind, corte.depositValue, corte.resourceIds, weekdays = listOf(3, 1, 3))
        assertEquals(listOf(1, 3), demo.updateService(corte.id, input).weekdays)
        val tuesday = LocalDate.of(2027, 3, 9)
        val wednesday = tuesday.plusDays(1)
        assertEquals(true, demo.availability(DemoTurnos.SLUG, corte.id, tuesday, null).isNotEmpty())
        assertEquals(emptyList<com.fodorico.turnos.domain.Slot>(), demo.availability(DemoTurnos.SLUG, corte.id, wednesday, null))
        val refused = runCatching { demo.book(DemoTurnos.SLUG, corte.id, null, wednesday.atTime(10, 0).atZone(zone).toInstant(), ana, "") }.exceptionOrNull()
        assertEquals("day_not_offered", (refused as TurnosException).code)
        assertEquals(listOf(1, 3), demo.business(DemoTurnos.SLUG).services.first { it.id == corte.id }.weekdays)
    }
}


/** The business's notice at the top of its booking page. */
class DemoAnnouncementTest {
    private val clock = Clock.fixed(Instant.parse("2027-03-01T11:00:00Z"), ZoneOffset.UTC)

    @Test
    fun theNoticeShowsOnThePage() = runTest {
        val demo = DemoTurnos(clock)
        val business = demo.business()
        demo.updateBusiness(
            com.fodorico.turnos.domain.BusinessSettings(
                business.name, business.profile, business.requiresApproval, business.slotStepMinutes, business.minNoticeMinutes,
                business.maxDaysAhead, business.depositHoldMinutes, business.cancelUntilHours,
                announcement = "  Cerramos el 1 de enero. ",
            ),
        )
        assertEquals("Cerramos el 1 de enero.", demo.business().announcement)
        assertEquals("Cerramos el 1 de enero.", demo.business(DemoTurnos.SLUG).announcement)
    }
}


/** What the customer should know before coming, by service. */
class DemoCustomerNoteTest {
    private val zone = ZoneId.of("America/Argentina/Buenos_Aires")
    private val clock = Clock.fixed(Instant.parse("2027-03-01T11:00:00Z"), ZoneOffset.UTC)
    private val ana = CustomerInput("Ana Gómez", "+54 9 11 5555-0000")

    @Test
    fun theNoteGoesWithThePageAndTheBooking() = runTest {
        val demo = DemoTurnos(clock)
        val corte = demo.services().first { it.name == "Corte" }
        val input = com.fodorico.turnos.domain.ServiceInput(corte.name, corte.description, corte.durationMinutes, corte.priceMinor, corte.depositKind, corte.depositValue, corte.resourceIds, customerNote = " Vení con el pelo seco. ")
        assertEquals("Vení con el pelo seco.", demo.updateService(corte.id, input).customerNote)
        assertEquals("Vení con el pelo seco.", demo.business(DemoTurnos.SLUG).services.first { it.id == corte.id }.customerNote)
        val mine = demo.book(DemoTurnos.SLUG, corte.id, null, LocalDate.of(2027, 3, 2).atTime(10, 0).atZone(zone).toInstant(), ana, "")
        assertEquals("Vení con el pelo seco.", mine.booking.customerNote)
    }
}


/** The best customers in the report. */
class DemoTopCustomersTest {
    private val zone = ZoneId.of("America/Argentina/Buenos_Aires")
    private val clock = Clock.fixed(Instant.parse("2027-03-01T11:00:00Z"), ZoneOffset.UTC)

    @Test
    fun attendedBookingsRankTheCustomers() = runTest {
        val demo = DemoTurnos(clock)
        val corte = demo.services().first { it.name == "Corte" }
        val day = LocalDate.of(2027, 3, 10)
        val zoe = CustomerInput("Zoe Ruiz", "+54 9 11 5555-0321")
        listOf(10, 11).forEach { hour ->
            val b = demo.book(corte.id, corte.resourceIds.first(), day.atTime(hour, 0).atZone(zone).toInstant(), zoe, "")
            demo.setStatus(b.id, BookingStatus.COMPLETED)
        }
        val top = demo.report(day, day).topCustomers
        assertEquals("Zoe Ruiz", top.first().name)
        assertEquals(2, top.first().visits)
        assertEquals(2 * corte.priceMinor, top.first().spentMinor)
    }
}


/** A service that needs more notice than the business. */
class DemoServiceNoticeTest {
    private val clock = Clock.fixed(Instant.parse("2027-03-01T11:00:00Z"), ZoneOffset.UTC)

    @Test
    fun itsOwnNoticeHidesTheNearDays() = runTest {
        val demo = DemoTurnos(clock)
        val corte = demo.services().first { it.name == "Corte" }
        val tomorrow = LocalDate.of(2027, 3, 2)
        assertEquals(true, demo.availability(DemoTurnos.SLUG, corte.id, tomorrow, null).isNotEmpty())
        val input = com.fodorico.turnos.domain.ServiceInput(corte.name, corte.description, corte.durationMinutes, corte.priceMinor, corte.depositKind, corte.depositValue, corte.resourceIds, minNoticeMinutes = 3 * 24 * 60)
        assertEquals(3 * 24 * 60, demo.updateService(corte.id, input).minNoticeMinutes)
        assertEquals(emptyList<com.fodorico.turnos.domain.Slot>(), demo.availability(DemoTurnos.SLUG, corte.id, tomorrow, null))
        assertEquals(true, demo.availability(DemoTurnos.SLUG, corte.id, tomorrow.plusDays(4), null).isNotEmpty())
        demo.updateService(corte.id, input.copy(minNoticeMinutes = null))
        assertEquals(true, demo.availability(DemoTurnos.SLUG, corte.id, tomorrow, null).isNotEmpty())
    }

    @Test
    fun itsOwnDaysAheadEndTheCalendarSooner() = runTest {
        val demo = DemoTurnos(clock)
        val corte = demo.services().first { it.name == "Corte" }
        val inTen = LocalDate.of(2027, 3, 11)
        assertEquals(true, demo.availability(DemoTurnos.SLUG, corte.id, inTen, null).isNotEmpty())
        val input = com.fodorico.turnos.domain.ServiceInput(corte.name, corte.description, corte.durationMinutes, corte.priceMinor, corte.depositKind, corte.depositValue, corte.resourceIds, maxDaysAhead = 5)
        assertEquals(5, demo.updateService(corte.id, input).maxDaysAhead)
        assertEquals(5, demo.business(DemoTurnos.SLUG).services.first { it.id == corte.id }.maxDaysAhead)
        assertEquals(emptyList<com.fodorico.turnos.domain.Slot>(), demo.availability(DemoTurnos.SLUG, corte.id, inTen, null))
        assertEquals(true, demo.availability(DemoTurnos.SLUG, corte.id, LocalDate.of(2027, 3, 4), null).isNotEmpty())
        demo.updateService(corte.id, input.copy(maxDaysAhead = null))
        assertEquals(true, demo.availability(DemoTurnos.SLUG, corte.id, inTen, null).isNotEmpty())
    }
}


/** The report compared with the days right before. */
class PeriodTotalsTest {
    private val clock = Clock.fixed(Instant.parse("2027-03-01T11:00:00Z"), ZoneOffset.UTC)

    @Test
    fun theChangeIsInWholePercent() {
        assertEquals(50, com.fodorico.turnos.domain.PeriodTotals.change(150, 100))
        assertEquals(-25, com.fodorico.turnos.domain.PeriodTotals.change(75, 100))
        assertEquals(null, com.fodorico.turnos.domain.PeriodTotals.change(10, 0))
    }

    @Test
    fun theDemoReportCarriesThePeriodBefore() = runTest {
        val demo = DemoTurnos(clock)
        val day = LocalDate.of(2027, 3, 10)
        val previous = demo.report(day, day.plusDays(6)).previous!!
        assertEquals(LocalDate.of(2027, 3, 3), previous.from)
        assertEquals(LocalDate.of(2027, 3, 9), previous.to)
    }
}


/** A few words about each professional, on the booking page. */
class ResourceBioTest {
    @Test
    fun theBioShowsOnTheBookingPage() = runTest {
        val demo = DemoTurnos(Clock.fixed(Instant.parse("2027-03-01T11:00:00Z"), ZoneOffset.UTC))
        val julian = demo.resources().first { it.name == "Julián" }
        assertEquals("Barbero de los de antes.", demo.setResourceBio(julian.id, "  Barbero de los de antes. ").bio)
        val page = demo.business(DemoTurnos.SLUG)
        assertEquals("Barbero de los de antes.", page.services.flatMap { it.resources }.first { it.id == julian.id }.bio)
        assertEquals(422, (runCatching { demo.setResourceBio(julian.id, "x".repeat(301)) }.exceptionOrNull() as TurnosException).status)
        assertEquals("", demo.setResourceBio(julian.id, "").bio)
    }
}


/** When the business attends, on its booking page. */
class OpeningHoursTest {
    @Test
    fun thePageSaysWhenItAttends() = runTest {
        val demo = DemoTurnos(Clock.fixed(Instant.parse("2027-03-01T11:00:00Z"), ZoneOffset.UTC))
        val page = demo.business(DemoTurnos.SLUG)
        assertTrue(page.openingHours.isNotEmpty())
        // Joined: no two ranges of one day overlap.
        page.openingHours.groupBy { it.weekday }.values.forEach { day ->
            day.zipWithNext().forEach { (a, b) -> assertTrue(a.ends < b.starts) }
        }
    }
}


/** A price that's where it starts. */
class PriceFromTest {
    @Test
    fun theBookingPageSaysThePriceStartsThere() = runTest {
        val demo = DemoTurnos(Clock.fixed(Instant.parse("2027-03-01T11:00:00Z"), ZoneOffset.UTC))
        val corte = demo.services().first { it.name == "Corte" }
        assertFalse(demo.business(DemoTurnos.SLUG).services.first { it.id == corte.id }.priceFrom)
        val input = com.fodorico.turnos.domain.ServiceInput(corte.name, corte.description, corte.durationMinutes, corte.priceMinor, corte.depositKind, corte.depositValue, corte.resourceIds, priceFrom = true)
        assertTrue(demo.updateService(corte.id, input).priceFrom)
        assertTrue(demo.business(DemoTurnos.SLUG).services.first { it.id == corte.id }.priceFrom)
    }
}


/** A service's own limit to cancel or move. */
class ServiceCancelLimitTest {
    @Test
    fun itsOwnLimitDecidesWhenTheCustomerCanChange() = runTest {
        val demo = DemoTurnos(Clock.fixed(Instant.parse("2027-03-01T11:00:00Z"), ZoneOffset.UTC))
        val corte = demo.services().first { it.name == "Corte" }
        val day = LocalDate.of(2027, 3, 4)
        val slot = demo.availability(DemoTurnos.SLUG, corte.id, day, null).first()
        val made = demo.book(DemoTurnos.SLUG, corte.id, slot.resourceIds.first(), slot.startsAt, CustomerInput("Ana Paz", "+5491155550000", null), "")
        assertTrue(demo.myBooking(made.token).canChange)
        val input = com.fodorico.turnos.domain.ServiceInput(corte.name, corte.description, corte.durationMinutes, corte.priceMinor, corte.depositKind, corte.depositValue, corte.resourceIds, cancelUntilHours = 5 * 24)
        assertEquals(120, demo.updateService(corte.id, input).cancelUntilHours)
        assertEquals(120, demo.business(DemoTurnos.SLUG).services.first { it.id == corte.id }.cancelUntilHours)
        assertFalse(demo.myBooking(made.token).canChange)
        demo.updateService(corte.id, input.copy(cancelUntilHours = null))
        assertTrue(demo.myBooking(made.token).canChange)
    }
}


/** The business's own words after a visit. */
class ThanksMessageTest {
    @Test
    fun theMessageAfterAVisitIsTheBusinessOwn() = runTest {
        val demo = DemoTurnos(Clock.fixed(Instant.parse("2027-03-01T11:00:00Z"), ZoneOffset.UTC))
        val b = demo.business()
        demo.updateBusiness(
            com.fodorico.turnos.domain.BusinessSettings(
                b.name, b.profile, b.requiresApproval, b.slotStepMinutes, b.minNoticeMinutes, b.maxDaysAhead,
                b.depositHoldMinutes, b.cancelUntilHours, b.reminderHours, b.loyaltyVisits, b.loyaltyReward, b.allowFullPayment,
                thanksMessage = " ¡Gracias! Te esperamos de nuevo. ",
            ),
        )
        assertEquals("¡Gracias! Te esperamos de nuevo.", demo.business().thanksMessage)
        val barba = demo.services().first { it.name == "Barba" }
        val day = LocalDate.of(2027, 3, 3)
        val start = demo.availability(DemoTurnos.SLUG, barba.id, day, null).first().startsAt
        demo.book(DemoTurnos.SLUG, barba.id, null, start, CustomerInput("Eva Luz", "1155550010"), "")
        val booking = demo.bookings(day).first { it.customer.fullName == "Eva Luz" }
        demo.setStatus(booking.id, BookingStatus.COMPLETED)
        val thanks = demo.messages().first { it.kind == "review_request" && it.customerName == "Eva Luz" }
        assertTrue(thanks.body.contains("¡Gracias! Te esperamos de nuevo. ¿Cómo te fue?"))
    }
}


/** The month's attended revenue against the business's goal. */
class MonthGoalTest {
    @Test
    fun theReportShowsTheMonthAgainstItsGoal() = runTest {
        val demo = DemoTurnos(Clock.fixed(Instant.parse("2027-03-01T11:00:00Z"), ZoneOffset.UTC))
        val day = LocalDate.of(2027, 3, 3)
        assertEquals(null, demo.report(day, day).monthGoal)
        val b = demo.business()
        demo.updateBusiness(
            com.fodorico.turnos.domain.BusinessSettings(
                b.name, b.profile, b.requiresApproval, b.slotStepMinutes, b.minNoticeMinutes, b.maxDaysAhead,
                b.depositHoldMinutes, b.cancelUntilHours, b.reminderHours, b.loyaltyVisits, b.loyaltyReward, b.allowFullPayment,
                monthlyGoalMinor = 100_000_00,
            ),
        )
        val barba = demo.services().first { it.name == "Barba" }
        val start = demo.availability(DemoTurnos.SLUG, barba.id, day, null).first().startsAt
        demo.book(DemoTurnos.SLUG, barba.id, null, start, CustomerInput("Lía Sol", "1155550011"), "")
        val booking = demo.bookings(day).first { it.customer.fullName == "Lía Sol" }
        val before = demo.report(day, day).monthGoal!!
        demo.setStatus(booking.id, BookingStatus.COMPLETED)
        val goal = demo.report(day, day).monthGoal!!
        assertEquals(LocalDate.of(2027, 3, 1), goal.month)
        assertEquals(100_000_00L, goal.goalMinor)
        assertEquals(before.revenueMinor + booking.priceMinor, goal.revenueMinor)
        assertEquals(50, com.fodorico.turnos.domain.MonthGoal(goal.month, 200, 100).percent)
    }
}


/** Customers who came back, in the reports. */
class ReturningCustomersTest {
    @Test
    fun theReportCountsWhoCameBack() = runTest {
        val demo = DemoTurnos(Clock.fixed(Instant.parse("2027-03-01T11:00:00Z"), ZoneOffset.UTC))
        val barba = demo.services().first { it.name == "Barba" }
        val first = LocalDate.of(2027, 3, 3)
        val second = LocalDate.of(2027, 3, 10)
        val noa = CustomerInput("Noa Ríos", "1155550012")
        demo.book(DemoTurnos.SLUG, barba.id, null, demo.availability(DemoTurnos.SLUG, barba.id, first, null).first().startsAt, noa, "")
        demo.book(DemoTurnos.SLUG, barba.id, null, demo.availability(DemoTurnos.SLUG, barba.id, second, null).first().startsAt, noa, "")
        listOf(first, second).forEach { day ->
            demo.bookings(day).filter { it.customer.fullName == "Noa Ríos" }.forEach { demo.setStatus(it.id, BookingStatus.COMPLETED) }
        }
        val report = demo.report(second, second)
        assertTrue(report.customersCame >= 1)
        assertTrue(report.returningCustomers >= 1)
        assertEquals(0, demo.report(first, first).returningCustomers)
    }
}

/** The customer tells the team they're there, from half an hour before their time. */
class DemoArriveTest {
    private class MovingClock(var at: Instant) : Clock() {
        override fun getZone(): ZoneId = ZoneOffset.UTC
        override fun withZone(zone: ZoneId?): Clock = Clock.fixed(at, zone)
        override fun instant(): Instant = at
    }

    @Test
    fun theCustomerSaysTheyAreThereOnlyCloseToTheirTime() = runTest {
        val zone = ZoneId.of("America/Argentina/Buenos_Aires")
        val clock = MovingClock(Instant.parse("2027-03-01T11:00:00Z"))
        val demo = DemoTurnos(clock)
        val barba = demo.services().first { it.name == "Barba" }
        val starts = LocalDate.of(2027, 3, 2).atTime(15, 0).atZone(zone).toInstant()
        val created = demo.book(DemoTurnos.SLUG, barba.id, null, starts, CustomerInput("Ana Gómez", "+54 9 11 5555-0000"), "")
        val early = runCatching { demo.arrive(created.token) }.exceptionOrNull()
        assertEquals("not_now", (early as TurnosException).code)
        clock.at = starts.minusSeconds(10 * 60)
        val arrived = demo.arrive(created.token)
        assertTrue(arrived.arrivedAt != null && arrived.attendanceConfirmedAt != null)
        // The team sees it on the agenda.
        assertTrue(demo.bookings(LocalDate.of(2027, 3, 2)).any { it.serviceName == "Barba" && it.arrivedAt != null })
    }
}

/** The business page says when the business will be closed. */
class DemoClosuresOnThePageTest {
    @Test
    fun thePageListsTheNextClosures() = runTest {
        val clock = Clock.fixed(Instant.parse("2027-03-01T11:00:00Z"), ZoneOffset.UTC)
        val demo = DemoTurnos(clock)
        val from = Instant.parse("2027-03-10T03:00:00Z")
        demo.addClosure(from, from.plusSeconds(2 * 86_400), "Vacaciones")
        demo.addClosure(Instant.parse("2027-08-01T03:00:00Z"), Instant.parse("2027-08-02T03:00:00Z"), "Lejos")
        val closures = demo.business(DemoTurnos.SLUG).closures
        assertEquals(listOf("Vacaciones"), closures.map { it.reason })
    }
}

/** Online bookings paused for a while, in the demo: the page says so and booking waits. */
class DemoOnlinePauseTest {
    private val clock = Clock.fixed(Instant.parse("2027-03-01T11:00:00Z"), ZoneOffset.UTC)

    @Test
    fun pausedBusinessTakesNoOnlineBookingsUntilOpenedAgain() = runTest {
        val demo = DemoTurnos(clock)
        val barba = demo.services().first { it.name == "Barba" }
        val day = LocalDate.of(2027, 3, 3)
        val slots = demo.availability(DemoTurnos.SLUG, barba.id, day, null)
        assertTrue(demo.setOnlinePaused(true).onlinePaused)
        assertTrue(demo.business(DemoTurnos.SLUG).onlinePaused)
        val lia = CustomerInput("Lía Sur", "1155550777")
        val refused = runCatching { demo.book(DemoTurnos.SLUG, barba.id, null, slots[0].startsAt, lia, "") }.exceptionOrNull()
        assertEquals("online_paused", (refused as TurnosException).code)
        demo.setOnlinePaused(false)
        demo.book(DemoTurnos.SLUG, barba.id, null, slots[0].startsAt, lia, "")
        assertEquals(false, demo.business(DemoTurnos.SLUG).onlinePaused)
    }
}

/** The day's note and a notice to everyone booked that day, in the demo. */
class DemoDayToolsTest {
    private val clock = Clock.fixed(Instant.parse("2027-03-01T11:00:00Z"), ZoneOffset.UTC)

    @Test
    fun theTeamKeepsADayNoteAndTellsEveryoneBooked() = runTest {
        val demo = DemoTurnos(clock)
        val day = LocalDate.of(2027, 3, 1)
        assertEquals("", demo.dayNote(day))
        demo.saveDayNote(day, "  Cubre Rosa ")
        assertEquals("Cubre Rosa", demo.dayNote(day))
        demo.saveDayNote(day, "")
        assertEquals("", demo.dayNote(day))
        val booked = demo.bookings(day).filter { it.status.active }.map { it.customer.id }.distinct().size
        assertTrue(booked > 0)
        assertEquals(booked, demo.sendDayNotice(day, "Vamos 20 minutos atrasados"))
        assertEquals(booked, demo.messages().count { it.kind == "notice" })
        val empty = runCatching { demo.sendDayNotice(LocalDate.of(2027, 6, 1), "Vamos atrasados") }.exceptionOrNull()
        assertEquals("no_recipients", (empty as TurnosException).code)
    }
}

/** The day's cash count and the quick replies, in the demo. */
class DemoRound17Test {
    private val clock = Clock.fixed(Instant.parse("2027-03-01T11:00:00Z"), ZoneOffset.UTC)

    @Test
    fun theCashCountFollowsTheCashTakenAndSpent() = runTest {
        val demo = DemoTurnos(clock)
        val day = LocalDate.of(2027, 3, 1)
        val before = demo.cashCount(day)
        assertEquals(null, before.countedMinor)
        val booking = demo.bookings(day).first { it.status.active }
        demo.takePayment(booking.id, com.fodorico.turnos.domain.CounterMethod.CASH, 500_000, 50_000)
        demo.takePayment(booking.id, com.fodorico.turnos.domain.CounterMethod.CARD, 100_000, 0)
        demo.addExpense(day, "Insumos", "", 100_000, com.fodorico.turnos.domain.CounterMethod.CASH)
        val after = demo.cashCount(day)
        assertEquals(before.cashInMinor + 550_000, after.cashInMinor)
        assertEquals(before.cashOutMinor + 100_000, after.cashOutMinor)
        val closed = demo.saveCashCount(day, 200_000, after.expectedMinor + 200_000 - 5_000, "Faltan 50")
        assertEquals(-5_000L, closed.differenceMinor)
        assertEquals("Faltan 50", demo.cashCount(day).note)
    }

    @Test
    fun theDemoComesWithQuickRepliesAndCountsWhereBookingsCameFrom() = runTest {
        val demo = DemoTurnos(clock)
        assertTrue(demo.business().quickReplies.any { "{nombre}" in it })
        val day = LocalDate.of(2027, 3, 1)
        val report = demo.report(day, day)
        assertEquals(report.bookings - report.expired, report.onlineBookings + report.panelBookings)
    }
}

/** The agenda's visit counts and the report's ticket, lead time and cancel reasons, in the demo. */
class DemoRound18Test {
    private val clock = Clock.fixed(Instant.parse("2027-03-01T11:00:00Z"), ZoneOffset.UTC)

    @Test
    fun theAgendaCountsVisitsAndTheReportAddsTicketsAndReasons() = runTest {
        val demo = DemoTurnos(clock)
        val day = LocalDate.of(2027, 3, 1)
        val agenda = demo.bookings(day)
        assertTrue(agenda.all { it.visitsBefore != null })
        val report = demo.report(day.minusDays(30), day.plusDays(30))
        assertEquals(7, report.weekdays.size)
        assertEquals(report.bookings - report.cancelled - report.expired, report.weekdays.sum())
        if (report.completed > 0) assertTrue((report.averageTicketMinor ?: 0) > 0)
        assertEquals(report.cancelled, report.cancelReasons.sumOf { it.count })
    }
}

/** The booking page marks the most booked service, in the demo. */
class DemoRound20Test {
    private val clock = Clock.fixed(Instant.parse("2027-03-01T11:00:00Z"), ZoneOffset.UTC)

    @Test
    fun atMostOneServiceIsTheMostBooked() = runTest {
        val demo = DemoTurnos(clock)
        val page = demo.business(demo.business().slug)
        assertTrue(page.services.count { it.popular } <= 1)
    }
}

/** Marking the day's finished bookings attended at once, in the demo. */
class DemoRound21Test {
    private val clock = Clock.fixed(Instant.parse("2027-03-01T23:00:00Z"), ZoneOffset.UTC)

    @Test
    fun theFinishedConfirmedBookingsAreMarkedAttended() = runTest {
        val demo = DemoTurnos(clock)
        val day = LocalDate.of(2027, 3, 1)
        val confirmed = demo.bookings(day).count { it.status == BookingStatus.CONFIRMED && !it.endsAt.isAfter(clock.instant()) }
        assertEquals(confirmed, demo.completePast(day))
        assertEquals(0, demo.bookings(day).count { it.status == BookingStatus.CONFIRMED && !it.endsAt.isAfter(clock.instant()) })
        assertEquals(0, demo.completePast(day))
    }

    @Test
    fun theDemoBusinessIsReadyToTakeBookings() = runTest {
        val demo = DemoTurnos(clock)
        val steps = com.fodorico.turnos.domain.SetupSteps.of(demo.services(), demo.resources(), onlinePaused = false)
        assertTrue(steps.done)
        assertEquals(3, steps.count)
        val paused = com.fodorico.turnos.domain.SetupSteps.of(demo.services(), demo.resources(), onlinePaused = true)
        assertFalse(paused.done)
        assertFalse(com.fodorico.turnos.domain.SetupSteps.of(emptyList(), demo.resources(), false).hasServices)
    }
}

/** Round 53 in the demo: the page's extras, the walk-in line, explore, tips and the visit times. */
class DemoRound53Test {
    private val zone = ZoneId.of("America/Argentina/Buenos_Aires")
    private val clock = Clock.fixed(Instant.parse("2027-03-01T11:00:00Z"), ZoneOffset.UTC)
    private val ana = CustomerInput("Ana Gómez", "+54 9 11 5555-0000")

    @Test
    fun thePageShowsAmenitiesNewsAndTheLine() = runTest {
        val demo = DemoTurnos(clock)
        val page = demo.business(DemoTurnos.SLUG)
        assertTrue(page.amenities.isNotEmpty())
        assertTrue(page.posts.isNotEmpty())
        assertTrue(page.queueEnabled)
    }

    @Test
    fun theLineKeepsOrderAndLeaving() = runTest {
        val demo = DemoTurnos(clock)
        val first = demo.joinQueue(DemoTurnos.SLUG, "Luis", "")
        val second = demo.joinQueue(DemoTurnos.SLUG, "Eva", "1155550000")
        assertEquals(0, demo.queuePlace(first).ahead)
        assertEquals(1, demo.queuePlace(second).ahead)
        assertEquals("left", demo.leaveQueue(first).status)
        assertEquals(0, demo.queuePlace(second).ahead)
    }

    @Test
    fun exploreFindsTheDemoBusiness() = runTest {
        val demo = DemoTurnos(clock)
        assertEquals(DemoTurnos.SLUG, demo.explore("corte").single().slug)
        assertTrue(demo.explore("zzz nada").isEmpty())
    }

    @Test
    fun earlierTipsAndForgetOnTheBooking() = runTest {
        val demo = DemoTurnos(clock)
        val page = demo.business(DemoTurnos.SLUG)
        val service = page.services.first { it.depositMinor == 0L }
        val day = LocalDate.of(2027, 3, 3)
        val slot = demo.availability(DemoTurnos.SLUG, service.id, day, null).first()
        val made = demo.book(DemoTurnos.SLUG, service.id, null, slot.startsAt, ana, "")
        assertFalse(made.booking.waitingEarlier)
        assertTrue(demo.toggleEarlier(made.token).waitingEarlier)
        assertFalse(demo.toggleEarlier(made.token).waitingEarlier)
        assertTrue(demo.forget(made.token).deletionRequested)
        val failed = runCatching { demo.tip(made.token, 50000) }.exceptionOrNull() as? TurnosException
        assertEquals("not_completed", failed?.code)
        assertEquals(1, made.booking.visitNumber)
    }

    @Test
    fun thePanelMarksStartAndFinish() = runTest {
        val demo = DemoTurnos(clock)
        val today = LocalDate.of(2027, 3, 1)
        val booking = demo.bookings(today).first { it.status == BookingStatus.CONFIRMED }
        val started = demo.startVisit(booking.id)
        assertTrue(started.startedAt != null)
        val done = demo.finishVisit(booking.id)
        assertEquals(BookingStatus.COMPLETED, done.status)
        assertTrue(done.finishedAt != null)
    }
}

class DemoRound54Test {
    private val clock = Clock.fixed(Instant.parse("2027-03-01T11:00:00Z"), ZoneOffset.UTC)
    private val ana = CustomerInput("Ana Gómez", "+54 9 11 5555-0000")

    @Test
    fun preferentialGoesFirstWithNumbers() = runTest {
        val demo = DemoTurnos(clock)
        val luis = demo.joinQueue(DemoTurnos.SLUG, "Luis", "")
        val elsa = demo.joinQueue(DemoTurnos.SLUG, "Elsa", "", preferential = true)
        assertEquals(0, demo.queuePlace(elsa).ahead)
        assertEquals(1, demo.queuePlace(luis).ahead)
        assertEquals(2, demo.queuePlace(elsa).number)
        assertTrue(demo.queuePlace(elsa).preferential)
        assertEquals(20, demo.queuePlace(luis).waitMinutes)
        assertEquals(listOf("Elsa", "Luis"), demo.queueToday().map { it.name })
        demo.queueCallNext()
        assertEquals("called", demo.queuePlace(elsa).status)
    }

    @Test
    fun plansMembershipAndOnTheWay() = runTest {
        val demo = DemoTurnos(clock)
        assertTrue(demo.business(DemoTurnos.SLUG).hasPlans)
        val plan = demo.plans(DemoTurnos.SLUG).single()
        assertEquals("Plan mensual", demo.joinPlan(DemoTurnos.SLUG, plan.id, ana))
        val again = runCatching { demo.joinPlan(DemoTurnos.SLUG, plan.id, ana) }.exceptionOrNull() as TurnosException
        assertEquals("already_member", again.code)
        val service = demo.business(DemoTurnos.SLUG).services.first { it.depositMinor == 0L }
        val slot = demo.availability(DemoTurnos.SLUG, service.id, LocalDate.of(2027, 3, 3), null).first()
        val made = demo.book(DemoTurnos.SLUG, service.id, null, slot.startsAt, ana, "")
        assertEquals("Plan mensual", made.booking.membershipName)
        assertEquals(1, made.booking.includedLeft)
        assertTrue(demo.clubFlags().members.isNotEmpty())
        assertTrue(demo.onTheWay(made.token).onTheWayAt != null)
        assertTrue(demo.myData(made.token).contains("Ana Gómez"))
        assertTrue(demo.popularTimes(DemoTurnos.SLUG).isNotEmpty())
    }
}

class DemoClubPanelTest {
    private val clock = Clock.fixed(Instant.parse("2027-03-01T11:00:00Z"), ZoneOffset.UTC)

    @Test
    fun plansAreSoldPausedAndEnded() = runTest {
        val demo = DemoTurnos(clock)
        val plan = demo.createPlan(PlanInput("Plan barba", "Dos barbas", 900_000, 10, 2, online = false))
        val customer = demo.customers().first()
        val sold = demo.sellMembership(customer.id, plan.id, CounterMethod.CASH)
        assertEquals("Plan barba", sold.planName)
        assertTrue(sold.includedLeft in 0..2)
        assertEquals(900_000, demo.otherIncome(LocalDate.of(2027, 3, 1)).single().amountMinor)
        assertTrue(customer.id in demo.clubFlags().members)
        assertTrue(demo.changeMembership(sold.id, MembershipAction.PAUSE).paused)
        demo.changeMembership(sold.id, MembershipAction.END)
        assertTrue(demo.memberships().none { it.id == sold.id })
        // Offline plans aren't on the booking page.
        assertTrue(demo.plans(DemoTurnos.SLUG).none { it.id == plan.id })
        val off = demo.updatePlan(plan.id, PlanInput("Plan barba", "", 900_000, 10, 2, online = true, active = false))
        assertFalse(off.active)
    }

    @Test
    fun feesArePaidOrForgiven() = runTest {
        val demo = DemoTurnos(clock)
        val first = demo.charges().single()
        assertEquals(first.amountMinor, demo.clubFlags().debts[first.customerId])
        demo.payCharge(first.id, CounterMethod.TRANSFER)
        assertTrue(demo.charges().isEmpty())
        assertEquals(1, demo.charges(pending = false).size)
        val report = demo.chargeReport(YearMonth.of(2027, 3))
        assertEquals(first.amountMinor, report.paidMinor)
        assertEquals(0, report.pendingMinor)
        val error = runCatching { demo.waiveCharge(first.id) }.exceptionOrNull() as TurnosException
        assertEquals("charge_closed", error.code)
    }

    @Test
    fun linksSuppliesAndShopping() = runTest {
        val demo = DemoTurnos(clock)
        val service = demo.services().first()
        val link = demo.createLink("Para Juan", service.id)
        assertTrue(link.code.startsWith("L"))
        assertEquals(listOf(link.id), demo.links().map { it.id })
        demo.deleteLink(link.id)
        assertTrue(demo.links().isEmpty())
        val dye = demo.createProduct("Tintura", 500_000, 2)
        val used = demo.setSupplies(service.id, listOf(dye.id to 2))
        assertEquals(200_000, used.single().costMinor)
        val margin = demo.margins().first { it.serviceId == service.id }
        assertEquals(service.priceMinor - 400_000, margin.marginMinor)
        assertEquals(4, demo.shoppingList().single().suggested)
    }

    @Test
    fun quotesClockAndTodos() = runTest {
        val demo = DemoTurnos(clock)
        val quote = demo.createPriceQuote(PriceQuoteInput("Ana", "", listOf(QuoteLine(null, "Color", 1_500_000), QuoteLine(null, "Corte", 1_200_000)), "", null))
        assertEquals(2_700_000, quote.totalMinor)
        demo.deletePriceQuote(quote.id)
        assertTrue(demo.priceQuotes().isEmpty())
        val shift = demo.clockInOut()
        assertEquals(null, shift.outAt)
        assertTrue(demo.clockMonth(YearMonth.of(2027, 3)).people.first().working)
        assertTrue(demo.clockInOut().outAt != null)
        val todo = demo.createTodo("Pedir tintura", LocalDate.of(2027, 3, 2), null)
        assertTrue(demo.setTodoDone(todo.id, true).doneAt != null)
        demo.deleteTodo(todo.id)
        assertTrue(demo.todos().isEmpty())
    }
}

class DemoClubReportsTest {
    private val clock = Clock.fixed(Instant.parse("2027-03-01T11:00:00Z"), ZoneOffset.UTC)

    @Test
    fun reportsAnswerOnTheDemo() = runTest {
        val demo = DemoTurnos(clock)
        val outlook = demo.outlook(YearMonth.of(2027, 3))
        assertEquals(outlook.earnedMinor + outlook.bookedAheadMinor, outlook.projectedMinor)
        assertEquals(12, demo.yearReport(2027).months.size)
        assertEquals(7, demo.freeHours().size)
        assertTrue(demo.lowDemand().isNotEmpty())
        assertTrue(demo.teamPay(YearMonth.of(2027, 3)).isNotEmpty())
        demo.atRisk()
        demo.noShowRates(NoShowsBy.HOUR)
        demo.revenueByHour()
    }

    @Test
    fun theLineIsRunFromThePanel() = runTest {
        val demo = DemoTurnos(clock)
        demo.addToQueue("Luis", "", false)
        demo.addToQueue("Eva", "", false)
        val (luis, eva) = demo.queueToday()
        demo.queueAction(eva.id, QueueAction.UP)
        assertEquals(listOf("Eva", "Luis"), demo.queueToday().map { it.name })
        demo.queueAction(luis.id, QueueAction.LEFT)
        assertEquals(1, demo.queueTool(QueueTool.CLOSE))
        val closed = runCatching { demo.addToQueue("Ana", "", false) }.exceptionOrNull() as TurnosException
        assertEquals("queue_closed", closed.code)
        demo.queueTool(QueueTool.OPEN)
        assertEquals(1, demo.queueReport().left)
    }

    @Test
    fun dayToolsAndTheCustomerCard() = runTest {
        val demo = DemoTurnos(clock)
        val service = demo.services().first()
        val slots = demo.findSlots(service.id, null, 3)
        assertEquals(3, slots.size)
        assertTrue(slots.all { it.startsAt > Instant.parse("2027-03-01T11:00:00Z") })
        val customer = demo.customers().first()
        val formula = demo.addFormula(customer.id, "7.1 + 20 vol")
        demo.addCustomerFile(customer.id, "ficha.pdf", "application/pdf", byteArrayOf(1, 2, 3))
        val club = demo.customerClub(customer.id)
        assertEquals(listOf(formula.id), club.formulas.map { it.id })
        assertEquals(1, club.files.size)
        val bad = runCatching { demo.addCustomerFile(customer.id, "x.exe", "application/octet-stream", byteArrayOf(1)) }.exceptionOrNull() as TurnosException
        assertEquals("invalid_file", bad.code)
        val cancelled = demo.closeRestOfDay("Corte de luz")
        assertTrue(demo.bookings(LocalDate.of(2027, 3, 1)).filter { it.startsAt > Instant.parse("2027-03-01T11:00:00Z") }.none { it.status.active })
        assertTrue(cancelled >= 0)
    }
}

class DemoOfficeTest {
    private val clock = Clock.fixed(Instant.parse("2027-03-01T11:00:00Z"), ZoneOffset.UTC)

    @Test
    fun customersInBulk() = runTest {
        val demo = DemoTurnos(clock)
        val ids = demo.customers().take(2).map { it.id }
        assertEquals(2, demo.tagCustomers(ids, "VIP"))
        assertEquals(2, demo.customerTags().first { it.tag == "VIP" }.count)
        assertEquals(2, demo.renameTag("VIP", "Oro"))
        val result = demo.importCustomers("nombre,telefono,email,etiquetas\nJuana Paz,+54 9 11 4444-1111,,Nueva\n,123,,\n")
        assertEquals(1, result.created)
        assertEquals(1, result.skipped.size)
        assertTrue(demo.exportContacts().contains("FN:Juana Paz"))
        assertEquals(500, demo.changeCredit(ids.first(), 500, "regalo"))
        val juana = demo.customers("Juana").single()
        demo.eraseCustomer(juana.id)
        assertTrue(demo.customers("Juana").isEmpty())
    }

    @Test
    fun bookingFixesAndWholeDays() = runTest {
        val demo = DemoTurnos(clock)
        val day = LocalDate.of(2027, 3, 1)
        val b = demo.bookings(day).first { it.status.active }
        assertTrue(demo.setFlag(b.id, true).flagged)
        assertEquals(listOf("color"), demo.setLabels(b.id, listOf("color", "")).labels)
        assertEquals(999_00, demo.changePrice(b.id, 999_00, "").priceMinor)
        val later = Instant.parse("2027-03-05T15:00:00Z")
        assertEquals(later, demo.proposeTime(b.id, later).proposedStartsAt)
        val cancelled = demo.cancelDay(day, "Duelo", close = true)
        assertTrue(cancelled.closed)
        assertTrue(demo.bookings(day).none { it.status.active })
    }

    @Test
    fun pricesCouponsAndAccount() = runTest {
        val demo = DemoTurnos(clock)
        val before = demo.services().first()
        val priced = demo.bulkPrices(10.0, "", 1, includeProfessionals = false)
        assertTrue(priced.services > 0)
        assertEquals(Math.round(before.priceMinor * 1.1), demo.services().first { it.id == before.id }.priceMinor)
        val ids = demo.services().map { it.id }.reversed()
        demo.reorderServices(ids)
        assertEquals(ids, demo.services().map { it.id })
        val codes = demo.couponBatch("ver", 3, CouponKind.PERCENT, 10, null)
        assertEquals(3, codes.map { it.code }.distinct().size)
        assertTrue(codes.all { it.code.startsWith("VER-") && it.maxUses == 1 })
        assertEquals(1, demo.importServices("nombre,minutos,precio\nPeinado,40,9000\n").created)
        val short = runCatching { demo.changePassword("x", "corta") }.exceptionOrNull() as TurnosException
        assertEquals("password_too_short", short.code)
        assertTrue(demo.exportBookings(LocalDate.of(2027, 3, 1), LocalDate.of(2027, 3, 31)).startsWith("fecha,"))
    }
}

class DemoVisitTest {
    private val clock = Clock.fixed(Instant.parse("2027-03-01T11:00:00Z"), ZoneOffset.UTC)
    private val ana = CustomerInput("Ana Gómez", "+54 9 11 5555-0000")

    @Test
    fun giftCardsAndPackagesAreBought() = runTest {
        val demo = DemoTurnos(clock)
        val bought = demo.buyGiftCard(DemoTurnos.SLUG, 2_000_000, ana, "Mamá", "Feliz día")
        val balance = demo.checkGiftCard(DemoTurnos.SLUG, bought.code)
        assertEquals(2_000_000, balance.balanceMinor)
        assertTrue(balance.usable)
        val pack = demo.createPackage(PackageInput("Bono 4 cortes", emptyList(), 4, 4_000_000, 60))
        val page = demo.business(DemoTurnos.SLUG)
        assertTrue(page.packages.any { it.id == pack.id })
        assertEquals(4, demo.buyPackage(DemoTurnos.SLUG, pack.id, ana).sessionsLeft)
    }

    @Test
    fun aLinkWorksOnce() = runTest {
        val demo = DemoTurnos(clock)
        val service = demo.services().first()
        val link = demo.createLink("Juan", service.id)
        assertEquals(service.id, demo.link(link.code).serviceId)
        val slot = demo.nextFreeDay(DemoTurnos.SLUG, service.id, null, null).slots.first()
        demo.book(DemoTurnos.SLUG, service.id, null, slot.startsAt, ana, "", emptyList(), BookingCodes(linkCode = link.code), 1, emptyList(), false)
        assertTrue(demo.link(link.code).used)
    }

    @Test
    fun theBookingTakesNotesLatenessAndPreferences() = runTest {
        val demo = DemoTurnos(clock)
        val service = demo.services().first()
        val slot = demo.nextFreeDay(DemoTurnos.SLUG, service.id, null, null).slots.first()
        val made = demo.book(DemoTurnos.SLUG, service.id, null, slot.startsAt, ana, "", emptyList(), BookingCodes(), 1, emptyList(), false)
        assertEquals("Traigo foto", demo.setBookingNote(made.token, "Traigo foto").note)
        assertEquals(10, demo.runningLate(made.token, 10).lateMinutes)
        assertTrue(demo.setMessagesOff(made.token, true).messagesOff)
        assertEquals("whatsapp", demo.setContactPreference(made.token, "whatsapp").contactPreference)
        assertEquals(1, demo.addBookingPhoto(made.token, "image/png", byteArrayOf(1, 2)).photos)
        assertTrue(demo.soonestByPro(DemoTurnos.SLUG, service.id).isNotEmpty())
        demo.recordView(DemoTurnos.SLUG)
        demo.otherBookings(made.token)
        assertTrue(demo.reviewsPage(DemoTurnos.SLUG, 0, ReviewSort.BEST, null).reviews.size <= 10)
    }
}

class DemoMoreSettingsTest {
    private val clock = Clock.fixed(Instant.parse("2027-03-01T11:00:00Z"), ZoneOffset.UTC)

    @Test
    fun settingsAreKeptAndChecked() = runTest {
        val demo = DemoTurnos(clock)
        assertEquals(20L, demo.moreSettings()["queue_minutes_each"])
        val after = demo.saveMoreSettings(mapOf("late_cancel_hours" to 24L, "walk_in_weekdays" to listOf(0L, 6L)))
        assertEquals(24L, after["late_cancel_hours"])
        assertEquals(listOf(0, 6), demo.business(DemoTurnos.SLUG).walkInWeekdays)
        val bad = runCatching { demo.saveMoreSettings(mapOf("late_cancel_hours" to 999L)) }.exceptionOrNull() as TurnosException
        assertEquals("invalid", bad.code)
    }
}

class DemoToolboxTest {
    private val zone = ZoneId.of("America/Argentina/Buenos_Aires")
    private val clock = Clock.fixed(Instant.parse("2027-03-01T11:00:00Z"), ZoneOffset.UTC)
    private val today = LocalDate.of(2027, 3, 1)
    private val ana = CustomerInput("Ana Gómez", "+54 9 11 5555-0000")

    private fun at(day: LocalDate, hour: Int): Instant = day.atTime(hour, 0).atZone(zone).toInstant()

    @Test
    fun pollsCountVotesAndClose() = runTest {
        val demo = DemoTurnos(clock)
        val day = today.plusDays(3)
        val poll = demo.createPoll("Clase especial", "", listOf(com.fodorico.turnos.domain.PollOptionInput(at(day, 10), 60), com.fodorico.turnos.domain.PollOptionInput(at(day, 18), 60, cap = 1)), null, null)
        demo.votePoll(poll.code, "Ana", listOf(com.fodorico.turnos.domain.PollPick(1)))
        demo.votePoll(poll.code, "Bruno", listOf(com.fodorico.turnos.domain.PollPick(0, maybe = true), com.fodorico.turnos.domain.PollPick(1)))
        val read = demo.polls().single()
        assertEquals(2, read.votes)
        assertEquals(2, read.options[1].yes)
        assertTrue(read.options[1].full)
        assertEquals(1, read.leader)
        val closed = demo.closePoll(poll.id, 1, block = true, tell = true)
        assertEquals(2, closed.told)
        assertEquals("poll_closed", (runCatching { demo.votePoll(poll.code, "Carla", emptyList()) }.exceptionOrNull() as TurnosException).code)
    }

    @Test
    fun stockMovesOrdersAndReport() = runTest {
        val demo = DemoTurnos(clock)
        val gel = demo.createProduct("Gel", 500_000, 2)
        val loss = demo.adjustStock(gel.id, -1, null, com.fodorico.turnos.domain.StockReason.LOSS, "Se cayó")
        assertEquals(-1, loss.change)
        assertEquals(1, demo.products().first { it.id == gel.id }.stock)
        val count = demo.adjustStock(gel.id, null, 4, com.fodorico.turnos.domain.StockReason.OTHER, "")
        assertEquals("count", count.reason)
        assertEquals(3, count.change)
        val order = demo.createOrder("Distribuidora", "", "", listOf(com.fodorico.turnos.domain.OrderLineInput(gel.id, 6, 200_000)))
        assertEquals(1_200_000, order.totalMinor)
        assertTrue(demo.sendOrder(order.id).message.contains("6 x Gel"))
        demo.receiveOrder(order.id)
        assertEquals(10, demo.products().first { it.id == gel.id }.stock)
        assertEquals("already_received", (runCatching { demo.receiveOrder(order.id) }.exceptionOrNull() as TurnosException).code)
        assertEquals(3, demo.stockMoves(gel.id).size)
        assertTrue(demo.stockReport().lossesMinor > 0)
    }

    @Test
    fun payLinksAndChecklist() = runTest {
        val demo = DemoTurnos(clock)
        val link = demo.createPayLink("Seña del curso", 1_000_000, null, today.plusDays(5))
        assertEquals("open", link.status)
        assertEquals("paid", demo.payPayLink(link.code, "Ana").status)
        assertEquals("already_paid", (runCatching { demo.deletePayLink(link.id) }.exceptionOrNull() as TurnosException).code)
        val item = demo.addChecklistItem("Barrer la vereda", "open")
        assertTrue(demo.tickChecklist(item.id, today, true).done)
        assertEquals(1, demo.checklistHistory(7).first().done)
        assertTrue(demo.checklist(today.plusDays(1)).none { it.done })
    }

    @Test
    fun pencilOverbookRestoreAndRefund() = runTest {
        val demo = DemoTurnos(clock)
        val service = demo.services().first()
        val resource = service.resourceIds.first()
        val slot = demo.nextFreeDay(DemoTurnos.SLUG, service.id, null, null).slots.first()
        val pencil = demo.bookSpecial(service.id, resource, slot.startsAt, ana, "", tentative = true, overbook = false)
        assertTrue(pencil.tentativeUntil != null)
        assertEquals(null, demo.confirmPencil(pencil.id).tentativeUntil)
        assertEquals("overbook_off", (runCatching { demo.bookSpecial(service.id, resource, slot.startsAt, ana, "", false, true) }.exceptionOrNull() as TurnosException).code)
        demo.saveMoreSettings(mapOf("overbook_daily" to 1L))
        val extra = demo.bookSpecial(service.id, resource, slot.startsAt, CustomerInput("Bruno Díaz", "+54 9 11 4444-0000"), "", false, true)
        assertTrue(extra.overbooked)
        assertEquals("overbook_full", (runCatching { demo.bookSpecial(service.id, resource, slot.startsAt, ana, "", false, true) }.exceptionOrNull() as TurnosException).code)
        demo.setStatus(pencil.id, BookingStatus.CANCELLED, null, null, "")
        assertEquals(BookingStatus.CONFIRMED, demo.restoreBooking(pencil.id).status)
        assertTrue(demo.bookingHistory(pencil.id).isNotEmpty())
        assertEquals("too_much", (runCatching { demo.refundPart(pencil.id, 100) }.exceptionOrNull() as TurnosException).code)
    }

    @Test
    fun customerExtrasSearchAndBudget() = runTest {
        val demo = DemoTurnos(clock)
        val service = demo.services().first()
        val slot = demo.nextFreeDay(DemoTurnos.SLUG, service.id, null, null).slots.first()
        val made = demo.book(service.id, service.resourceIds.first(), slot.startsAt, ana, "")
        val kid = demo.book(service.id, service.resourceIds.first(), slot.startsAt.plusSeconds(7200), CustomerInput("Leo Gómez", "+54 9 11 3333-0000"), "")
        demo.setFamily(kid.customer.id, made.customer.id)
        val extras = demo.customerExtras(made.customer.id)
        assertEquals("Leo Gómez", extras.family.single().fullName)
        demo.setServicePref(made.customer.id, service.id, 45, null, "")
        assertEquals(45, demo.customerExtras(made.customer.id).prefs.single().durationMinutes)
        assertEquals(null, demo.setServicePref(made.customer.id, service.id, null, null, ""))
        assertTrue(demo.search("Gómez").any { it.kind == "customer" })
        assertEquals(1, demo.setBudget("Insumos", 5_000_000).size)
        assertEquals(0, demo.setBudget("Insumos", 0).size)
        demo.saveMoreSettings(mapOf("tier_silver_minor" to 1L, "tier_silver_percent" to 5L))
        demo.setStatus(made.id, BookingStatus.COMPLETED, null, null, "")
        assertEquals("silver", demo.customerExtras(made.customer.id).tier)
    }
}

class DemoGrowthTest {
    private val zone = ZoneId.of("America/Argentina/Buenos_Aires")
    private val clock = Clock.fixed(Instant.parse("2027-03-01T11:00:00Z"), ZoneOffset.UTC)
    private val tomorrow = LocalDate.of(2027, 3, 2)
    private val ana = CustomerInput("Ana Gómez", "+54 9 11 5555-0000")

    private fun at(hour: Int): Instant = tomorrow.atTime(hour, 0).atZone(zone).toInstant()

    @Test
    fun pointsAreEarnedRedeemedAndUndone() = runTest {
        val demo = DemoTurnos(clock)
        demo.saveMoreSettings(mapOf("points_per_thousand" to 10L, "point_value_minor" to 1_000L))
        val barba = demo.services().first { it.name == "Barba" }
        val made = demo.book(DemoTurnos.SLUG, barba.id, null, at(15), ana, "")
        val booking = demo.bookings(tomorrow).single()
        demo.setStatus(booking.id, BookingStatus.COMPLETED)
        val earned = com.fodorico.turnos.domain.Points.earned(booking.priceMinor, 10)
        assertTrue(earned > 0)
        assertEquals(earned, demo.customerPoints(booking.customer.id).points)
        val mine = demo.myBooking(made.token)
        assertEquals(earned, mine.points)
        assertTrue(mine.canRedeemPoints)
        val after = demo.redeemMyPoints(made.token)
        assertEquals(0, after.points)
        assertEquals(earned * 1_000L, after.creditMinorLeft)
        assertEquals("cant_redeem", (runCatching { demo.redeemMyPoints(made.token) }.exceptionOrNull() as TurnosException).code)
        val adjusted = demo.adjustPoints(booking.customer.id, 50, "Bienvenida")
        assertEquals(50, adjusted.points)
        assertEquals("adjust", adjusted.entries.first().reason)
        val report = demo.pointsReport()
        assertEquals(50, report.outstanding)
        assertEquals(earned, report.redeemed)
    }

    @Test
    fun branchesPlaceTheTeamAndShowOnTheBooking() = runTest {
        val demo = DemoTurnos(clock)
        val palermo = demo.createLocation(com.fodorico.turnos.domain.LocationInput("Palermo", "Honduras 4000", note = "Timbre 2"))
        val barba = demo.services().first { it.name == "Barba" }
        val resource = barba.resourceIds.first()
        demo.setResourceLocation(resource, palermo.id)
        assertEquals(palermo.id, demo.resources().first { it.id == resource }.locationId)
        assertEquals(1, demo.locations().single().resources)
        val made = demo.book(DemoTurnos.SLUG, barba.id, resource, at(16), ana, "")
        assertEquals("Palermo", made.booking.locationName)
        assertEquals("Honduras 4000", demo.myBooking(made.token).locationAddress)
        demo.deleteLocation(palermo.id)
        assertEquals(null, demo.resources().first { it.id == resource }.locationId)
        assertEquals("location_not_found", (runCatching { demo.setResourceLocation(resource, palermo.id) }.exceptionOrNull() as TurnosException).code)
    }

    @Test
    fun keysWebhooksAndEmbed() = runTest {
        val demo = DemoTurnos(clock)
        val key = demo.createApiKey("Mi web")
        assertTrue(key.key.startsWith("tk_"))
        assertEquals("", demo.apiKeys().single().key)
        demo.revokeApiKey(key.id)
        assertNotNull(demo.apiKeys().single().revokedAt)
        assertEquals("invalid_url", (runCatching { demo.createWebhook("http://x.com", listOf("booking.created")) }.exceptionOrNull() as TurnosException).code)
        val hook = demo.createWebhook("https://ejemplo.com/hook", listOf("booking.created"))
        val barba = demo.services().first { it.name == "Barba" }
        demo.book(DemoTurnos.SLUG, barba.id, null, at(17), ana, "")
        demo.testWebhook(hook.id)
        assertEquals(2, demo.webhooks().single().deliveries)
        assertEquals(listOf("test", "booking.created").sorted(), demo.webhookDeliveries(hook.id).map { it.event }.sorted())
        assertTrue(demo.embedCode().iframe.contains("/embed/${DemoTurnos.SLUG}"))
    }

    @Test
    fun questionKindsCheckTheAnswer() {
        val choice = com.fodorico.turnos.domain.Question("¿Largo?", true, "choice", listOf("Corto", "Largo"))
        assertTrue(choice.accepts("Corto"))
        assertTrue(!choice.accepts("Mediano"))
        assertTrue(com.fodorico.turnos.domain.Question("¿Fumás?", kind = "yes_no").accepts("No"))
        assertTrue(!com.fodorico.turnos.domain.Question("¿Edad?", kind = "number").accepts("diez"))
        assertTrue(!com.fodorico.turnos.domain.Question("¿Primera vez?", required = true, newOnly = true).mustAnswer)
    }
}

class DemoFlowsTest {
    private val zone = ZoneId.of("America/Argentina/Buenos_Aires")
    private val clock = Clock.fixed(Instant.parse("2027-03-01T11:00:00Z"), ZoneOffset.UTC)
    private val tomorrow = LocalDate.of(2027, 3, 2)
    private val ana = CustomerInput("Ana Gómez", "+54 9 11 5555-0000")

    private fun at(hour: Int): Instant = tomorrow.atTime(hour, 0).atZone(zone).toInstant()

    @Test
    fun automationsMessageTagAndGivePoints() = runTest {
        val demo = DemoTurnos(clock)
        assertEquals("does_nothing", (runCatching { demo.saveAutomation(com.fodorico.turnos.domain.Automation(0, "Vacía", "booking.completed")) }.exceptionOrNull() as TurnosException).code)
        demo.saveAutomation(com.fodorico.turnos.domain.Flows.TEMPLATES[0].copy(addTag = "Cuidados"))
        demo.saveAutomation(com.fodorico.turnos.domain.Automation(0, "Bienvenida", "first_visit", givePoints = 20))
        val barba = demo.services().first { it.name == "Barba" }
        demo.book(DemoTurnos.SLUG, barba.id, null, at(15), ana, "")
        val booking = demo.bookings(tomorrow).single()
        demo.setStatus(booking.id, BookingStatus.COMPLETED)
        val rules = demo.automations()
        assertEquals(listOf(1, 1), rules.map { it.runs })
        assertTrue("Cuidados" in demo.customer(booking.customer.id).tags)
        assertEquals(20, demo.customerPoints(booking.customer.id).points)
        demo.book(DemoTurnos.SLUG, barba.id, null, at(17), ana, "")
        demo.setStatus(demo.bookings(tomorrow).first { it.id != booking.id }.id, BookingStatus.COMPLETED)
        assertEquals(listOf(2, 1), demo.automations().map { it.runs })
    }

    @Test
    fun formsGoWithTheBookingAndAreFilledOnce() = runTest {
        val demo = DemoTurnos(clock)
        val barba = demo.services().first { it.name == "Barba" }
        val bad = com.fodorico.turnos.domain.IntakeForm(0, "Ficha", fields = listOf(com.fodorico.turnos.domain.Question("¿Tipo?", kind = "choice", options = listOf("A"))))
        assertEquals("invalid_options", (runCatching { demo.saveIntakeForm(bad) }.exceptionOrNull() as TurnosException).code)
        val form = demo.saveIntakeForm(
            com.fodorico.turnos.domain.IntakeForm(0, "Ficha de salud", fields = listOf(com.fodorico.turnos.domain.Question("¿Alergias?", true, "yes_no")), serviceIds = listOf(barba.id), askName = true),
        )
        val made = demo.book(DemoTurnos.SLUG, barba.id, null, at(15), ana, "")
        val pending = demo.myBooking(made.token).pendingForms.single()
        assertEquals("Ficha de salud", pending.name)
        assertEquals("missing_name", (runCatching { demo.fillDemoForm(pending.url, listOf("Sí"), "") }.exceptionOrNull() as TurnosException).code)
        assertEquals("invalid_answer", (runCatching { demo.fillDemoForm(pending.url, listOf("Tal vez"), "Ana") }.exceptionOrNull() as TurnosException).code)
        val filled = demo.fillDemoForm(pending.url, listOf("Sí"), "Ana Gómez")
        assertEquals("Sí", filled.answers.single().answer)
        assertTrue(demo.myBooking(made.token).pendingForms.isEmpty())
        demo.book(DemoTurnos.SLUG, barba.id, null, at(17), ana, "")
        assertEquals(1, demo.formRequests(formId = form.id).size)
        assertEquals(1, demo.intakeForms().single().filled)
        demo.sendIntakeForm(form.id, filled.customerId)
        assertEquals(2, demo.formRequests(customerId = filled.customerId).size)
    }
}

class DemoFinderTest {
    private val clock = Clock.fixed(Instant.parse("2027-03-01T11:00:00Z"), ZoneOffset.UTC)

    @Test
    fun theGuideNarrowsAndShowsOnlyPageServices() = runTest {
        val demo = DemoTurnos(clock)
        val all = demo.services().filter { it.active && it.online }
        val a = all[0].id
        val b = all[1].id
        val step = { q: String, x: List<Int>, y: List<Int> ->
            com.fodorico.turnos.domain.FinderStep(q, listOf(com.fodorico.turnos.domain.FinderAnswer("Uno", x), com.fodorico.turnos.domain.FinderAnswer("Dos", y)))
        }
        assertEquals("invalid", (runCatching { demo.saveFinder(listOf(com.fodorico.turnos.domain.FinderStep("Sola", listOf(com.fodorico.turnos.domain.FinderAnswer("Uno", listOf(a)))))) }.exceptionOrNull() as TurnosException).code)
        demo.saveFinder(listOf(step("¿Qué buscás?", listOf(a, b), listOf(b)), step("¿Apurado?", listOf(a), listOf(999))).take(1))
        val page = demo.business(DemoTurnos.SLUG).finder
        assertEquals(1, page.size)
        val first = com.fodorico.turnos.domain.Finder.narrow(null, page[0].answers[0])
        assertEquals(listOf(a, b), first)
        assertEquals(listOf(b), com.fodorico.turnos.domain.Finder.narrow(first, page[0].answers[1]))
        // An answer that matches nothing left keeps its own services.
        assertEquals(listOf(a), com.fodorico.turnos.domain.Finder.narrow(listOf(b), com.fodorico.turnos.domain.FinderAnswer("x", listOf(a))))
        val trimmed = com.fodorico.turnos.domain.Finder.forPage(listOf(step("Q", listOf(a), listOf(999))), setOf(a, b))
        assertTrue(trimmed.isEmpty())
    }
}

class DemoCombosTest {
    private val clock = Clock.fixed(Instant.parse("2027-03-01T11:00:00Z"), ZoneOffset.UTC)

    @Test
    fun aComboAddsUpItsServices() = runTest {
        val demo = DemoTurnos(clock)
        val corte = demo.services().first { it.name == "Corte" }
        val barba = demo.services().first { it.name == "Barba" }
        assertEquals("same_service", (runCatching { demo.makeCombo("", listOf(corte.id, corte.id), 0) }.exceptionOrNull() as TurnosException).code)
        val combo = demo.makeCombo("", listOf(corte.id, barba.id), 10)
        assertEquals("Corte + Barba", combo.name)
        assertEquals(corte.durationMinutes + barba.durationMinutes + corte.bufferMinutes, combo.durationMinutes)
        assertEquals(com.fodorico.turnos.domain.Combos.price(listOf(corte.priceMinor, barba.priceMinor), 10), combo.priceMinor)
        assertTrue(combo.resourceIds.isNotEmpty())
        assertEquals(listOf(2), com.fodorico.turnos.domain.Combos.commonResources(listOf(listOf(1, 2), listOf(2, 3))))
    }

    @Test
    fun raisesAreScheduledAndRoundToWholeUnits() = runTest {
        val demo = DemoTurnos(clock)
        assertEquals("past_date", (runCatching { demo.schedulePrices(10.0, "", 100, true, LocalDate.of(2027, 3, 1)) }.exceptionOrNull() as TurnosException).code)
        val s = demo.schedulePrices(10.0, "", 100, true, LocalDate.of(2027, 3, 10))
        assertEquals(1, demo.priceSchedules().size)
        demo.deletePriceSchedule(s.id)
        assertTrue(demo.priceSchedules().isEmpty())
        demo.bulkPrices(7.0, "", 100, includeProfessionals = false)
        assertTrue(demo.services().all { it.priceMinor % 10_000 == 0L })
    }
}

class PriceListTest {
    @Test
    fun theListGroupsByCategoryAndAsksWhenThereIsNoPrice() = runTest {
        val demo = DemoTurnos(Clock.fixed(Instant.parse("2027-03-01T11:00:00Z"), ZoneOffset.UTC))
        val text = com.fodorico.turnos.domain.PriceList.text("Peluquería", demo.services(), "ARS", "https://ejemplo.com/peluqueria")
        assertTrue(text.startsWith("Lista de precios de Peluquería"))
        assertTrue(text.contains("- Corte: "))
        assertTrue(text.endsWith("Reservá en https://ejemplo.com/peluqueria"))
        val free = com.fodorico.turnos.domain.PriceList.text("X", listOf(demo.services().first().copy(priceMinor = 0)), "ARS", null)
        assertTrue(free.contains("Consultar"))
    }
}

class DemoDelayTest {
    @Test
    fun aDelayIsForTodayAndCanBeTold() = runTest {
        val demo = DemoTurnos(Clock.fixed(Instant.parse("2027-03-01T11:00:00Z"), ZoneOffset.UTC))
        assertEquals(0, demo.delayToday())
        assertEquals("invalid", (runCatching { demo.setDelayToday(300, false) }.exceptionOrNull() as TurnosException).code)
        val told = demo.setDelayToday(20, tell = true)
        assertTrue(told >= 0)
        assertEquals(20, demo.delayToday())
        assertEquals(20, demo.business(demo.business().slug).delayMinutes)
        assertEquals(0, demo.setDelayToday(0, tell = true))
        assertEquals(0, demo.delayToday())
    }
}
