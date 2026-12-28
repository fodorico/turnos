package com.fodorico.turnos.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Duration
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId

/** The same cases as the server's tests/test_availability.py, so both sides agree. */
class AvailabilityTest {
    private val zone = ZoneId.of("America/Argentina/Buenos_Aires")
    private val day = LocalDate.of(2027, 3, 1)
    private val far = Availability.Window(Instant.parse("2000-01-01T00:00:00Z"), LocalDate.of(2100, 1, 1))

    private fun local(hour: Int, minute: Int = 0): Instant = day.atTime(hour, minute).atZone(zone).toInstant()

    private fun starts(
        hours: List<HoursRange> = listOf(HoursRange(0, LocalTime.of(9, 0), LocalTime.of(12, 0))),
        busy: List<Pair<Instant, Instant>> = emptyList(),
        window: Availability.Window = far,
    ) = Availability.freeStarts(day, zone, hours, busy, Duration.ofMinutes(60), Duration.ofMinutes(30), window)

    @Test
    fun startsEveryStepWhileTheBookingFits() {
        assertEquals(listOf(local(9), local(9, 30), local(10), local(10, 30), local(11)), starts())
    }

    @Test
    fun aBusyStretchTakesOutEveryStartThatOverlapsIt() {
        assertEquals(listOf(local(9), local(10, 30), local(11)), starts(busy = listOf(local(10) to local(10, 30))))
    }

    @Test
    fun severalRangesInADay() {
        val hours = listOf(HoursRange(0, LocalTime.of(9, 0), LocalTime.of(10, 0)), HoursRange(0, LocalTime.of(15, 0), LocalTime.of(16, 30)))
        assertEquals(listOf(local(9), local(15), local(15, 30)), starts(hours = hours))
    }

    @Test
    fun nothingBeforeTheNoticeOrAfterTheLastDay() {
        assertEquals(listOf(local(10, 30), local(11)), starts(window = Availability.Window(local(10, 15), day)))
        assertEquals(emptyList<Instant>(), starts(window = Availability.Window(far.earliest, day.minusDays(1))))
    }

    @Test
    fun mondayIsZero() {
        assertEquals(0, Availability.weekday(day))
    }
}

class DepositsTest {
    @Test
    fun percentRoundsHalfUpAndFixedNeverPassesThePrice() {
        assertEquals(300_000, Deposits.of(1_000_000, DepositKind.PERCENT, 30))
        assertEquals(1, Deposits.of(5, DepositKind.PERCENT, 10))
        assertEquals(1_000_000, Deposits.of(1_000_000, DepositKind.FIXED, 5_000_000))
        assertEquals(0, Deposits.of(1_000_000, DepositKind.NONE, 30))
    }
}

class MoneyTest {
    @Test
    fun pesosWithoutCentsUnlessThereAreSome() {
        val tenThousand = Money.format(1_000_000, "ARS")
        assertTrue(tenThousand, tenThousand.startsWith("$") && tenThousand.endsWith("10.000"))
        assertTrue(Money.format(123_450, "ARS").endsWith("1.234,50"))
    }

    @Test
    fun readsWhatPeopleType() {
        assertEquals(1_000_000L, Money.parse("10000", "ARS"))
        assertEquals(1_000_000L, Money.parse("10.000", "ARS"))
        assertEquals(123_450L, Money.parse("1.234,5", "ARS"))
        assertNull(Money.parse("diez", "ARS"))
        assertNull(Money.parse("-5", "ARS"))
    }
}

class LinksTest {
    @Test
    fun aSlugFromALinkOrTyped() {
        assertEquals("peluqueria-dona-rosa", Links.slug("https://turnos.example.com/peluqueria-dona-rosa/"))
        assertEquals("demo", Links.slug(" Demo "))
        assertNull(Links.slug("a"))
    }

    @Test
    fun theSimulatedCheckoutIsShownInTheApp() {
        assertEquals("abc", Links.mockPaymentReference("http://localhost:5173/pagar/abc?volver=x"))
        assertEquals("abc", Links.mockPaymentReference("demo://pagar/abc"))
        assertNull(Links.mockPaymentReference("https://www.mercadopago.com.ar/checkout/v1/redirect?pref_id=1"))
    }
}

class TransitionsTest {
    @Test
    fun followsTheServersSteps() {
        assertTrue(Transitions.can(BookingStatus.PENDING_DEPOSIT, BookingStatus.CONFIRMED))
        assertTrue(Transitions.can(BookingStatus.COMPLETED, BookingStatus.NO_SHOW))
        assertFalse(Transitions.can(BookingStatus.COMPLETED, BookingStatus.CONFIRMED))
        assertTrue(Transitions.from(BookingStatus.EXPIRED).isEmpty())
    }
}

class ContactTest {
    @Test
    fun whatsappAndInstagramLinks() {
        assertEquals("https://wa.me/5491155550000", Contact.whatsappUrl("+54 9 11 5555-0000"))
        assertNull(Contact.whatsappUrl(""))
        assertEquals("https://www.instagram.com/donarosa/", Contact.instagramUrl("@donarosa"))
        assertNull(Contact.instagramUrl("no válido"))
    }
}

class TagsTest {
    @Test
    fun tagsAreTrimmedWithoutEmptiesOrRepeats() {
        assertEquals(listOf("VIP", "frecuente"), Tags.parse(" VIP, frecuente ,, VIP"))
        assertEquals(emptyList<String>(), Tags.parse(" , "))
        assertEquals(10, Tags.parse((1..15).joinToString(",") { "t$it" }).size)
        assertEquals(30, Tags.parse("x".repeat(40)).single().length)
    }
}

class OccupancyTest {
    private val nine = Instant.parse("2027-03-02T12:00:00Z")
    private fun plus(minutes: Long): Instant = nine.plus(Duration.ofMinutes(minutes))

    @Test
    fun blockedStretchesComeOutOfWorkingTime() {
        assertEquals(240, Occupancy.openMinutes(nine, plus(240), emptyList()))
        assertEquals(180, Occupancy.openMinutes(nine, plus(240), listOf(plus(60) to plus(120))))
        assertEquals(0, Occupancy.openMinutes(nine, plus(240), listOf(plus(-60) to plus(300))))
        assertEquals(120, Occupancy.openMinutes(nine, plus(240), listOf(plus(-60) to plus(60), plus(180) to plus(500))))
    }

    @Test
    fun theRatioIsCappedAndRounded() {
        assertEquals(0.5, Occupancy.ratio(120, 240))
        assertEquals(1.0, Occupancy.ratio(300, 240))
        assertEquals(0.333, Occupancy.ratio(1, 3))
        assertNull(Occupancy.ratio(10, 0))
    }
}

class PricingTest {
    private val zone = ZoneId.of("America/Argentina/Buenos_Aires")

    @Test
    fun adjustmentRoundsLikeTheServer() {
        assertEquals(-240_000, Pricing.adjustment(1_200_000, -20))
        assertEquals(1, Pricing.adjustment(5, 10))
        assertEquals(-1, Pricing.adjustment(5, -10))
        assertEquals(0, Pricing.adjustment(1_000, null))
    }

    @Test
    fun aServicesOwnRuleComesFirst() {
        val all = PriceRule(1, "Mañanas", null, listOf(1), LocalTime.of(9, 0), LocalTime.of(12, 0), -20)
        val own = PriceRule(2, "Corte temprano", 7, listOf(1), LocalTime.of(9, 0), LocalTime.of(10, 0), 10)
        val tuesdayNine = LocalDate.of(2027, 3, 2).atTime(9, 30).atZone(zone).toInstant()
        val tuesdayEleven = LocalDate.of(2027, 3, 2).atTime(11, 0).atZone(zone).toInstant()
        val tuesdayNoon = LocalDate.of(2027, 3, 2).atTime(12, 0).atZone(zone).toInstant()
        assertEquals(own, Pricing.ruleAt(listOf(all, own), 7, zone, tuesdayNine))
        assertEquals(all, Pricing.ruleAt(listOf(all, own), 8, zone, tuesdayNine))
        assertEquals(all, Pricing.ruleAt(listOf(all, own), 7, zone, tuesdayEleven))
        assertNull(Pricing.ruleAt(listOf(all, own), 7, zone, tuesdayNoon))
        assertNull(Pricing.ruleAt(listOf(all.copy(active = false)), 7, zone, tuesdayEleven))
        assertEquals("invalid_percent", Pricing.validate(PriceRuleInput("X", null, listOf(0), LocalTime.of(9, 0), LocalTime.of(10, 0), 0)))
    }
}

class ReceiptsTest {
    @Test
    fun theTextHasTheLinesAndWhatIsLeftToPay() {
        val zone = ZoneId.of("America/Argentina/Buenos_Aires")
        val receipt = Receipt(
            number = "1-000007", issuedAt = Instant.parse("2027-03-01T12:00:00Z"),
            businessName = "Peluquería Rosa", businessAddress = "Av. Siempre Viva 742", businessPhone = "",
            customerName = "Ana Gómez", customerPhone = "+5491155550000",
            serviceName = "Corte", resourceName = "Rosa",
            startsAt = LocalDate.of(2027, 3, 2).atTime(9, 0).atZone(zone).toInstant(),
            endsAt = LocalDate.of(2027, 3, 2).atTime(9, 30).atZone(zone).toInstant(),
            timezone = zone, status = BookingStatus.CONFIRMED, seats = 1, currency = "ARS",
            lines = listOf(ReceiptLine("Corte", 1_200_000), ReceiptLine("Cupón X", -120_000)),
            priceMinor = 1_080_000, paidOnlineMinor = 324_000, giftCardMinor = 0, paidWithPackage = false,
            dueMinor = 756_000, refundDue = false,
        )
        val text = Receipts.text(receipt)
        assertTrue(text.startsWith("Peluquería Rosa\nAv. Siempre Viva 742\nComprobante 1-000007"))
        assertTrue("Cupón X: -" in text)
        assertTrue("Total: ${Money.format(1_080_000, "ARS")}" in text)
        assertTrue("A pagar en el local: ${Money.format(756_000, "ARS")}" in text)
        assertTrue(text.endsWith("No es una factura."))
    }

    @Test
    fun openingHoursJoinWhereTheyOverlapOrTouch() {
        val t = { h: Int -> java.time.LocalTime.of(h, 0) }
        val joined = OpeningHours.join(
            listOf(
                HoursRange(0, t(15), t(19)),
                HoursRange(0, t(9), t(13)),
                HoursRange(0, t(12), t(14)),
                HoursRange(1, t(10), t(12)),
                HoursRange(1, t(12), t(18)),
            ),
        )
        assertEquals(listOf(HoursRange(0, t(9), t(14)), HoursRange(0, t(15), t(19)), HoursRange(1, t(10), t(18))), joined)
    }

    @Test
    fun theMapLinkSearchesTheAddress() {
        assertEquals("https://www.google.com/maps/search/?api=1&query=Av.%20Corrientes%201234%2C%20CABA", Contact.mapsUrl(" Av. Corrientes 1234, CABA "))
        assertNull(Contact.mapsUrl("  "))
    }

    @Test
    fun servicesAddUpByCategory() {
        val rows = listOf(
            ServiceReport(1, "Corte", 3, 2, 200),
            ServiceReport(2, "Color", 1, 1, 500),
            ServiceReport(3, "Brushing", 2, 2, 100),
            ServiceReport(4, "Otro", 1, 0, 0),
        )
        val names = mapOf(1 to "Cortes", 2 to "Color", 3 to "Cortes", 4 to "")
        assertEquals(
            listOf(CategoryReport("Color", 1, 1, 500), CategoryReport("Cortes", 5, 4, 300), CategoryReport("", 1, 0, 0)),
            CategoryReport.of(rows) { names.getValue(it) },
        )
        assertEquals(emptyList<CategoryReport>(), CategoryReport.of(rows) { "" })
    }

    @Test
    fun theOpeningHoursSayWhetherItsOpenNow() {
        val hours = listOf(HoursRange(0, LocalTime.of(9, 0), LocalTime.of(13, 0)), HoursRange(0, LocalTime.of(15, 0), LocalTime.of(19, 0)))
        assertTrue(OpeningHours.openAt(hours, 0, LocalTime.of(9, 0)))
        assertFalse(OpeningHours.openAt(hours, 0, LocalTime.of(13, 0)))
        assertTrue(OpeningHours.openAt(hours, 0, LocalTime.of(18, 59)))
        assertFalse(OpeningHours.openAt(hours, 1, LocalTime.of(10, 0)))
    }

    @Test
    fun aServiceIsFoundByAnyOfItsWordsWithoutAccents() {
        val service = PublicService(1, "Corte y peinado", "Lavado y brushing", 45, priceMinor = 100, depositMinor = 0, resources = emptyList(), category = "Peluquería")
        assertTrue(ServiceSearch.matches(service, "CORTE"))
        assertTrue(ServiceSearch.matches(service, "peluqueria corte"))
        assertTrue(ServiceSearch.matches(service, "  "))
        assertFalse(ServiceSearch.matches(service, "barba"))
    }

    @Test
    fun aServiceIsFoundByItsHiddenKeywordsToo() {
        val service = PublicService(1, "Color", "", 60, priceMinor = 100, depositMinor = 0, resources = emptyList(), keywords = "tintura mechas")
        assertTrue(ServiceSearch.matches(service, "mechas"))
        assertFalse(ServiceSearch.matches(service, "barba"))
    }
}

class TodaySummaryTest {
    private val now = Instant.parse("2027-03-01T14:00:00Z")

    private fun booking(id: Int, hour: Int, status: BookingStatus) = Booking(
        id, status, 1, "Corte", 1, "Rosa", Customer(id, "Cliente $id", "1155550000", null),
        Instant.parse("2027-03-01T%02d:00:00Z".format(hour)), Instant.parse("2027-03-01T%02d:00:00Z".format(hour + 1)),
        100_000, 0, "ARS", false, false, null, "", null, true,
    )

    @Test
    fun countsWhatsStillOnAndSaysWhoComesNext() {
        val summary = TodaySummary.of(
            listOf(
                booking(1, 12, BookingStatus.COMPLETED),
                booking(2, 13, BookingStatus.CANCELLED),
                booking(3, 16, BookingStatus.CONFIRMED),
                booking(4, 15, BookingStatus.PENDING_DEPOSIT),
                booking(5, 11, BookingStatus.NO_SHOW),
            ),
            now,
        )
        assertEquals(3, summary.count)
        assertEquals(4, summary.next?.id)
    }

    @Test
    fun nobodyNextOnceTheDayIsDone() {
        assertNull(TodaySummary.of(listOf(booking(1, 9, BookingStatus.COMPLETED)), now).next)
    }
}

/** What round 17 adds: amounts typed back, quick replies filled in and the cash count. */
class Round17DomainTest {
    @Test
    fun amountsGoBackToWhatPeopleType() {
        assertEquals("10000", Money.input(1_000_000, "ARS"))
        assertEquals("1234,5", Money.input(123_450, "ARS"))
        assertEquals(123_450L, Money.parse(Money.input(123_450, "ARS"), "ARS"))
    }

    @Test
    fun aQuickReplyTakesTheBookingsDetails() {
        assertEquals(
            "Hola Ana, te esperamos el lunes 1/3 a las 10:00.",
            Contact.fillQuickReply("Hola {nombre}, te esperamos el {dia} a las {hora}.", " Ana Gómez", "lunes 1/3", "10:00"),
        )
    }

    @Test
    fun theCashCountSaysWhatsOverOrShort() {
        val day = LocalDate.of(2027, 3, 1)
        val open = CashCount(day, "ARS", openingMinor = 200_000, cashInMinor = 850_000, cashOutMinor = 100_000, countedMinor = null)
        assertEquals(950_000L, open.expectedMinor)
        assertNull(open.differenceMinor)
        assertEquals(-10_000L, open.copy(countedMinor = 940_000).differenceMinor)
        assertEquals(0L, open.copy(countedMinor = 950_000).differenceMinor)
    }

    @Test
    fun theHoursPresetsGiveTheirWeek() {
        val split = HoursPresets.ALL.first { it.key == "weekdays_split" }.toHours()
        assertEquals(10, split.size)
        assertEquals((0..4).toSet(), split.map { it.weekday }.toSet())
        assertEquals(LocalTime.of(14, 0), split.first { it.weekday == 0 && it.starts.hour > 12 }.starts)
        HoursPresets.ALL.forEach { preset ->
            preset.ranges.zipWithNext().forEach { (a, b) -> assertTrue(a.second <= b.first) }
        }
    }

    @Test
    fun eachKindOfBusinessHasSampleServices() {
        ServiceTemplates.KINDS.forEach { (kind, services) ->
            assertTrue(kind, services.isNotEmpty())
            services.forEach { assertTrue(it.minutes in 5..1440) }
        }
        assertEquals(10, ServiceTemplates.of("classes").first().capacity)
        assertTrue(ServiceTemplates.of("nothing").isEmpty())
    }

    @Test
    fun aTypoInTheEmailDomainGetsASuggestion() {
        assertEquals("ana@gmail.com", BookingHelp.emailSuggestion("ana@gmial.com"))
        assertEquals("ana@hotmail.com", BookingHelp.emailSuggestion(" ana@hotmial.com "))
        assertNull(BookingHelp.emailSuggestion("ana@gmail.com"))
        assertNull(BookingHelp.emailSuggestion("ana@empresa.com.ar"))
        assertNull(BookingHelp.emailSuggestion("ana"))
    }

    @Test
    fun theMinutesLeftToPayRoundUp() {
        val now = Instant.parse("2027-03-01T10:00:00Z")
        assertEquals(15L, BookingHelp.minutesLeft(now.plusSeconds(14 * 60 + 1), now))
        assertEquals(1L, BookingHelp.minutesLeft(now.plusSeconds(5), now))
        assertEquals(0L, BookingHelp.minutesLeft(now.minusSeconds(5), now))
    }

    @Test
    fun aTimeSoonSaysHowLongUntilItStarts() {
        val now = Instant.parse("2027-03-01T10:00:00Z")
        assertEquals(40L, BookingHelp.soonMinutes(now.plusSeconds(40 * 60), now))
        assertNull(BookingHelp.soonMinutes(now.plusSeconds(5 * 3600), now))
        assertNull(BookingHelp.soonMinutes(now.minusSeconds(60), now))
        assertTrue(BookingHelp.lacksSurname(" Eva "))
        assertFalse(BookingHelp.lacksSurname("Eva Ronda"))
        assertFalse(BookingHelp.lacksSurname(""))
    }
}

class HolidaysTest {
    @org.junit.Test
    fun theMovableOnesGoToTheMondayTheLawGives() {
        val days = com.fodorico.turnos.domain.Holidays.argentina(2027).associate { it.name to it.day }
        org.junit.Assert.assertEquals(java.time.LocalDate.of(2027, 3, 28), com.fodorico.turnos.domain.Holidays.easter(2027))
        org.junit.Assert.assertEquals(java.time.LocalDate.of(2027, 3, 26), days["Viernes Santo"])
        org.junit.Assert.assertEquals(java.time.LocalDate.of(2027, 6, 21), days["Paso a la Inmortalidad de Güemes"])
        org.junit.Assert.assertEquals(java.time.LocalDate.of(2027, 8, 16), days["Paso a la Inmortalidad de San Martín"])
        org.junit.Assert.assertEquals(java.time.LocalDate.of(2027, 10, 11), days["Día del Respeto a la Diversidad Cultural"])
        org.junit.Assert.assertEquals(java.time.LocalDate.of(2027, 11, 20), days["Día de la Soberanía Nacional"])
        org.junit.Assert.assertEquals(16, com.fodorico.turnos.domain.Holidays.argentina(2027).size)
    }
}

class ProStarsTest {
    @org.junit.Test
    fun starsShowOnceThereAreAFewReviews() {
        val pro = PublicResource(1, "Ana", "Peluquera", ratingAverage = 4.83, ratingCount = 5)
        assertEquals(" · ★ 4,8", pro.stars(java.util.Locale.forLanguageTag("es-AR")))
        assertEquals("", pro.copy(ratingCount = 2).stars(java.util.Locale.forLanguageTag("es-AR")))
        assertEquals("", pro.copy(ratingAverage = null).stars(java.util.Locale.forLanguageTag("es-AR")))
    }
}
