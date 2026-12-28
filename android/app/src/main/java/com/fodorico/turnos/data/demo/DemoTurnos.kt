package com.fodorico.turnos.data.demo

import com.fodorico.turnos.data.Booker
import com.fodorico.turnos.data.Panel
import com.fodorico.turnos.data.TurnosException
import com.fodorico.turnos.domain.PriceSchedule
import com.fodorico.turnos.domain.Combos
import com.fodorico.turnos.domain.Finder
import com.fodorico.turnos.domain.FinderStep
import com.fodorico.turnos.domain.Automation
import com.fodorico.turnos.domain.Flows
import com.fodorico.turnos.domain.FormRequest
import com.fodorico.turnos.domain.IntakeForm
import com.fodorico.turnos.domain.PendingForm
import com.fodorico.turnos.domain.AnswerCount
import com.fodorico.turnos.domain.ApiKeyItem
import com.fodorico.turnos.domain.EmbedCode
import com.fodorico.turnos.domain.Location
import com.fodorico.turnos.domain.LocationInput
import com.fodorico.turnos.domain.PointEntry
import com.fodorico.turnos.domain.Points
import com.fodorico.turnos.domain.PointsHolder
import com.fodorico.turnos.domain.PointsInfo
import com.fodorico.turnos.domain.PointsReport
import com.fodorico.turnos.domain.Referrer
import com.fodorico.turnos.domain.WebhookDelivery
import com.fodorico.turnos.domain.WebhookItem
import com.fodorico.turnos.domain.ExploreBusiness
import com.fodorico.turnos.domain.QueuePlace
import com.fodorico.turnos.domain.QueueEntryItem
import com.fodorico.turnos.domain.ClubFlags
import com.fodorico.turnos.domain.MembershipPlanItem
import com.fodorico.turnos.domain.PopularHour
import com.fodorico.turnos.domain.PostItem
import com.fodorico.turnos.domain.FaqItem
import com.fodorico.turnos.domain.ServiceColors
import com.fodorico.turnos.domain.ActivityEntry
import com.fodorico.turnos.domain.CounterPayment
import com.fodorico.turnos.domain.CounterMethod
import com.fodorico.turnos.domain.CashResourceTotal
import com.fodorico.turnos.domain.CashMethodTotal
import com.fodorico.turnos.domain.CashCount
import com.fodorico.turnos.domain.CashDay
import com.fodorico.turnos.domain.ReceiptPayment
import com.fodorico.turnos.domain.ReceiptLine
import com.fodorico.turnos.domain.Receipt
import com.fodorico.turnos.domain.Pricing
import com.fodorico.turnos.domain.PriceRuleInput
import com.fodorico.turnos.domain.PriceRule
import com.fodorico.turnos.domain.Extra
import com.fodorico.turnos.domain.BookedExtra
import com.fodorico.turnos.domain.Availability
import com.fodorico.turnos.domain.Block
import com.fodorico.turnos.domain.Booking
import com.fodorico.turnos.domain.BookingCodes
import com.fodorico.turnos.domain.Campaign
import com.fodorico.turnos.domain.Csv
import com.fodorico.turnos.domain.Coupon
import com.fodorico.turnos.domain.CouponInput
import com.fodorico.turnos.domain.CouponKind
import com.fodorico.turnos.domain.GiftCard
import com.fodorico.turnos.domain.OwnedPackage
import com.fodorico.turnos.domain.PackageInput
import com.fodorico.turnos.domain.Quote
import com.fodorico.turnos.domain.Sales
import com.fodorico.turnos.domain.SalesPackage
import com.fodorico.turnos.domain.BookingStatus
import com.fodorico.turnos.domain.Business
import com.fodorico.turnos.domain.BusinessSettings
import com.fodorico.turnos.domain.CancelledBy
import com.fodorico.turnos.domain.Customer
import com.fodorico.turnos.domain.Answer
import com.fodorico.turnos.domain.CustomerCard
import com.fodorico.turnos.domain.CustomerInput
import com.fodorico.turnos.domain.CustomerUpdate
import com.fodorico.turnos.domain.Message
import com.fodorico.turnos.domain.MessageStatus
import com.fodorico.turnos.domain.Occupancy
import com.fodorico.turnos.domain.PublicReview
import com.fodorico.turnos.domain.Question
import com.fodorico.turnos.domain.Report
import com.fodorico.turnos.domain.BusyHours
import com.fodorico.turnos.domain.ResourceReport
import com.fodorico.turnos.domain.Review
import com.fodorico.turnos.domain.UpcomingBirthday
import com.fodorico.turnos.domain.SpecialDay
import com.fodorico.turnos.domain.SpecialRange
import com.fodorico.turnos.domain.ServiceReport
import com.fodorico.turnos.domain.StaffMember
import com.fodorico.turnos.domain.WaitlistEntry
import com.fodorico.turnos.domain.WeeklySeries
import com.fodorico.turnos.domain.DepositKind
import com.fodorico.turnos.domain.HoursRange
import com.fodorico.turnos.domain.OpeningHours
import com.fodorico.turnos.domain.MockPayment
import com.fodorico.turnos.domain.MyBooking
import com.fodorico.turnos.domain.Results
import com.fodorico.turnos.domain.ResultDay
import com.fodorico.turnos.domain.Expense
import com.fodorico.turnos.domain.CategoryTotal
import com.fodorico.turnos.domain.ProductSale
import com.fodorico.turnos.domain.Product
import com.fodorico.turnos.domain.NoShowRule
import com.fodorico.turnos.domain.NewBooking
import com.fodorico.turnos.domain.Profile
import com.fodorico.turnos.domain.PublicBusiness
import com.fodorico.turnos.domain.PublicResource
import com.fodorico.turnos.domain.ResourcePrice
import com.fodorico.turnos.domain.ReviewItem
import com.fodorico.turnos.domain.ReviewReason
import com.fodorico.turnos.domain.PublicService
import com.fodorico.turnos.domain.Resource
import com.fodorico.turnos.domain.Service
import com.fodorico.turnos.domain.ServiceInput
import com.fodorico.turnos.domain.Slot
import com.fodorico.turnos.domain.Tags
import com.fodorico.turnos.domain.Transitions
import com.fodorico.turnos.domain.BudgetLine
import com.fodorico.turnos.domain.ChecklistDay
import com.fodorico.turnos.domain.ChecklistItem
import com.fodorico.turnos.domain.CustomerExtras
import com.fodorico.turnos.domain.FamilyMember
import com.fodorico.turnos.domain.HistoryEntry
import com.fodorico.turnos.domain.MoreReports
import com.fodorico.turnos.domain.Nps
import com.fodorico.turnos.domain.NpsSummary
import com.fodorico.turnos.domain.OrderLine
import com.fodorico.turnos.domain.OrderLineInput
import com.fodorico.turnos.domain.PayLink
import com.fodorico.turnos.domain.Poll
import com.fodorico.turnos.domain.PollClosed
import com.fodorico.turnos.domain.PollOption
import com.fodorico.turnos.domain.PollOptionInput
import com.fodorico.turnos.domain.PollPick
import com.fodorico.turnos.domain.PurchaseOrder
import com.fodorico.turnos.domain.SearchHit
import com.fodorico.turnos.domain.ServicePref
import com.fodorico.turnos.domain.StockMove
import com.fodorico.turnos.domain.StockReason
import com.fodorico.turnos.domain.StockReport
import com.fodorico.turnos.domain.TeamRank
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import com.fodorico.turnos.domain.AtRisk
import com.fodorico.turnos.domain.AtRiskCustomer
import com.fodorico.turnos.domain.CustomerClub
import com.fodorico.turnos.domain.CustomerFile
import com.fodorico.turnos.domain.FoundSlot
import com.fodorico.turnos.domain.Formula
import com.fodorico.turnos.domain.FreeNow
import com.fodorico.turnos.domain.HourAmount
import com.fodorico.turnos.domain.MonthOutlook
import com.fodorico.turnos.domain.MonthTotals
import com.fodorico.turnos.domain.NoShowRate
import com.fodorico.turnos.domain.NoShowsBy
import com.fodorico.turnos.domain.QueueAction
import com.fodorico.turnos.domain.QueueReport
import com.fodorico.turnos.domain.QueueTool
import com.fodorico.turnos.domain.TeamPay
import com.fodorico.turnos.domain.WeekdayHours
import com.fodorico.turnos.domain.YearReport
import com.fodorico.turnos.domain.AccountSession
import com.fodorico.turnos.domain.Anniversary
import com.fodorico.turnos.domain.BulkPriced
import com.fodorico.turnos.domain.DayCancelled
import com.fodorico.turnos.domain.DayReassigned
import com.fodorico.turnos.domain.DuplicatePair
import com.fodorico.turnos.domain.ExpiringPackage
import com.fodorico.turnos.domain.FixedCopied
import com.fodorico.turnos.domain.ImportResult
import com.fodorico.turnos.domain.ImportSkip
import com.fodorico.turnos.domain.ServicesImported
import com.fodorico.turnos.domain.StaffMessage
import com.fodorico.turnos.domain.TagCount
import com.fodorico.turnos.domain.UnpaidBooking
import com.fodorico.turnos.domain.Money
import com.fodorico.turnos.domain.CheckedIn
import com.fodorico.turnos.domain.ClassTime
import com.fodorico.turnos.domain.GiftCardBalance
import com.fodorico.turnos.domain.GiftCardBought
import com.fodorico.turnos.domain.LinkInfo
import com.fodorico.turnos.domain.NextFreeDay
import com.fodorico.turnos.domain.OpenSpot
import com.fodorico.turnos.domain.OtherBooking
import com.fodorico.turnos.domain.PackageBought
import com.fodorico.turnos.domain.ProSoonest
import com.fodorico.turnos.domain.PublicQuote
import com.fodorico.turnos.domain.ReviewPageItem
import com.fodorico.turnos.domain.ReviewSort
import com.fodorico.turnos.domain.ReviewsPage
import com.fodorico.turnos.domain.PublicPackage
import com.fodorico.turnos.domain.MORE_SETTINGS
import com.fodorico.turnos.domain.Charge
import com.fodorico.turnos.domain.ChargeKind
import com.fodorico.turnos.domain.ChargeReport
import com.fodorico.turnos.domain.ClockEntry
import com.fodorico.turnos.domain.ClockMonth
import com.fodorico.turnos.domain.ClockPerson
import com.fodorico.turnos.domain.Margin
import com.fodorico.turnos.domain.Membership
import com.fodorico.turnos.domain.MembershipAction
import com.fodorico.turnos.domain.NamedAmount
import com.fodorico.turnos.domain.OneUseLink
import com.fodorico.turnos.domain.OtherIncome
import com.fodorico.turnos.domain.Plan
import com.fodorico.turnos.domain.PlanInput
import com.fodorico.turnos.domain.PriceQuote
import com.fodorico.turnos.domain.PriceQuoteInput
import com.fodorico.turnos.domain.ShoppingItem
import com.fodorico.turnos.domain.Supply
import com.fodorico.turnos.domain.Todo
import java.time.YearMonth
import java.time.Clock
import java.time.Duration
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import java.util.UUID

/**
 * A whole business on the phone, with the server's rules, so the app can be tried without a
 * server: the owner's panel and a customer booking on the same agenda. It starts again each time
 * the app opens.
 */
class DemoTurnos(private val clock: Clock = Clock.systemUTC()) : Panel, Booker {
    private val mutex = Mutex()
    private val zone: ZoneId = ZoneId.of("America/Argentina/Buenos_Aires")
    private var business = Business(
        id = 1,
        name = "Peluquería Doña Rosa",
        slug = SLUG,
        timezone = zone,
        currency = "ARS",
        profile = Profile(
            description = "Cortes, color y barba. Datos de ejemplo de la demo.",
            address = "Calle de ejemplo 123",
            phone = "+5491100000000",
            whatsapp = "+5491100000000",
            instagram = "demo",
        ),
        loyaltyVisits = 5,
        loyaltyReward = "Un corte gratis",
        faq = listOf(
            FaqItem("¿Puedo ir sin turno?", "Sí, si hay un lugar libre. Con turno no esperás."),
            FaqItem("¿Cómo pago?", "Efectivo, débito, crédito o transferencia. La seña se paga online."),
        ),
        quickReplies = listOf(
            "Hola {nombre}, te esperamos el {dia} a las {hora}.",
            "Hola {nombre}, ¿podés venir 10 minutos antes?",
        ),
    )
    private val resources = mutableListOf<Resource>()
    private val services = mutableListOf<Service>()
    private val customers = mutableListOf<Customer>()
    private val customerNotes = mutableMapOf<Int, String>()
    private val blockedCustomers = mutableSetOf<Int>()
    /** Customers who said yes to promotions, and the loyalty rewards each already got. */
    private val acceptsMarketing = mutableSetOf<Int>()
    private val rewardsUsed = mutableMapOf<Int, Int>()
    private val campaigns = mutableListOf<Campaign>()
    private val bookings = mutableListOf<DemoBooking>()
    private val payments = mutableListOf<DemoPayment>()
    private val closures = mutableListOf<Block>()
    private val timeOff = mutableMapOf<Int, MutableList<Block>>()
    private val specialHours = mutableMapOf<Pair<Int, LocalDate>, List<SpecialRange>>()
    private val messages = mutableListOf<DemoMessage>()
    private val waiting = mutableListOf<DemoWaiting>()
    // Round 53 in the demo: earlier-time waiters, online tips, data erase asks and the walk-in line.
    private val earlier = mutableSetOf<String>()
    private val tips = mutableMapOf<String, Long>()
    private val forgotten = mutableSetOf<String>()
    private data class DemoQueued(
        val token: String,
        val name: String,
        val phone: String,
        var status: String,
        val at: Instant,
        val preferential: Boolean = false,
        val number: Int = 0,
        val id: Int = 0,
    )
    private val onTheWay = mutableMapOf<String, Instant>()
    // The demo's one plan, and the customers (by id) who joined it.
    private data class DemoMembership(
        val id: Int,
        val customerId: Int,
        val planId: Int,
        val startedOn: LocalDate,
        var renewsOn: LocalDate,
        var paused: Boolean = false,
        var ended: Boolean = false,
    )
    private val clubPlans = mutableListOf(Plan(1, "Plan mensual", "Datos de ejemplo de la demo.", 2_000_000, 15, 2, online = true, active = true))
    private val clubMemberships = mutableListOf<DemoMembership>()

    /** The plan of the customer's membership, while it isn't ended. */
    private fun planOf(customerId: Int): Plan? =
        clubMemberships.firstOrNull { it.customerId == customerId && !it.ended }?.let { m -> clubPlans.firstOrNull { it.id == m.planId } }
    private val line = mutableListOf<DemoQueued>()
    private val reviews = mutableListOf<Review>()
    private val staff = mutableListOf(StaffMember(0, "rosa@demo.invalid", "Rosa (dueña)", owner = true, active = true))
    private val coupons = mutableListOf<Coupon>()
    private val salesPackages = mutableListOf<SalesPackage>()
    private val owned = mutableListOf<DemoOwned>()
    private val giftCards = mutableListOf<GiftCard>()
    private val extras = mutableListOf<Extra>()
    private val resourcePrices = mutableMapOf<Pair<Int, Int>, Long>()

    /** Whether the service isn't offered online on that weekday. */
    private fun notOffered(service: Service, day: LocalDate): Boolean =
        service.weekdays.isNotEmpty() && Availability.weekday(day) !in service.weekdays

    /** Whether the service took its daily limit of bookings that day, those not cancelled or expired. */
    private fun dayIsFull(service: Service, day: LocalDate, except: Int? = null): Boolean =
        notOffered(service, day) || service.dailyLimit > 0 && bookings.count {
            val b = current(it.booking)
            b.serviceId == service.id && b.id != except && b.startsAt.atZone(zone).toLocalDate() == day &&
                b.status != BookingStatus.CANCELLED && b.status != BookingStatus.EXPIRED
        } >= service.dailyLimit

    /** The service's price with that professional: their own price if they have one. */
    private fun basePrice(service: Service, resourceId: Int?): Long =
        resourceId?.let { resourcePrices[service.id to it] } ?: service.priceMinor
    private val priceRules = mutableListOf<PriceRule>()
    private val counter = mutableListOf<CounterPayment>()
    private val products = mutableListOf<Product>()
    private val sales = mutableListOf<ProductSale>()
    private val spending = mutableListOf<Expense>()
    private val activityLog = mutableListOf<ActivityEntry>()

    private fun logActivity(action: String, b: Booking?, status: String = "", amountMinor: Long? = null, movedTo: Instant? = null) {
        activityLog += ActivityEntry(
            id(), now(), action, staff.first { it.owner }.fullName, b?.id, b?.customer?.fullName.orEmpty(), b?.serviceName.orEmpty(),
            b?.startsAt, status, amountMinor, movedTo,
        )
    }
    private val birthdays = mutableMapOf<Int, Pair<Int, Int>>()
    private var calendarVersion = 1
    private var nextId = 1

    /** [blockedUntil] is the end plus the service's extra time. */
    private data class DemoBooking(
        val booking: Booking,
        val token: String,
        val blockedUntil: Instant = booking.endsAt,
        val giftCardId: Int? = null,
        /** Set for a group class: what the class's bookings at one time share. */
        val classKey: String? = null,
        /** The customer chose to pay the whole price online. */
        val paidInFull: Boolean = false,
    )

    private data class DemoOwned(val customerId: Int, var owned: OwnedPackage, val serviceIds: List<Int>)

    private data class DemoMessage(
        val id: Int,
        val kind: String,
        val customer: Customer,
        val bookingId: Int?,
        val body: String,
        val sendAt: Instant,
        var cancelled: Boolean = false,
    )

    private data class DemoWaiting(
        val id: Int,
        val serviceId: Int,
        val customerId: Int,
        val day: LocalDate,
        var notifiedAt: Instant? = null,
    )

    private data class DemoPayment(
        val reference: String,
        val bookingId: Int,
        val amountMinor: Long,
        var status: String,
        var paidAt: Instant? = null,
        /** What was left after the deposit, not the deposit itself. */
        val rest: Boolean = false,
    )

    init {
        val week = (0..5).flatMap { day ->
            listOf(HoursRange(day, LocalTime.of(9, 0), LocalTime.of(13, 0)), HoursRange(day, LocalTime.of(15, 0), LocalTime.of(19, 0)))
        }
        resources += Resource(id(), "Rosa", "Peluquera", hours = week, bio = "Colorista, más de diez años en el barrio.")
        resources += Resource(id(), "Julián", "Barbero", hours = week)
        val all = resources.map { it.id }
        services += Service(id(), "Corte", "Lavado, corte y peinado", 30, 1_200_000, DepositKind.PERCENT, 30, true, all)
        services += Service(
            id(), "Color", "Tintura completa", 90, 3_500_000, DepositKind.FIXED, 1_000_000, true, listOf(all[0]),
            questions = listOf(Question("¿Tenés alguna alergia?", required = true), Question("¿Qué color querés?")),
        )
        services += Service(id(), "Barba", "Perfilado y toalla caliente", 20, 600_000, DepositKind.NONE, 0, true, listOf(all[1]))
        services += Service(
            id(), "Taller de peinados", "Clase grupal: peinados para fiestas", 90, 800_000, DepositKind.FIXED, 200_000, true, listOf(all[0]),
            capacity = 6,
        )
        coupons += Coupon(id(), "BIENVENIDA10", CouponKind.PERCENT, 10, emptyList(), null, 0, null, true)
        extras += Extra(id(), "Hidratación", 300_000, minutes = 15, serviceId = services[0].id)
        salesPackages += SalesPackage(id(), "4 cortes", listOf(services[0].id), 4, 4_000_000, 60, true)
        seedToday()
    }

    /** A few bookings today, so the agenda opens with something to see. */
    private fun seedToday() {
        val today = LocalDate.now(clock.withZone(zone))
        val people = listOf("Ana Gómez" to "+5491155550001", "Bruno Díaz" to "+5491155550002", "Carla Ruiz" to "+5491155550003")
        val plan = listOf(Triple(0, 0, LocalTime.of(10, 0)), Triple(2, 1, LocalTime.of(11, 0)), Triple(0, 1, LocalTime.of(16, 30)))
        plan.forEachIndexed { index, (serviceIndex, resourceIndex, time) ->
            val service = services[serviceIndex]
            val resource = resources[resourceIndex]
            val (name, phone) = people[index]
            val customer = Customer(id(), name, phone, null, tags = if (index == 0) listOf("Frecuente") else emptyList())
                .also { customers += it }
            val start = today.atTime(time).atZone(zone).toInstant()
            bookings += DemoBooking(
                Booking(
                    id = id(),
                    status = BookingStatus.CONFIRMED,
                    serviceId = service.id,
                    serviceName = service.name,
                    resourceId = resource.id,
                    resourceName = resource.name,
                    customer = customer,
                    startsAt = start,
                    endsAt = start.plus(Duration.ofMinutes(service.durationMinutes.toLong())),
                    priceMinor = service.priceMinor,
                    depositMinor = service.depositMinor,
                    currency = business.currency,
                    depositPaid = service.depositMinor > 0,
                    refundDue = false,
                    holdExpiresAt = null,
                    note = "",
                    cancelledBy = null,
                    online = index != 1,
                ),
                token = UUID.randomUUID().toString(),
            )
        }
    }

    private fun id(): Int = nextId++

    private fun now(): Instant = clock.instant()

    private fun fail(status: Int, code: String): Nothing = throw TurnosException(status, code)

    /** Pending bookings whose deposit didn't come in time free their time. */
    private fun expireHolds() {
        val now = now()
        bookings.replaceAll { item ->
            val b = item.booking
            if (b.status == BookingStatus.PENDING_DEPOSIT && b.holdExpiresAt != null && !b.holdExpiresAt.isAfter(now)) {
                released(item.copy(booking = b.copy(status = BookingStatus.EXPIRED)))
            } else {
                item
            }
        }
    }

    /** A booking that won't happen gives back its package session, the gift card's amount and
     *  the coupon's use, as the server does. Done once: the booking stops holding them. */
    private fun released(item: DemoBooking): DemoBooking {
        var b = item.booking
        b.customerPackageId?.let { id ->
            owned.firstOrNull { it.owned.id == id }?.let { it.owned = it.owned.copy(sessionsLeft = it.owned.sessionsLeft + 1) }
            b = b.copy(customerPackageId = null)
        }
        if (item.giftCardId != null && b.giftCardMinor > 0) {
            val index = giftCards.indexOfFirst { it.id == item.giftCardId }
            if (index >= 0) {
                val card = giftCards[index]
                giftCards[index] = card.copy(balanceMinor = minOf(card.amountMinor, card.balanceMinor + b.giftCardMinor))
            }
            // Only money paid on top of the card is the business's to give back.
            if (b.depositMinor - b.giftCardMinor <= 0) b = b.copy(refundDue = false)
            b = b.copy(giftCardMinor = 0)
        }
        b.couponCode?.let { code ->
            val index = coupons.indexOfFirst { it.code == code }
            if (index >= 0 && coupons[index].uses > 0) coupons[index] = coupons[index].copy(uses = coupons[index].uses - 1)
        }
        return item.copy(booking = b)
    }

    private fun holdsTime(b: Booking, now: Instant): Boolean =
        b.status == BookingStatus.CONFIRMED || b.status == BookingStatus.PENDING_APPROVAL ||
            (b.status == BookingStatus.PENDING_DEPOSIT && b.holdExpiresAt?.isAfter(now) == true)

    /** Whether another active booking takes the resource then; the bookings of the same group
     *  class ([key]) share it. */
    private fun clashes(resourceId: Int, start: Instant, end: Instant, except: Int?, key: String? = null): Boolean = bookings.any {
        val b = it.booking
        b.id != except && b.resourceId == resourceId && holdsTime(b, now()) && start < it.blockedUntil && b.startsAt < end &&
            (key == null || it.classKey != key)
    }

    private fun classKey(service: Service, resourceId: Int, start: Instant): String? =
        if (service.isClass) "c:${service.id}:$resourceId:$start" else null

    /** The class key to book [seats] people with, as the server does: 422 `one_seat` for more
     *  than one on a service of one person at a time, 409 `class_full` when there's no room. */
    private fun takeSeats(service: Service, resourceId: Int, start: Instant, seats: Int, except: Int? = null): String? {
        val key = classKey(service, resourceId, start)
        if (key == null) {
            if (seats != 1) fail(422, "one_seat")
            return null
        }
        val taken = bookings.filter { it.classKey == key && it.booking.id != except && holdsTime(it.booking, now()) }.sumOf { it.booking.seats }
        if (taken + seats > service.capacity) fail(409, "class_full")
        return key
    }

    private fun extraOf(serviceId: Int): Duration =
        Duration.ofMinutes((services.firstOrNull { it.id == serviceId }?.bufferMinutes ?: 0).toLong())

    private fun service(id: Int): Service = services.firstOrNull { it.id == id } ?: fail(404, "service_not_found")

    private fun resource(id: Int): Resource = resources.firstOrNull { it.id == id } ?: fail(404, "resource_not_found")

    /** The service's active extras with these ids, as the server checks them. */
    private fun chosenExtras(service: Service, ids: List<Int>): List<Extra> {
        if (ids.toSet().size != ids.size) fail(422, "invalid_extra")
        val chosen = ids.map { id -> extras.firstOrNull { it.id == id && it.serviceId == service.id && it.active } ?: fail(422, "invalid_extra") }
        if (service.isClass && chosen.any { it.minutes > 0 }) fail(422, "extra_time_class")
        return chosen
    }

    private fun ruleFor(service: Service, start: Instant?): PriceRule? =
        start?.let { Pricing.ruleAt(priceRules, service.id, zone, it) }

    private fun slotsFor(
        service: Service,
        day: LocalDate,
        resourceId: Int?,
        except: Int? = null,
        seats: Int = 1,
        extraMinutes: Int = 0,
    ): List<Slot> {
        val ids = service.resourceIds.filter { id -> resources.first { it.id == id }.active }
        if (resourceId != null && resourceId !in ids) fail(404, "resource_not_found")
        val candidates = if (resourceId != null) listOf(resourceId) else ids
        val dayStart = day.atStartOfDay(zone).toInstant()
        val dayEnd = day.plusDays(1).atStartOfDay(zone).toInstant()
        val duration = Duration.ofMinutes((service.durationMinutes + extraMinutes).toLong())
        val window = Availability.window(business, now(), service.minNoticeMinutes, service.maxDaysAhead)
        val byStart = sortedMapOf<Instant, MutableList<Pair<Int, Int>>>()
        val extra = Duration.ofMinutes(service.bufferMinutes.toLong())
        // A group class's own bookings don't block it; they take its seats instead.
        val ownClass = "c:${service.id}:"
        for (id in candidates) {
            val near = bookings
                .filter { it.booking.id != except && it.booking.resourceId == id && holdsTime(it.booking, now()) }
                .filter { it.booking.startsAt < dayEnd.plus(extra) && it.blockedUntil > dayStart }
            val (classBookings, others) = near.partition { service.isClass && it.classKey?.startsWith(ownClass) == true }
            val booked = others.map { it.booking.startsAt to it.blockedUntil }
            val blocked = (timeOff[id].orEmpty() + closures).map { it.startsAt to it.endsAt }
            val hours = specialHours[id to day]
                ?.map { HoursRange(Availability.weekday(day), it.starts, it.ends) }
                ?: resource(id).hours.filter { it.weekday == Availability.weekday(day) }
            Availability.freeStarts(day, zone, hours, booked + blocked, duration, Duration.ofMinutes(business.slotStepMinutes.toLong()), window, extra)
                .forEach { start ->
                    val end = start.plus(duration).plus(extra)
                    val clash = classBookings.any { it.booking.startsAt != start && start < it.blockedUntil && it.booking.startsAt < end }
                    val left = service.capacity - classBookings.filter { it.booking.startsAt == start }.sumOf { it.booking.seats }
                    if (!clash && left >= seats) byStart.getOrPut(start) { mutableListOf() } += id to left
                }
        }
        return byStart.map { (start, free) ->
            val rule = ruleFor(service, start)
            Slot(
                start, start.plus(duration), free.map { it.first }, if (service.isClass) free.maxOf { it.second } else null,
                priceMinor = basePrice(service, resourceId).let { it + Pricing.adjustment(it, rule?.percent) },
                ruleName = rule?.name.orEmpty(),
            )
        }
    }

    private fun customerFor(input: CustomerInput): Customer {
        val phone = input.phone.filter { it.isDigit() || it == '+' }
        if (phone.count { it.isDigit() } < 6) fail(422, "invalid_phone")
        val existing = customers.indexOfFirst { it.phone == phone }
        val customer = if (existing >= 0) {
            customers[existing].copy(fullName = input.fullName.trim(), email = input.email?.ifBlank { null } ?: customers[existing].email)
        } else {
            Customer(id(), input.fullName.trim(), phone, input.email?.ifBlank { null })
        }
        if (existing >= 0) customers[existing] = customer else customers += customer
        input.acceptsMarketing?.let { if (it) acceptsMarketing += customer.id else acceptsMarketing -= customer.id }
        return customer
    }

    /** The service's questions paired with the answers; a required one can't be empty. */
    private fun answersFor(service: Service, answers: List<String>): List<Answer> =
        service.questions.mapIndexed { index, question ->
            val answer = answers.getOrNull(index)?.trim().orEmpty()
            if (question.mustAnswer && answer.isEmpty()) fail(422, "missing_answer")
            if (!question.accepts(answer)) fail(422, "invalid_answer")
            Answer(question.label, answer)
        }

    /** A booking with the customer as they are now (tags and trust change). */
    private fun current(b: Booking): Booking = b.copy(
        customer = customers.firstOrNull { it.id == b.customer.id } ?: b.customer,
        serviceColor = services.firstOrNull { it.id == b.serviceId }?.color.orEmpty(),
    )

    private fun card(customer: Customer, withHistory: Boolean): CustomerCard {
        val theirs = bookings.map { current(it.booking) }.filter { it.customer.id == customer.id }
        val completed = theirs.filter { it.status == BookingStatus.COMPLETED }
        return CustomerCard(
            id = customer.id,
            fullName = customer.fullName,
            phone = customer.phone,
            email = customer.email,
            notes = customerNotes[customer.id].orEmpty(),
            tags = customer.tags,
            blocked = customer.id in blockedCustomers,
            trusted = customer.trusted,
            birthday = birthdays[customer.id]?.let { (m, d) -> "%02d-%02d".format(m, d) },
            alert = customer.alert,
            bookings = theirs.size,
            completed = completed.size,
            noShows = theirs.count { it.status == BookingStatus.NO_SHOW },
            cancelled = theirs.count { it.status == BookingStatus.CANCELLED },
            spentMinor = completed.sumOf { it.priceMinor },
            lastVisit = completed.maxOfOrNull { it.startsAt },
            history = if (withHistory) theirs.sortedByDescending { it.startsAt }.take(100) else emptyList(),
            acceptsMarketing = customer.id in acceptsMarketing,
            loyaltyStamps = stamps(customer.id).first,
            rewardReady = stamps(customer.id).second,
        )
    }

    /** Stamps on the customer's loyalty card and whether a reward waits, as the server counts. */
    private fun stamps(customerId: Int): Pair<Int, Boolean> {
        val visits = business.loyaltyVisits
        if (visits <= 0) return 0 to false
        val completed = bookings.count { it.booking.customer.id == customerId && it.booking.status == BookingStatus.COMPLETED }
        val stamps = maxOf(0, completed - rewardsUsed.getOrDefault(customerId, 0) * visits)
        return stamps to (stamps >= visits)
    }

    /** Customers whose last visit was at least [days] ago and have nothing booked from now on. */
    private fun inactive(customerId: Int, days: Int): Boolean {
        val theirs = bookings.map { it.booking }.filter { it.customer.id == customerId }
        val last = theirs.filter { it.status == BookingStatus.COMPLETED }.maxOfOrNull { it.startsAt } ?: return false
        val upcoming = theirs.any { it.status.active && it.startsAt.isAfter(now()) }
        return last.isBefore(now().minus(Duration.ofDays(days.toLong()))) && !upcoming
    }

    private fun mine(token: String): DemoBooking = bookings.firstOrNull { it.token == token } ?: fail(404, "booking_not_found")

    /** The last moment the customer can cancel or move [b]: the service's own hours before the
     *  start, or the business's. */
    private fun changeUntil(b: Booking): Instant {
        val hours = services.firstOrNull { it.id == b.serviceId }?.cancelUntilHours ?: business.cancelUntilHours
        return b.startsAt.minus(Duration.ofHours(hours.toLong()))
    }

    private fun canChange(b: Booking): Boolean = b.status.active && !now().isAfter(changeUntil(b))

    private fun view(item: DemoBooking): MyBooking {
        val b = item.booking
        val checkout = if (b.status == BookingStatus.PENDING_DEPOSIT && !b.depositPaid) {
            payments.lastOrNull { it.bookingId == b.id && it.status == "pending" && !it.rest }?.let { "demo://pagar/${it.reference}" }
        } else {
            null
        }
        return MyBooking(
            businessName = business.name,
            businessSlug = business.slug,
            serviceId = b.serviceId,
            serviceName = b.serviceName,
            resourceId = b.resourceId,
            resourceName = b.resourceName,
            customerName = b.customer.fullName,
            status = b.status,
            startsAt = b.startsAt,
            endsAt = b.endsAt,
            priceMinor = b.priceMinor,
            depositMinor = b.depositMinor,
            currency = b.currency,
            depositPaid = b.depositPaid,
            refundDue = b.refundDue,
            holdExpiresAt = b.holdExpiresAt,
            checkoutUrl = checkout,
            canChange = canChange(b),
            changeUntil = changeUntil(b),
            attendanceConfirmedAt = b.attendanceConfirmedAt,
            arrivedAt = b.arrivedAt,
            timezone = zone,
            cancelReason = b.cancelReason,
            customerNote = services.firstOrNull { it.id == b.serviceId }?.customerNote.orEmpty(),
            reviewRating = reviews.firstOrNull { it.bookingId == b.id }?.rating,
            discountMinor = b.discountMinor,
            giftCardMinor = b.giftCardMinor,
            paidWithPackage = b.customerPackageId != null,
            seats = b.seats,
            loyaltyStamps = stamps(b.customer.id).first,
            loyaltyVisits = business.loyaltyVisits,
            loyaltyReward = business.loyaltyReward,
            extras = b.extras,
            adjustmentMinor = b.adjustmentMinor,
            paidInFull = item.paidInFull,
            restDueMinor = restDue(item),
            canPayRest = canPayRest(item),
            restCheckoutUrl = if (canPayRest(item)) {
                payments.lastOrNull { it.bookingId == b.id && it.status == "pending" && it.rest && it.amountMinor == restDue(item) }
                    ?.let { "demo://pagar/${it.reference}" }
            } else {
                null
            },
            visitNumber = 1 + bookings.count {
                it.booking.customer.id == b.customer.id && it.booking.id != b.id && it.booking.startsAt < b.startsAt &&
                    (it.booking.status == BookingStatus.COMPLETED || it.booking.status.active)
            },
            onlineTipMinor = tips[item.token] ?: 0,
            zone = b.zone,
            waitingEarlier = item.token in earlier,
            deletionRequested = item.token in forgotten,
            onTheWayAt = onTheWay[item.token],
            membershipName = planOf(b.customer.id)?.name.orEmpty(),
            includedLeft = planOf(b.customer.id)?.let { plan ->
                val month = b.startsAt.atZone(zone).toLocalDate().withDayOfMonth(1)
                maxOf(0, plan.includedPerMonth - bookings.count {
                    it.booking.customer.id == b.customer.id && it.booking.status.active &&
                        it.booking.startsAt.atZone(zone).toLocalDate().withDayOfMonth(1) == month
                })
            } ?: 0,
            note = visitNotes[item.token].orEmpty(),
            lateMinutes = visitLate[item.token],
            messagesOff = item.token in visitQuiet,
            openSpots = visitSpots[item.token]?.first ?: 0,
            openNote = visitSpots[item.token]?.second.orEmpty(),
            contactPreference = visitContact[item.token].orEmpty(),
            photos = visitPhotos[item.token] ?: 0,
            tier = tierOf(b.customer.id).first,
            tierPercent = tierOf(b.customer.id).second,
            refundedMinor = b.refundedMinor,
            askNps = moreValues["ask_nps"] == true,
            points = pointsOf[b.customer.id] ?: 0,
            pointValueMinor = moreLong("point_value_minor"),
            canRedeemPoints = canRedeem(b.customer.id),
            creditMinorLeft = clubCredit[b.customer.id] ?: 0,
            locationName = placeOf(b.resourceId)?.name.orEmpty(),
            locationAddress = placeOf(b.resourceId)?.address.orEmpty(),
            locationNote = placeOf(b.resourceId)?.note.orEmpty(),
            pendingForms = pendingFor(b.customer.id),
            delayMinutes = delayFor(b),
        )
    }

    /** What's left of the price after online payments, a gift card and payments here. */
    private fun restDue(item: DemoBooking): Long {
        val b = item.booking
        if (b.customerPackageId != null) return 0
        val online = payments.filter { it.bookingId == b.id && it.status == "approved" }.sumOf { it.amountMinor }
        return maxOf(0, b.priceMinor - online - b.giftCardMinor - b.counterPaidMinor)
    }

    private fun canPayRest(item: DemoBooking): Boolean =
        business.allowFullPayment && item.booking.status == BookingStatus.CONFIRMED && restDue(item) > 0 && item.booking.startsAt.isAfter(now())

    override suspend fun payRest(token: String): MyBooking = mutex.withLock {
        expireHolds()
        val item = mine(token)
        if (!canPayRest(item)) fail(409, "nothing_due")
        payments += DemoPayment(UUID.randomUUID().toString().replace("-", ""), item.booking.id, restDue(item), "pending", rest = true)
        view(mine(token))
    }

    /** The receipt, worked out as the server does. */
    private fun receiptOf(item: DemoBooking): Receipt {
        val b = current(item.booking)
        val paid = payments.filter { it.bookingId == b.id && it.status == "approved" }
        val people = if (b.seats > 1) " (${b.seats} personas)" else ""
        val extrasMinor = b.extras.sumOf { it.priceMinor } * b.seats
        val lines = buildList {
            add(ReceiptLine("${b.serviceName}$people", b.priceMinor + b.discountMinor - b.adjustmentMinor - extrasMinor))
            b.extras.forEach { add(ReceiptLine("${it.name}$people", it.priceMinor * b.seats)) }
            if (b.adjustmentMinor != 0L) add(ReceiptLine("Precio por horario", b.adjustmentMinor))
            if (b.discountMinor > 0) add(ReceiptLine(b.couponCode?.let { "Cupón $it" } ?: "Descuento", -b.discountMinor))
        }
        val online = paid.sumOf { it.amountMinor }
        val here = counter.filter { it.bookingId == b.id }
        val paidHere = here.sumOf { it.amountMinor }
        val pack = b.customerPackageId != null
        return Receipt(
            number = "${business.id}-${b.id.toString().padStart(6, '0')}",
            issuedAt = now(),
            businessName = business.name,
            businessAddress = business.profile.address,
            businessPhone = business.profile.phone,
            customerName = b.customer.fullName,
            customerPhone = b.customer.phone,
            serviceName = b.serviceName,
            resourceName = b.resourceName,
            startsAt = b.startsAt,
            endsAt = b.endsAt,
            timezone = zone,
            status = b.status,
            seats = b.seats,
            currency = b.currency,
            lines = lines,
            priceMinor = b.priceMinor,
            paidOnlineMinor = online,
            giftCardMinor = b.giftCardMinor,
            paidWithPackage = pack,
            dueMinor = if (pack) 0 else maxOf(0, b.priceMinor - online - b.giftCardMinor - paidHere),
            refundDue = b.refundDue,
            payments = paid.map { ReceiptPayment(it.paidAt ?: now(), it.amountMinor, "mock") } +
                here.filter { it.amountMinor > 0 }.map { ReceiptPayment(it.createdAt, it.amountMinor, it.method.api) },
            paidHereMinor = paidHere,
            tipsMinor = here.sumOf { it.tipMinor },
        )
    }

    // Payments at the business and the day's cash

    override suspend fun counterPayments(bookingId: Int): List<CounterPayment> = mutex.withLock {
        bookings.firstOrNull { it.booking.id == bookingId } ?: fail(404, "booking_not_found")
        counter.filter { it.bookingId == bookingId }
    }

    override suspend fun takePayment(bookingId: Int, method: CounterMethod, amountMinor: Long, tipMinor: Long, note: String): CounterPayment = mutex.withLock {
        val b = bookings.firstOrNull { it.booking.id == bookingId }?.booking ?: fail(404, "booking_not_found")
        if (amountMinor < 0 || tipMinor < 0 || amountMinor + tipMinor == 0L) fail(422, "invalid_amount")
        if (b.status == BookingStatus.CANCELLED || b.status == BookingStatus.EXPIRED) fail(409, "cancelled")
        val payment = CounterPayment(id(), b.id, b.resourceId, method, amountMinor, tipMinor, note.trim().take(200), now())
        counter += payment
        replace(b.copy(counterPaidMinor = b.counterPaidMinor + amountMinor))
        logActivity("payment_taken", b, amountMinor = amountMinor + tipMinor)
        payment
    }

    override suspend fun deleteCounterPayment(id: Int) = mutex.withLock {
        val payment = counter.firstOrNull { it.id == id } ?: fail(404, "payment_not_found")
        counter.remove(payment)
        val b = bookings.first { it.booking.id == payment.bookingId }.booking
        replace(b.copy(counterPaidMinor = maxOf(0, b.counterPaidMinor - payment.amountMinor)))
        logActivity("payment_undone", b, amountMinor = payment.amountMinor + payment.tipMinor)
        Unit
    }

    override suspend fun cash(day: LocalDate): CashDay = mutex.withLock {
        val start = day.atStartOfDay(zone).toInstant()
        val end = day.plusDays(1).atStartOfDay(zone).toInstant()
        val here = counter.filter { !it.createdAt.isBefore(start) && it.createdAt.isBefore(end) }
        val online = payments.filter { it.status == "approved" && it.paidAt != null && !it.paidAt!!.isBefore(start) && it.paidAt!!.isBefore(end) }
            .sumOf { it.amountMinor }
        val counterMinor = here.sumOf { it.amountMinor }
        val tips = here.sumOf { it.tipMinor }
        val sold = sales.filter { !it.createdAt.isBefore(start) && it.createdAt.isBefore(end) }
        val productsMinor = sold.sumOf { it.totalMinor }
        val byMethod = (here.map { Triple(it.method, it.amountMinor, it.tipMinor) } + sold.map { Triple(it.method, it.totalMinor, 0L) })
        CashDay(
            day = day,
            currency = business.currency,
            counterMinor = counterMinor,
            tipsMinor = tips,
            onlineMinor = online,
            totalMinor = counterMinor + tips + online + productsMinor,
            methods = byMethod.groupBy { it.first }.toSortedMap(compareBy { it.api }).map { (method, items) ->
                CashMethodTotal(method, items.sumOf { it.second }, items.sumOf { it.third }, items.size)
            },
            resources = here.groupBy { it.resourceId }.map { (id, items) ->
                CashResourceTotal(id, resources.firstOrNull { it.id == id }?.name.orEmpty(), items.sumOf { it.amountMinor }, items.sumOf { it.tipMinor })
            }.sortedBy { it.name },
            payments = here,
            productsMinor = productsMinor,
            sales = sold,
            expensesMinor = spending.filter { it.day == day }.sumOf { it.amountMinor },
            netMinor = counterMinor + online + productsMinor - spending.filter { it.day == day }.sumOf { it.amountMinor },
            expenses = spending.filter { it.day == day },
        )
    }

    private val counts = mutableMapOf<LocalDate, Triple<Long, Long, String>>()

    private fun countFor(day: LocalDate): CashCount {
        val start = day.atStartOfDay(zone).toInstant()
        val end = day.plusDays(1).atStartOfDay(zone).toInstant()
        fun inDay(at: Instant) = !at.isBefore(start) && at.isBefore(end)
        val cashIn = counter.filter { it.method == CounterMethod.CASH && inDay(it.createdAt) }.sumOf { it.amountMinor + it.tipMinor } +
            sales.filter { it.method == CounterMethod.CASH && inDay(it.createdAt) }.sumOf { it.totalMinor }
        val cashOut = spending.filter { it.day == day && it.method == CounterMethod.CASH }.sumOf { it.amountMinor }
        val saved = counts[day]
        return CashCount(day, business.currency, saved?.first ?: 0, cashIn, cashOut, saved?.second, saved?.third.orEmpty())
    }

    override suspend fun cashCount(day: LocalDate): CashCount = mutex.withLock { countFor(day) }

    override suspend fun saveCashCount(day: LocalDate, openingMinor: Long, countedMinor: Long, note: String): CashCount = mutex.withLock {
        if (openingMinor < 0 || countedMinor < 0 || note.trim().length > 200) fail(422, "invalid")
        counts[day] = Triple(openingMinor, countedMinor, note.trim())
        countFor(day)
    }

    override suspend fun expenses(from: LocalDate, to: LocalDate): List<Expense> = mutex.withLock {
        checkRange(from, to)
        spending.filter { it.day in from..to }.sortedWith(compareByDescending<Expense> { it.day }.thenByDescending { it.id })
    }

    private fun checkRange(from: LocalDate, to: LocalDate) {
        if (to < from || Duration.between(from.atStartOfDay(), to.atStartOfDay()).toDays() >= 366) fail(422, "invalid_range")
    }

    override suspend fun addExpense(day: LocalDate, category: String, description: String, amountMinor: Long, method: CounterMethod): Expense = mutex.withLock {
        if (category.isBlank() || amountMinor <= 0) fail(422, "invalid")
        Expense(id(), day, category.trim().take(40), description.trim().take(200), amountMinor, method).also { spending += it }
    }

    override suspend fun deleteExpense(id: Int) = mutex.withLock {
        if (!spending.removeIf { it.id == id }) fail(404, "expense_not_found")
    }

    override suspend fun results(from: LocalDate, to: LocalDate): Results = mutex.withLock {
        checkRange(from, to)
        fun local(at: Instant) = at.atZone(zone).toLocalDate()
        val income = mutableMapOf<LocalDate, Long>()
        var tips = 0L
        counter.filter { local(it.createdAt) in from..to }.forEach {
            income.merge(local(it.createdAt), it.amountMinor, Long::plus)
            tips += it.tipMinor
        }
        payments.filter { it.status == "approved" && it.paidAt != null && local(it.paidAt!!) in from..to }
            .forEach { income.merge(local(it.paidAt!!), it.amountMinor, Long::plus) }
        sales.filter { local(it.createdAt) in from..to }.forEach { income.merge(local(it.createdAt), it.totalMinor, Long::plus) }
        val spent = spending.filter { it.day in from..to }
        val byDay = spent.groupBy { it.day }.mapValues { (_, items) -> items.sumOf { it.amountMinor } }
        val incomeMinor = income.values.sum()
        val expensesMinor = spent.sumOf { it.amountMinor }
        Results(
            from, to, business.currency, incomeMinor, tips, expensesMinor, incomeMinor - expensesMinor,
            spent.groupBy { it.category }.map { (name, items) -> CategoryTotal(name, items.sumOf { it.amountMinor }) }
                .sortedWith(compareByDescending<CategoryTotal> { it.amountMinor }.thenBy { it.category }),
            (income.keys + byDay.keys).sorted().map { ResultDay(it, income[it] ?: 0, byDay[it] ?: 0) },
        )
    }

    override suspend fun products(): List<Product> = mutex.withLock {
        products.sortedWith(compareBy({ !it.active }, { it.name }))
    }

    override suspend fun createProduct(name: String, priceMinor: Long, stock: Int?): Product = mutex.withLock {
        if (name.isBlank() || priceMinor < 0 || (stock != null && stock < 0)) fail(422, "invalid")
        Product(id(), name.trim().take(80), priceMinor, stock).also { products += it }
    }

    override suspend fun updateProduct(id: Int, name: String?, priceMinor: Long?, stock: Int?, trackStock: Boolean?, active: Boolean?): Product = mutex.withLock {
        val index = products.indexOfFirst { it.id == id }.takeIf { it >= 0 } ?: fail(404, "product_not_found")
        var p = products[index]
        name?.let { p = p.copy(name = it.trim().take(80)) }
        priceMinor?.let { p = p.copy(priceMinor = it) }
        if (trackStock == false) p = p.copy(stock = null) else stock?.let { p = p.copy(stock = it) }
        active?.let { p = p.copy(active = it) }
        products[index] = p
        p
    }

    override suspend fun sellProduct(productId: Int, quantity: Int, method: CounterMethod, bookingId: Int?): ProductSale = mutex.withLock {
        val index = products.indexOfFirst { it.id == productId }.takeIf { it >= 0 } ?: fail(404, "product_not_found")
        val product = products[index]
        if (!product.active) fail(409, "product_inactive")
        if (quantity !in 1..1000) fail(422, "invalid")
        product.stock?.let { left ->
            if (left < quantity) fail(409, "out_of_stock")
            products[index] = product.copy(stock = left - quantity)
        }
        ProductSale(id(), productId, bookingId, quantity, product.priceMinor, method, now()).also { sales += it }
    }

    override suspend fun undoSale(id: Int) = mutex.withLock {
        val sale = sales.firstOrNull { it.id == id } ?: fail(404, "sale_not_found")
        sales.remove(sale)
        val index = products.indexOfFirst { it.id == sale.productId }
        if (index >= 0) products[index].stock?.let { products[index] = products[index].copy(stock = it + sale.quantity) }
    }

    override suspend fun receipt(token: String): Receipt = mutex.withLock {
        receiptOf(bookings.firstOrNull { it.token == token } ?: fail(404, "booking_not_found"))
    }

    override suspend fun receipt(bookingId: Int): Receipt = mutex.withLock {
        receiptOf(bookings.firstOrNull { it.booking.id == bookingId } ?: fail(404, "booking_not_found"))
    }

    private fun replace(updated: Booking): Booking {
        val index = bookings.indexOfFirst { it.booking.id == updated.id }
        bookings[index] = bookings[index].copy(booking = updated)
        return updated
    }

    private fun newPayment(b: Booking) {
        // A gift card may have paid part of the deposit already.
        payments += DemoPayment(UUID.randomUUID().toString().replace("-", ""), b.id, b.depositMinor - b.giftCardMinor, "pending")
    }

    // Messages, as the server's outbox: nothing is really sent.

    private fun whenText(at: Instant): String {
        val local = at.atZone(zone)
        val day = listOf("lun", "mar", "mié", "jue", "vie", "sáb", "dom")[local.dayOfWeek.value - 1]
        return "%s %d/%d %02d:%02d".format(day, local.dayOfMonth, local.monthValue, local.hour, local.minute)
    }

    private fun queue(kind: String, customer: Customer, body: String, sendAt: Instant, bookingId: Int?) {
        messages += DemoMessage(id(), kind, customer, bookingId, body, sendAt)
    }

    private fun cancelReminders(bookingId: Int) {
        val now = now()
        messages.filter { it.bookingId == bookingId && it.kind == "reminder" && it.sendAt.isAfter(now) }.forEach { it.cancelled = true }
    }

    private fun scheduleReminder(b: Booking) {
        cancelReminders(b.id)
        if (business.reminderHours <= 0) return
        val sendAt = b.startsAt.minus(Duration.ofHours(business.reminderHours.toLong()))
        if (!sendAt.isAfter(now())) return
        queue(
            "reminder",
            b.customer,
            "Hola ${b.customer.fullName}, te recordamos tu turno de ${b.serviceName} en ${business.name}: ${whenText(b.startsAt)}. " +
                "Si no podés venir, cancelalo o confirmá que venís con el link de tu reserva.",
            sendAt,
            b.id,
        )
    }

    /** An invitation to book again, the service's days after the visit, for those who accept promotions. */
    private fun scheduleRebook(b: Booking) {
        val service = services.firstOrNull { it.id == b.serviceId } ?: return
        if (service.rebookDays <= 0 || b.customer.id !in acceptsMarketing) return
        val sendAt = maxOf(now(), b.endsAt).plus(Duration.ofDays(service.rebookDays.toLong()))
        queue(
            "rebook",
            b.customer,
            "Hola ${b.customer.fullName}, ya pasaron ${service.rebookDays} días desde tu ${service.name} en ${business.name}. " +
                "Si querés repetir, reservá acá: $WEB/${business.slug}",
            sendAt,
            b.id,
        )
    }

    /** The next time a birthday comes, today included; February 29 is the 28th in other years. */
    private fun nextBirthday(month: Int, day: Int, today: LocalDate): LocalDate =
        listOf(today.year, today.year + 1).map { year ->
            runCatching { LocalDate.of(year, month, day) }.getOrElse { LocalDate.of(year, 2, 28) }
        }.first { !it.isBefore(today) }

    private fun scheduleBirthday(customer: Customer) {
        val now = now()
        messages.filter { it.kind == "birthday" && it.customer.id == customer.id && !it.cancelled && it.sendAt.isAfter(now) }.forEach { it.cancelled = true }
        val (month, day) = birthdays[customer.id] ?: return
        if (!business.birthdayGreeting || customer.id !in acceptsMarketing) return
        val today = now.atZone(zone).toLocalDate()
        var sendAt = nextBirthday(month, day, today).atTime(10, 0).atZone(zone).toInstant()
        if (!sendAt.isAfter(now)) sendAt = nextBirthday(month, day, today.plusDays(1)).atTime(10, 0).atZone(zone).toInstant()
        val template = business.birthdayMessage.ifBlank { "¡Feliz cumpleaños, {nombre}! Te saludamos desde {negocio}." }
        queue("birthday", customer, template.replace("{nombre}", customer.fullName).replace("{negocio}", business.name), sendAt, null)
    }

    private fun refreshBirthdays() {
        if (!business.birthdayGreeting) return
        val now = now()
        customers.filter { it.id in birthdays && it.id in acceptsMarketing }
            .filter { c -> messages.none { it.kind == "birthday" && it.customer.id == c.id && !it.cancelled && it.sendAt.isAfter(now) } }
            .forEach(::scheduleBirthday)
    }

    override suspend fun birthdays(days: Int): List<UpcomingBirthday> = mutex.withLock {
        val today = now().atZone(zone).toLocalDate()
        customers.mapNotNull { c ->
            val (month, day) = birthdays[c.id] ?: return@mapNotNull null
            val until = Duration.between(today.atStartOfDay(), nextBirthday(month, day, today).atStartOfDay()).toDays().toInt()
            if (until <= days) UpcomingBirthday(c.id, c.fullName, "%02d-%02d".format(month, day), until) else null
        }.sortedWith(compareBy({ it.daysUntil }, { it.fullName }))
    }

    private fun cancelRebook(which: (DemoMessage) -> Boolean) {
        val now = now()
        messages.filter { it.kind == "rebook" && !it.cancelled && it.sendAt.isAfter(now) && which(it) }.forEach { it.cancelled = true }
    }

    private fun offerFreedTime(serviceId: Int, startsAt: Instant) {
        val day = startsAt.atZone(zone).toLocalDate()
        val service = service(serviceId)
        waiting.filter { it.serviceId == serviceId && it.day == day && it.notifiedAt == null }.forEach { entry ->
            val customer = customers.first { it.id == entry.customerId }
            queue(
                "waitlist",
                customer,
                "Hola ${customer.fullName}, se liberó un horario de ${service.name} en ${business.name} para el ${whenText(startsAt)}. " +
                    "Reservalo en $WEB/${business.slug} antes de que lo tome otro.",
                now(),
                null,
            )
            entry.notifiedAt = now()
        }
    }

    /** The messages a change sends, as the server does: [before] is null for a new booking. */
    private fun changed(
        b: Booking,
        before: BookingStatus?,
        token: String? = null,
        movedFrom: Instant? = null,
        byCustomer: Boolean = false,
        checkoutUrl: String? = null,
    ) {
        val hello = "Hola ${b.customer.fullName}"
        val what = "${b.serviceName} en ${business.name}, ${whenText(b.startsAt)}"
        val link = token?.let { " Tu reserva: $WEB/turno/$it" }.orEmpty()
        val now = b.status
        val message: Pair<String, String>? = when {
            before == null && now == BookingStatus.CONFIRMED -> "booked" to "$hello, tu turno de $what está confirmado.$link"
            before == null && now == BookingStatus.PENDING_APPROVAL ->
                "requested" to "$hello, recibimos tu pedido de turno de $what. Te avisamos cuando el negocio lo acepte.$link"
            before == null -> null
            movedFrom != null && now.active -> "moved" to "$hello, tu turno pasó a $what.$link"
            before == now -> null
            now == BookingStatus.CONFIRMED -> "confirmed" to "$hello, tu turno de $what está confirmado."
            now == BookingStatus.PENDING_DEPOSIT && before == BookingStatus.PENDING_APPROVAL ->
                "deposit_requested" to "$hello, el negocio aceptó tu turno de $what. Para confirmarlo falta la seña." +
                    checkoutUrl?.let { " Pagá la seña acá: $it" }.orEmpty()
            now == BookingStatus.COMPLETED ->
                "review_request" to "$hello, ${business.thanksMessage.ifBlank { "gracias por venir a ${business.name}." }} ¿Cómo te fue? Podés dejar tu reseña con el link de tu reserva."
            now == BookingStatus.CANCELLED && before == BookingStatus.PENDING_APPROVAL ->
                "rejected" to "$hello, el negocio no pudo tomar tu turno de $what. Podés elegir otro horario en $WEB/${business.slug}"
            now == BookingStatus.CANCELLED ->
                "cancelled" to if (byCustomer) "$hello, cancelaste tu turno de $what." else "$hello, el negocio canceló tu turno de $what."
            else -> null
        }
        message?.let { (kind, body) -> queue(kind, b.customer, body, now(), b.id) }
        if (now == BookingStatus.COMPLETED && before != now && business.loyaltyVisits > 0 &&
            stamps(b.customer.id).first == business.loyaltyVisits
        ) {
            val reward = business.loyaltyReward.takeIf { it.isNotBlank() }?.let { " Tu premio: $it." }.orEmpty()
            queue("loyalty", b.customer, "$hello, ¡completaste tu tarjeta de ${business.name}!$reward Te lo damos en tu próxima visita.", now(), b.id)
        }
        if (now == BookingStatus.COMPLETED && before != now) {
            earnPoints(b)
        } else if (before == BookingStatus.COMPLETED && now != before) {
            undoPoints(b.id)
        }
        hookEvent(
            when {
                before == null -> "booking.created"
                movedFrom != null && now.active -> "booking.moved"
                before == now -> null
                now == BookingStatus.COMPLETED -> "booking.completed"
                now == BookingStatus.NO_SHOW -> "booking.no_show"
                now == BookingStatus.CANCELLED -> "booking.cancelled"
                else -> null
            },
            b.id,
        )
        runAutomations(
            when {
                before == null -> "booking.created"
                movedFrom != null || before == now -> null
                now == BookingStatus.COMPLETED -> "booking.completed"
                now == BookingStatus.NO_SHOW -> "booking.no_show"
                now == BookingStatus.CANCELLED -> "booking.cancelled"
                else -> null
            },
            b,
        )
        if (before == null && now != BookingStatus.CANCELLED) formsFor(b)
        if (now == BookingStatus.COMPLETED && before != now) {
            scheduleRebook(b)
        } else if (before == BookingStatus.COMPLETED && now != before) {
            cancelRebook { it.bookingId == b.id }
        }
        if (before == null && now.active) cancelRebook { it.customer.id == b.customer.id }
        if (before?.active == true && (now == BookingStatus.CANCELLED || now == BookingStatus.EXPIRED)) {
            val index = bookings.indexOfFirst { it.booking.id == b.id }
            bookings[index] = released(bookings[index])
        }
        if (now == BookingStatus.PENDING_DEPOSIT && before != now) {
            b.holdExpiresAt?.let { until ->
                val sendAt = until.minus(Duration.ofMinutes(10))
                if (Duration.between(now(), sendAt) >= Duration.ofMinutes(10)) {
                    val time = until.atZone(zone).toLocalTime().let { "%02d:%02d".format(it.hour, it.minute) }
                    queue(
                        "deposit_reminder",
                        b.customer,
                        "$hello, tu turno de ${b.serviceName} en ${business.name} sigue reservado hasta las $time. " +
                            "Si no se paga la seña antes, el horario se libera.$link",
                        sendAt,
                        b.id,
                    )
                }
            }
        } else if (before == BookingStatus.PENDING_DEPOSIT && now != before) {
            val at = now()
            messages.filter { it.bookingId == b.id && it.kind == "deposit_reminder" && it.sendAt.isAfter(at) }.forEach { it.cancelled = true }
        }
        if (now.active) {
            if (before == null || movedFrom != null || !before.active) scheduleReminder(b)
        } else {
            cancelReminders(b.id)
        }
        if (before?.active == true && !now.active) {
            offerFreedTime(b.serviceId, b.startsAt)
        } else if (movedFrom != null) {
            offerFreedTime(b.serviceId, movedFrom)
        }
    }

    private fun statusOf(message: DemoMessage): MessageStatus {
        val booking = message.bookingId?.let { id -> bookings.firstOrNull { it.booking.id == id }?.booking }
        return when {
            message.cancelled -> MessageStatus.CANCELLED
            message.sendAt.isAfter(now()) -> MessageStatus.SCHEDULED
            message.kind == "reminder" && booking != null && !booking.status.active -> MessageStatus.SKIPPED
            message.kind == "deposit_reminder" && booking != null && booking.status != BookingStatus.PENDING_DEPOSIT -> MessageStatus.SKIPPED
            else -> MessageStatus.SENT
        }
    }

    // Panel

    override suspend fun business(): Business = mutex.withLock { business }

    override suspend fun saveFaq(items: List<FaqItem>): Business = mutex.withLock {
        if (items.size > 15 || items.any { it.question.isBlank() || it.answer.isBlank() }) fail(422, "invalid")
        business = business.copy(faq = items.map { FaqItem(it.question.trim().take(200), it.answer.trim().take(1000)) })
        business
    }

    override suspend fun setOnlinePaused(paused: Boolean): Business = mutex.withLock {
        business = business.copy(onlinePaused = paused, onlinePausedUntil = null)
        business
    }

    override suspend fun updateBusiness(settings: BusinessSettings): Business = mutex.withLock {
        business = business.copy(
            name = settings.name,
            profile = settings.profile,
            requiresApproval = settings.requiresApproval,
            slotStepMinutes = settings.slotStepMinutes,
            minNoticeMinutes = settings.minNoticeMinutes,
            maxDaysAhead = settings.maxDaysAhead,
            depositHoldMinutes = settings.depositHoldMinutes,
            cancelUntilHours = settings.cancelUntilHours,
            reminderHours = settings.reminderHours,
            loyaltyVisits = settings.loyaltyVisits.coerceIn(0, 100),
            loyaltyReward = settings.loyaltyReward.trim().take(120),
            allowFullPayment = settings.allowFullPayment,
            noShowLimit = settings.noShowLimit.coerceIn(0, 20),
            noShowRule = settings.noShowRule,
            maxActiveBookings = settings.maxActiveBookings.coerceIn(0, 50),
            bookingPolicy = settings.bookingPolicy.trim().take(1000),
            announcement = settings.announcement.trim().take(300),
            onlinePaused = settings.onlinePaused,
            onlinePausedUntil = settings.onlinePausedUntil.takeIf { settings.onlinePaused },
            thanksMessage = settings.thanksMessage.trim().take(300),
            monthlyGoalMinor = settings.monthlyGoalMinor.coerceAtLeast(0),
            birthdayGreeting = settings.birthdayGreeting,
            birthdayMessage = settings.birthdayMessage.trim().take(300),
            brandColor = settings.brandColor.takeIf { ServiceColors.argb(it) != null }.orEmpty(),
        )
        val now = now()
        messages.filter { it.kind == "birthday" && !it.cancelled && it.sendAt.isAfter(now) }.forEach { it.cancelled = true }
        refreshBirthdays()
        business
    }

    /** The rule a customer falls under for their no-shows, if any. */
    private fun noShowRuleFor(customerId: Int): NoShowRule? {
        if (business.noShowLimit <= 0) return null
        val missed = bookings.count { it.booking.customer.id == customerId && current(it.booking).status == BookingStatus.NO_SHOW }
        return if (missed >= business.noShowLimit) business.noShowRule else null
    }

    override suspend fun closures(): List<Block> = mutex.withLock { closures.sortedBy { it.startsAt } }

    override suspend fun addClosure(startsAt: Instant, endsAt: Instant, reason: String): Block = mutex.withLock {
        if (!startsAt.isBefore(endsAt)) fail(422, "invalid")
        Block(id(), startsAt, endsAt, reason).also { closures += it }
    }

    override suspend fun deleteClosure(id: Int) = mutex.withLock {
        if (!closures.removeAll { it.id == id }) fail(404, "closure_not_found")
    }

    override suspend fun timeOff(resourceId: Int): List<Block> = mutex.withLock {
        resource(resourceId)
        timeOff[resourceId].orEmpty().sortedBy { it.startsAt }
    }

    override suspend fun addTimeOff(resourceId: Int, startsAt: Instant, endsAt: Instant, reason: String): Block = mutex.withLock {
        resource(resourceId)
        if (!startsAt.isBefore(endsAt)) fail(422, "invalid")
        Block(id(), startsAt, endsAt, reason).also { timeOff.getOrPut(resourceId) { mutableListOf() } += it }
    }

    override suspend fun deleteTimeOff(resourceId: Int, id: Int) = mutex.withLock {
        if (timeOff[resourceId]?.removeAll { it.id == id } != true) fail(404, "time_off_not_found")
    }

    override suspend fun reviewBookings(): List<ReviewItem> = mutex.withLock {
        expireHolds()
        val now = now()
        val all = bookings.map { current(it.booking) }
        val byStart = compareBy<Booking>({ it.startsAt }, { it.id })
        val approve = all.filter { it.status == BookingStatus.PENDING_APPROVAL && !it.startsAt.isBefore(now) }.sortedWith(byStart)
        val refund = all.filter { it.refundDue }.sortedWith(byStart)
        val close = all.filter {
            it.status == BookingStatus.CONFIRMED && !it.endsAt.isAfter(now) && it.endsAt.isAfter(now.minus(Duration.ofDays(14)))
        }.sortedWith(byStart.reversed())
        (approve.map { ReviewItem(ReviewReason.APPROVE, it) } + refund.map { ReviewItem(ReviewReason.REFUND, it) } + close.map { ReviewItem(ReviewReason.CLOSE, it) }).take(100)
    }

    override suspend fun searchBookings(text: String): List<Booking> = mutex.withLock {
        val query = text.trim()
        if (query.length !in 2..80) fail(422, "invalid")
        expireHolds()
        val digits = query.filter(Char::isDigit)
        val found = bookings.map { current(it.booking) }.filter { b ->
            b.customer.fullName.contains(query, ignoreCase = true) ||
                b.customer.email.orEmpty().contains(query, ignoreCase = true) ||
                (digits.length >= 3 && b.customer.phone.filter(Char::isDigit).contains(digits))
        }
        val now = now()
        val upcoming = found.filter { !it.startsAt.isBefore(now) }.sortedWith(compareBy({ it.startsAt }, { it.id }))
        val past = found.filter { it.startsAt.isBefore(now) }.sortedWith(compareByDescending<Booking> { it.startsAt }.thenByDescending { it.id })
        (upcoming + past).take(50)
    }

    private val dayNotes = mutableMapOf<LocalDate, String>()

    override suspend fun dayNote(day: LocalDate): String = mutex.withLock { dayNotes[day].orEmpty() }

    override suspend fun saveDayNote(day: LocalDate, body: String): String = mutex.withLock {
        val text = body.trim()
        if (text.length > 500) fail(422, "invalid")
        if (text.isEmpty()) dayNotes.remove(day) else dayNotes[day] = text
        text
    }

    override suspend fun sendDayNotice(day: LocalDate, body: String): Int = mutex.withLock {
        val text = body.trim()
        if (text.length !in 5..500) fail(422, "invalid")
        expireHolds()
        val from = day.atStartOfDay(zone).toInstant()
        val to = day.plusDays(1).atStartOfDay(zone).toInstant()
        val booked = bookings.map { current(it.booking) }
            .filter { it.status.active && !it.startsAt.isBefore(from) && it.startsAt.isBefore(to) }
            .distinctBy { it.customer.id }
        if (booked.isEmpty()) fail(422, "no_recipients")
        val at = now()
        booked.forEach { queue("notice", it.customer, "Hola ${it.customer.fullName.substringBefore(' ')}, un aviso de ${business.name}: $text", at, it.id) }
        booked.size
    }

    override suspend fun bookings(day: LocalDate): List<Booking> = mutex.withLock {
        expireHolds()
        val from = day.atStartOfDay(zone).toInstant()
        val to = day.plusDays(1).atStartOfDay(zone).toInstant()
        val all = bookings.map { current(it.booking) }
        all.filter { !it.startsAt.isBefore(from) && it.startsAt.isBefore(to) }
            .sortedWith(compareBy({ it.startsAt }, { it.id }))
            .map { b -> b.copy(visitsBefore = all.count { it.customer.id == b.customer.id && it.status == BookingStatus.COMPLETED && it.startsAt.isBefore(b.startsAt) }) }
    }

    override suspend fun setStaffNote(id: Int, note: String): Booking = mutex.withLock {
        val text = note.trim()
        if (text.length > 1000) fail(422, "invalid")
        val b = bookings.firstOrNull { it.booking.id == id }?.booking ?: fail(404, "booking_not_found")
        if (b.staffNote != text) logActivity("staff_note", b)
        replace(b.copy(staffNote = text))
    }

    override suspend fun completePast(day: LocalDate): Int = mutex.withLock {
        expireHolds()
        val from = day.atStartOfDay(zone).toInstant()
        val to = day.plusDays(1).atStartOfDay(zone).toInstant()
        val at = now()
        val done = bookings.map { current(it.booking) }.filter {
            it.status == BookingStatus.CONFIRMED && !it.startsAt.isBefore(from) && it.startsAt.isBefore(to) && !it.endsAt.isAfter(at)
        }
        done.forEach { b ->
            val attended = b.copy(status = BookingStatus.COMPLETED, holdExpiresAt = null)
            replace(attended)
            changed(attended, BookingStatus.CONFIRMED)
            logActivity("status_changed", attended, attended.status.api)
        }
        done.size
    }

    override suspend fun setStatus(id: Int, status: BookingStatus, depositPaid: Boolean?, refundDue: Boolean?, cancelReason: String): Booking = mutex.withLock {
        expireHolds()
        var b = bookings.firstOrNull { it.booking.id == id }?.booking ?: fail(404, "booking_not_found")
        val before = b.status
        if (status != b.status) {
            if (!Transitions.can(b.status, status)) fail(409, "invalid_transition")
            if (b.status == BookingStatus.PENDING_APPROVAL && status == BookingStatus.CONFIRMED &&
                b.depositMinor > 0 && !b.depositPaid && depositPaid != true
            ) {
                val waiting = b.copy(
                    status = BookingStatus.PENDING_DEPOSIT,
                    holdExpiresAt = now().plus(Duration.ofMinutes(business.depositHoldMinutes.toLong())),
                )
                newPayment(waiting)
                replace(waiting)
                changed(waiting, BookingStatus.PENDING_APPROVAL, checkoutUrl = "demo://pagar/${payments.last().reference}")
                logActivity("status_changed", waiting, waiting.status.api)
                return@withLock waiting
            }
            val paid = b.depositPaid || depositPaid == true
            b = b.copy(
                status = status,
                cancelledBy = if (status == BookingStatus.CANCELLED) CancelledBy.BUSINESS else b.cancelledBy,
                refundDue = if (status == BookingStatus.CANCELLED) paid else b.refundDue,
                cancelReason = if (status == BookingStatus.CANCELLED) cancelReason.trim().take(200) else b.cancelReason,
                holdExpiresAt = null,
            )
        }
        depositPaid?.let { b = b.copy(depositPaid = it) }
        refundDue?.let { b = b.copy(refundDue = it) }
        replace(b)
        changed(b, before)
        if (b.status != before) logActivity("status_changed", b, b.status.api)
        bookings.first { it.booking.id == id }.booking
    }

    override suspend fun book(
        serviceId: Int,
        resourceId: Int,
        startsAt: Instant,
        customer: CustomerInput,
        note: String,
        seats: Int,
        extraIds: List<Int>,
    ): Booking = mutex.withLock {
        expireHolds()
        val service = service(serviceId)
        if (resourceId !in service.resourceIds) fail(404, "resource_not_found")
        val resource = resource(resourceId)
        val added = chosenExtras(service, extraIds)
        val base = basePrice(service, resourceId)
        val adjustment = Pricing.adjustment(base, ruleFor(service, startsAt)?.percent)
        val end = startsAt.plus(Duration.ofMinutes((service.durationMinutes + added.sumOf { it.minutes }).toLong()))
        val blockedUntil = end.plus(Duration.ofMinutes(service.bufferMinutes.toLong()))
        val key = takeSeats(service, resourceId, startsAt, seats)
        if (!overbookNext && clashes(resourceId, startsAt, blockedUntil, null, key)) fail(409, "slot_taken")
        val b = Booking(
            id = id(),
            createdAt = now(),
            status = BookingStatus.CONFIRMED,
            serviceId = service.id,
            serviceName = service.name,
            resourceId = resource.id,
            resourceName = resource.name,
            customer = customerFor(customer),
            startsAt = startsAt,
            endsAt = end,
            priceMinor = (base + adjustment + added.sumOf { it.priceMinor }) * seats,
            depositMinor = 0,
            currency = business.currency,
            depositPaid = false,
            refundDue = false,
            holdExpiresAt = null,
            note = note,
            cancelledBy = null,
            online = false,
            seats = seats,
            extras = added.map { BookedExtra(it.name, it.priceMinor, it.minutes) },
            adjustmentMinor = adjustment * seats,
        )
        bookings += DemoBooking(b, UUID.randomUUID().toString(), blockedUntil, classKey = key)
        changed(b, null)
        logActivity("booking_created", b)
        b
    }

    override suspend fun bookWeekly(
        serviceId: Int,
        resourceId: Int,
        startsAt: Instant,
        customer: CustomerInput,
        note: String,
        count: Int,
        everyWeeks: Int,
    ): WeeklySeries = mutex.withLock {
        if (count !in 2..52 || everyWeeks !in 1..4) fail(422, "invalid_series")
        expireHolds()
        val service = service(serviceId)
        if (resourceId !in service.resourceIds) fail(404, "resource_not_found")
        val resource = resource(resourceId)
        val who = customerFor(customer)
        val first = startsAt.atZone(zone)
        val seriesId = UUID.randomUUID().toString().replace("-", "").take(16)
        val created = mutableListOf<Booking>()
        val skipped = mutableListOf<Instant>()
        for (n in 0 until count) {
            val start = first.plusWeeks((n * everyWeeks).toLong()).toInstant()
            val end = start.plus(Duration.ofMinutes(service.durationMinutes.toLong()))
            val blockedUntil = end.plus(Duration.ofMinutes(service.bufferMinutes.toLong()))
            val key = classKey(service, resourceId, start)
            val full = key != null && runCatching { takeSeats(service, resourceId, start, 1) }.isFailure
            if (full || clashes(resourceId, start, blockedUntil, null, key)) {
                skipped += start
                continue
            }
            val b = Booking(
                id = id(),
                createdAt = now(),
                status = BookingStatus.CONFIRMED,
                serviceId = service.id,
                serviceName = service.name,
                resourceId = resource.id,
                resourceName = resource.name,
                customer = who,
                startsAt = start,
                endsAt = end,
                priceMinor = service.priceMinor,
                depositMinor = 0,
                currency = business.currency,
                depositPaid = false,
                refundDue = false,
                holdExpiresAt = null,
                note = note,
                cancelledBy = null,
                online = false,
                seriesId = seriesId,
            )
            bookings += DemoBooking(b, UUID.randomUUID().toString(), blockedUntil, classKey = key)
            // One message for the series; each booking still gets its reminder.
            if (created.isEmpty()) changed(b, null) else scheduleReminder(b)
            created += b
        }
        created.firstOrNull()?.let { logActivity("series_created", it, amountMinor = created.size.toLong()) }
        WeeklySeries(seriesId, created, skipped)
    }

    override suspend fun cancelSeries(bookingId: Int): Int = mutex.withLock {
        expireHolds()
        val b = bookings.firstOrNull { it.booking.id == bookingId }?.booking ?: fail(404, "booking_not_found")
        val series = b.seriesId ?: fail(409, "not_in_series")
        val later = bookings.map { it.booking }.filter { it.seriesId == series && !it.startsAt.isBefore(b.startsAt) && it.status.active }
        later.forEach { item ->
            val cancelled = replace(item.copy(status = BookingStatus.CANCELLED, cancelledBy = CancelledBy.BUSINESS, holdExpiresAt = null, refundDue = item.depositPaid))
            changed(cancelled, item.status)
        }
        if (later.isNotEmpty()) logActivity("series_cancelled", b, amountMinor = later.size.toLong())
        later.size
    }

    override suspend fun move(id: Int, startsAt: Instant, resourceId: Int?): Booking = mutex.withLock {
        expireHolds()
        val b = bookings.firstOrNull { it.booking.id == id }?.booking ?: fail(404, "booking_not_found")
        if (!b.status.active) fail(409, "not_active")
        val target = resource(resourceId ?: b.resourceId)
        if (target.id !in service(b.serviceId).resourceIds) fail(404, "resource_not_found")
        val end = startsAt.plus(Duration.between(b.startsAt, b.endsAt))
        val blockedUntil = end.plus(extraOf(b.serviceId))
        val key = takeSeats(service(b.serviceId), target.id, startsAt, b.seats, except = b.id)
        if (clashes(target.id, startsAt, blockedUntil, b.id, key)) fail(409, "slot_taken")
        val index = bookings.indexOfFirst { it.booking.id == id }
        bookings[index] = bookings[index].copy(blockedUntil = blockedUntil, classKey = key)
        val moved = replace(b.copy(resourceId = target.id, resourceName = target.name, startsAt = startsAt, endsAt = end))
        if (startsAt != b.startsAt) changed(moved, b.status, movedFrom = b.startsAt)
        logActivity("booking_moved", moved, movedTo = startsAt)
        moved
    }

    override suspend fun customers(search: String, tag: String?, inactiveDays: Int?): List<CustomerCard> = mutex.withLock {
        expireHolds()
        val needle = search.trim()
        customers
            .filter { c -> needle.isEmpty() || listOfNotNull(c.fullName, c.phone, c.email).any { it.contains(needle, ignoreCase = true) } }
            .filter { c -> tag == null || tag in c.tags }
            .filter { c -> inactiveDays == null || inactive(c.id, inactiveDays) }
            .sortedBy { it.fullName }
            .map { card(it, withHistory = false) }
    }

    override suspend fun customer(id: Int): CustomerCard = mutex.withLock {
        expireHolds()
        card(customers.firstOrNull { it.id == id } ?: fail(404, "customer_not_found"), withHistory = true)
    }

    override suspend fun updateCustomer(id: Int, update: CustomerUpdate): CustomerCard = mutex.withLock {
        val index = customers.indexOfFirst { it.id == id }.takeIf { it >= 0 } ?: fail(404, "customer_not_found")
        var customer = customers[index]
        update.tags?.let { tags -> customer = customer.copy(tags = Tags.parse(tags.joinToString(","))) }
        update.trusted?.let { customer = customer.copy(trusted = it) }
        update.alert?.let { text ->
            if (text.trim().length > 200) fail(422, "invalid")
            customer = customer.copy(alert = text.trim())
        }
        customers[index] = customer
        update.notes?.let { customerNotes[id] = it.trim() }
        update.blocked?.let { if (it) blockedCustomers += id else blockedCustomers -= id }
        update.acceptsMarketing?.let { if (it) acceptsMarketing += id else acceptsMarketing -= id }
        update.birthday?.let { text ->
            if (text.isEmpty()) {
                birthdays.remove(id)
            } else {
                val parts = text.split("-").mapNotNull { it.toIntOrNull() }
                val valid = Regex("""\d{2}-\d{2}""").matches(text) && parts.size == 2 &&
                    runCatching { LocalDate.of(2000, parts[0], parts[1]) }.isSuccess
                if (!valid) fail(422, "invalid")
                birthdays[id] = parts[0] to parts[1]
            }
        }
        if (update.birthday != null || update.acceptsMarketing != null) scheduleBirthday(customer)
        card(customer, withHistory = true)
    }

    override suspend fun giveReward(customerId: Int): CustomerCard = mutex.withLock {
        val customer = customers.firstOrNull { it.id == customerId } ?: fail(404, "customer_not_found")
        if (!stamps(customerId).second) fail(409, "no_reward")
        rewardsUsed[customerId] = rewardsUsed.getOrDefault(customerId, 0) + 1
        card(customer, withHistory = true)
    }

    private fun audience(tag: String?, inactiveDays: Int?): List<Customer> = customers.filter {
        it.id in acceptsMarketing && it.id !in blockedCustomers &&
            (tag.isNullOrBlank() || tag in it.tags) && (inactiveDays == null || inactive(it.id, inactiveDays))
    }

    override suspend fun campaignAudience(tag: String?, inactiveDays: Int?): Int = mutex.withLock { audience(tag, inactiveDays).size }

    override suspend fun sendCampaign(body: String, tag: String?, inactiveDays: Int?): Campaign = mutex.withLock {
        val text = body.trim()
        if (text.length !in 5..500) fail(422, "invalid_body")
        val reached = audience(tag, inactiveDays)
        if (reached.isEmpty()) fail(422, "no_recipients")
        val now = now()
        reached.forEach { customer ->
            val first = customer.fullName.trim().split(" ").firstOrNull().orEmpty()
            queue(
                "campaign",
                customer,
                text.replace("{nombre}", first) + "\n${business.name}. Si no querés recibir más promociones, respondé BAJA.",
                now,
                null,
            )
        }
        Campaign(id(), text, tag?.ifBlank { null }, inactiveDays, reached.size, now).also { campaigns += it }
    }

    override suspend fun campaigns(): List<Campaign> = mutex.withLock { campaigns.sortedByDescending { it.id } }

    override suspend fun exportCustomers(): String = mutex.withLock {
        val header = "nombre,telefono,email,etiquetas,notas,turnos,atendidos,ausentes,cancelados,gastado,ultima_visita,acepta_promociones"
        val rows = customers.sortedBy { it.fullName }.map { customer ->
            val c = card(customer, withHistory = false)
            listOf(
                c.fullName, c.phone, c.email.orEmpty(), c.tags.joinToString("; "), c.notes,
                c.bookings, c.completed, c.noShows, c.cancelled, "%.2f".format(java.util.Locale.ROOT, c.spentMinor / 100.0),
                c.lastVisit?.atZone(zone)?.toLocalDate()?.toString().orEmpty(), if (c.acceptsMarketing) "si" else "no",
            ).joinToString(",") { Csv.cell(it.toString()) }
        }
        (listOf(header) + rows).joinToString("\n") + "\n"
    }

    override suspend fun exportCash(from: LocalDate, to: LocalDate): String = mutex.withLock {
        checkRange(from, to)
        val start = from.atStartOfDay(zone).toInstant()
        val end = to.plusDays(1).atStartOfDay(zone).toInstant()
        fun inRange(at: Instant) = !at.isBefore(start) && at.isBefore(end)
        fun money(minor: Long) = if (minor == 0L) "" else "%.2f".format(java.util.Locale.ROOT, minor / 100.0)
        fun who(bookingId: Int?): String = bookings.firstOrNull { it.booking.id == bookingId }?.booking
            ?.let { "${current(it).customer.fullName} · ${it.serviceName}" }.orEmpty()
        val names = mapOf(CounterMethod.CASH to "efectivo", CounterMethod.TRANSFER to "transferencia", CounterMethod.CARD to "tarjeta", CounterMethod.OTHER to "otro")
        // (when, kind, method, detail, income, expense, tip); an expense has a day and no time.
        val rows = mutableListOf<List<Any>>()
        counter.filter { inRange(it.createdAt) }.forEach {
            val detail = listOf(who(it.bookingId), it.note).filter(String::isNotBlank).joinToString(" · ")
            rows += listOf(it.createdAt, "cobro", names.getValue(it.method), detail, it.amountMinor, 0L, it.tipMinor)
        }
        payments.filter { it.status == "approved" && it.paidAt != null && inRange(it.paidAt!!) }.forEach {
            rows += listOf(it.paidAt!!, "online", "", who(it.bookingId), it.amountMinor, 0L, 0L)
        }
        sales.filter { inRange(it.createdAt) }.forEach { sale ->
            val name = products.firstOrNull { it.id == sale.productId }?.name.orEmpty()
            rows += listOf(sale.createdAt, "venta", names.getValue(sale.method), "$name x${sale.quantity}", sale.totalMinor, 0L, 0L)
        }
        spending.filter { it.day in from..to }.forEach {
            val detail = listOf(it.category, it.description).filter(String::isNotBlank).joinToString(" · ")
            rows += listOf(it.day.atStartOfDay(zone).toInstant(), "gasto", names.getValue(it.method), detail, 0L, it.amountMinor, 0L)
        }
        val lines = rows.sortedWith(compareBy({ it[0] as Instant }, { it[1] as String })).map { row ->
            val at = (row[0] as Instant).atZone(zone)
            listOf(
                at.toLocalDate().toString(),
                if (row[1] == "gasto") "" else "%02d:%02d".format(at.hour, at.minute),
                row[1], row[2], row[3], money(row[4] as Long), money(row[5] as Long), money(row[6] as Long),
            ).joinToString(",") { Csv.cell(it.toString()) }
        }
        (listOf("fecha,hora,tipo,medio,detalle,ingreso,gasto,propina") + lines).joinToString("\n") + "\n"
    }

    override suspend fun activity(from: LocalDate, to: LocalDate): List<ActivityEntry> = mutex.withLock {
        if (to < from || Duration.between(from.atStartOfDay(), to.atStartOfDay()).toDays() > 31) fail(422, "invalid_range")
        val start = from.atStartOfDay(zone).toInstant()
        val end = to.plusDays(1).atStartOfDay(zone).toInstant()
        activityLog.filter { !it.at.isBefore(start) && it.at.isBefore(end) }
            .sortedWith(compareByDescending<ActivityEntry> { it.at }.thenByDescending { it.id }).take(500)
    }

    override suspend fun reviews(): List<Review> = mutex.withLock { reviews.sortedByDescending { it.createdAt } }

    override suspend fun setReviewHidden(id: Int, hidden: Boolean): List<Review> = mutex.withLock {
        val index = reviews.indexOfFirst { it.id == id }.takeIf { it >= 0 } ?: fail(404, "review_not_found")
        reviews[index] = reviews[index].copy(hidden = hidden)
        reviews.sortedByDescending { it.createdAt }
    }

    override suspend fun replyToReview(id: Int, reply: String): List<Review> = mutex.withLock {
        val text = reply.trim()
        if (text.length > 500) fail(422, "invalid")
        val index = reviews.indexOfFirst { it.id == id }.takeIf { it >= 0 } ?: fail(404, "review_not_found")
        if (text != reviews[index].reply) reviews[index] = reviews[index].copy(reply = text, repliedAt = if (text.isEmpty()) null else now())
        reviews.sortedByDescending { it.createdAt }
    }

    override suspend fun report(from: LocalDate, to: LocalDate): Report = mutex.withLock {
        if (to < from || Duration.between(from.atStartOfDay(), to.atStartOfDay()).toDays() > 366) fail(422, "invalid_range")
        expireHolds()
        val start = from.atStartOfDay(zone).toInstant()
        val end = to.plusDays(1).atStartOfDay(zone).toInstant()
        val inRange = bookings.map { current(it.booking) }.filter { !it.startsAt.isBefore(start) && it.startsAt.isBefore(end) }
        fun count(status: BookingStatus) = inRange.count { it.status == status }
        val came = inRange.filter { it.status == BookingStatus.COMPLETED }
        val takesTime = inRange.filter { it.status in setOf(BookingStatus.CONFIRMED, BookingStatus.COMPLETED, BookingStatus.NO_SHOW) }
        val due = count(BookingStatus.COMPLETED) + count(BookingStatus.NO_SHOW)
        val days = generateSequence(from) { it.plusDays(1) }.takeWhile { it <= to }.toList()
        val resourceRows = resources.mapNotNull { resource ->
            val blocked = timeOff[resource.id].orEmpty() + closures
            val working = days.sumOf { day ->
                resource.hours.filter { it.weekday == day.dayOfWeek.value - 1 }.sumOf { range ->
                    Occupancy.openMinutes(day.atTime(range.starts).atZone(zone).toInstant(), day.atTime(range.ends).atZone(zone).toInstant(), blocked.map { it.startsAt to it.endsAt })
                }
            }
            val mine = takesTime.filter { it.resourceId == resource.id }
            // A group class takes its time once, however many booked it.
            val times = mine.distinctBy { b -> bookings.first { it.booking.id == b.id }.classKey ?: "booking:${b.id}" }
            val minutes = times.sumOf { Duration.between(it.startsAt, it.endsAt).toMinutes().toInt() }
            val earned = came.filter { it.resourceId == resource.id }.sumOf { it.priceMinor }
            if (working == 0 && mine.isEmpty()) {
                null
            } else {
                ResourceReport(
                    resource.id, resource.name, inRange.count { it.resourceId == resource.id }, minutes, working, Occupancy.ratio(minutes, working),
                    revenueMinor = earned,
                    commissionMinor = (earned * resource.commissionPercent + 50) / 100,
                )
            }
        }
        val cameIds = inRange.filter { it.status == BookingStatus.COMPLETED }.map { it.customer.id }.toSet()
        val serviceRows = inRange.groupBy { it.serviceId }.map { (serviceId, items) ->
            val done = items.filter { it.status == BookingStatus.COMPLETED }
            ServiceReport(serviceId, service(serviceId).name, items.size, done.size, done.sumOf { it.priceMinor })
        }.sortedWith(compareByDescending<ServiceReport> { it.revenueMinor }.thenByDescending { it.bookings })
        val firstVisit = bookings.groupBy { it.booking.customer.id }.mapValues { (_, items) -> items.minOf { it.booking.startsAt } }
        val periodReviews = reviews.filter { !it.createdAt.isBefore(start) && it.createdAt.isBefore(end) }
        Report(
            from = from,
            to = to,
            currency = business.currency,
            bookings = inRange.size,
            confirmed = count(BookingStatus.CONFIRMED),
            completed = count(BookingStatus.COMPLETED),
            noShows = count(BookingStatus.NO_SHOW),
            cancelled = count(BookingStatus.CANCELLED),
            expired = count(BookingStatus.EXPIRED),
            revenueMinor = came.sumOf { it.priceMinor },
            depositsMinor = inRange.filter { it.depositPaid }.sumOf { it.depositMinor },
            noShowRate = if (due > 0) count(BookingStatus.NO_SHOW).toDouble() / due else null,
            occupancy = Occupancy.ratio(resourceRows.sumOf { it.bookedMinutes }, resourceRows.sumOf { it.workingMinutes }),
            newCustomers = firstVisit.values.count { !it.isBefore(start) && it.isBefore(end) },
            ratingAverage = periodReviews.map { it.rating }.takeIf { it.isNotEmpty() }?.average(),
            reviews = periodReviews.size,
            services = serviceRows,
            categories = com.fodorico.turnos.domain.CategoryReport.of(serviceRows) { id -> service(id).category },
            customersCame = cameIds.size,
            returningCustomers = cameIds.count { id ->
                bookings.map { current(it.booking) }.any { it.customer.id == id && it.status == BookingStatus.COMPLETED && it.startsAt.isBefore(start) }
            },
            resources = resourceRows,
            onlineBookings = inRange.count { it.online && it.status != BookingStatus.EXPIRED },
            averageTicketMinor = came.takeIf { it.isNotEmpty() }?.let { list -> Math.round(list.sumOf { it.priceMinor }.toDouble() / list.size) },
            averageLeadHours = inRange.filter { it.online && it.status != BookingStatus.EXPIRED && it.createdAt != null && it.startsAt.isAfter(it.createdAt) }
                .map { Duration.between(it.createdAt, it.startsAt).toMinutes() / 60.0 }
                .takeIf { it.isNotEmpty() }?.average()?.let { Math.round(it * 10) / 10.0 },
            weekdays = (0..6).map { d -> inRange.count { it.status != BookingStatus.CANCELLED && it.status != BookingStatus.EXPIRED && it.startsAt.atZone(zone).dayOfWeek.value - 1 == d } },
            cancelReasons = inRange.filter { it.status == BookingStatus.CANCELLED }.groupingBy { it.cancelReason.trim() }.eachCount()
                .entries.sortedWith(compareBy({ -it.value }, { it.key })).map { com.fodorico.turnos.domain.ReasonCount(it.key, it.value) },
            panelBookings = inRange.count { !it.online && it.status != BookingStatus.EXPIRED },
            busyHours = BusyHours.of(inRange, zone),
            topCustomers = com.fodorico.turnos.domain.TopCustomers.of(inRange),
            monthGoal = business.monthlyGoalMinor.takeIf { it > 0 }?.let { goal ->
                val first = to.withDayOfMonth(1)
                val monthStart = first.atStartOfDay(zone).toInstant()
                val monthEnd = first.plusMonths(1).atStartOfDay(zone).toInstant()
                val earned = bookings.map { current(it.booking) }
                    .filter { it.status == BookingStatus.COMPLETED && !it.startsAt.isBefore(monthStart) && it.startsAt.isBefore(monthEnd) }
                    .sumOf { it.priceMinor }
                com.fodorico.turnos.domain.MonthGoal(first, goal, earned)
            },
            previous = run {
                val length = Duration.between(from.atStartOfDay(), to.atStartOfDay()).toDays() + 1
                val beforeTo = from.minusDays(1)
                val beforeFrom = beforeTo.minusDays(length - 1)
                val beforeStart = beforeFrom.atStartOfDay(zone).toInstant()
                val beforeEnd = from.atStartOfDay(zone).toInstant()
                com.fodorico.turnos.domain.PeriodTotals.of(
                    beforeFrom,
                    beforeTo,
                    bookings.map { current(it.booking) }.filter { !it.startsAt.isBefore(beforeStart) && it.startsAt.isBefore(beforeEnd) },
                )
            },
        )
    }

    override suspend fun staff(): List<StaffMember> = mutex.withLock { staff.toList() }

    override suspend fun addStaff(email: String, fullName: String, password: String): StaffMember = mutex.withLock {
        val address = email.trim().lowercase()
        if ("@" !in address) fail(422, "invalid_email")
        if (password.length < 10) fail(422, "invalid_password")
        if (staff.any { it.email == address }) fail(409, "email_taken")
        // The demo keeps no passwords: there's nobody to sign in.
        StaffMember(id(), address, fullName.trim(), owner = false, active = true).also { staff += it }
    }

    override suspend fun setStaffActive(id: Int, active: Boolean): StaffMember = mutex.withLock {
        val index = staff.indexOfFirst { it.id == id }.takeIf { it >= 0 } ?: fail(404, "user_not_found")
        if (staff[index].owner) fail(409, "cannot_change_owner")
        staff[index] = staff[index].copy(active = active)
        staff[index]
    }

    override suspend fun linkStaff(id: Int, resourceId: Int?): StaffMember = mutex.withLock {
        val index = staff.indexOfFirst { it.id == id }.takeIf { it >= 0 } ?: fail(404, "user_not_found")
        resourceId?.let { resource(it) }
        staff[index] = staff[index].copy(resourceId = resourceId)
        staff[index]
    }

    /** The demo is used as Rosa, the owner. */
    override suspend fun myResourceId(): Int? = mutex.withLock { staff.first { it.owner }.resourceId }

    override suspend fun setResourceCommission(id: Int, percent: Int): Resource = mutex.withLock {
        if (percent !in 0..100) fail(422, "invalid_commission")
        val index = resources.indexOfFirst { it.id == id }.takeIf { it >= 0 } ?: fail(404, "resource_not_found")
        resources[index].copy(commissionPercent = percent).also { resources[index] = it }
    }

    override suspend fun setResourceBio(id: Int, bio: String): Resource = mutex.withLock {
        val index = resources.indexOfFirst { it.id == id }.takeIf { it >= 0 } ?: fail(404, "resource_not_found")
        if (bio.trim().length > 300) fail(422, "validation")
        resources[index].copy(bio = bio.trim()).also { resources[index] = it }
    }

    override suspend fun calendarUrl(): String = mutex.withLock { "demo://agenda-$calendarVersion.ics" }

    override suspend fun rotateCalendar(): String = mutex.withLock {
        calendarVersion++
        "demo://agenda-$calendarVersion.ics"
    }

    override suspend fun messages(): List<Message> = mutex.withLock {
        expireHolds()
        refreshBirthdays()
        messages.sortedWith(compareByDescending<DemoMessage> { it.sendAt }.thenByDescending { it.id }).map {
            Message(it.id, it.kind, it.customer.phone, it.customer.fullName, it.bookingId, it.body, it.sendAt, statusOf(it))
        }
    }

    override suspend fun waitlist(): List<WaitlistEntry> = mutex.withLock {
        val today = LocalDate.now(clock.withZone(zone))
        waiting.filter { !it.day.isBefore(today) }.sortedBy { it.day }.map { entry ->
            val customer = customers.first { it.id == entry.customerId }
            WaitlistEntry(entry.id, entry.serviceId, service(entry.serviceId).name, entry.day, customer.fullName, customer.phone, entry.notifiedAt)
        }
    }

    override suspend fun deleteWaitlistEntry(id: Int) = mutex.withLock {
        if (!waiting.removeAll { it.id == id }) fail(404, "waitlist_entry_not_found")
    }

    override suspend fun services(): List<Service> = mutex.withLock { services.toList() }

    override suspend fun duplicateService(id: Int): Service = mutex.withLock {
        val original = services.firstOrNull { it.id == id } ?: fail(404, "service_not_found")
        val copy = original.copy(id = id(), name = "${original.name} (copia)".take(80), active = false)
        services += copy
        extras.filter { it.serviceId == original.id }.forEach { extras += it.copy(id = id(), serviceId = copy.id) }
        resourcePrices.filterKeys { it.first == original.id }.forEach { (key, price) -> resourcePrices[copy.id to key.second] = price }
        copy
    }

    override suspend fun createService(input: ServiceInput): Service = mutex.withLock {
        input.resourceIds.forEach { resource(it) }
        Service(id(), input.name, input.description, input.durationMinutes, input.priceMinor, input.depositKind, input.depositValue, true, input.resourceIds, input.bufferMinutes, input.questions, input.capacity.coerceIn(1, 200), input.rebookDays.coerceIn(0, 365), input.newCustomersOnly, input.color.takeIf { ServiceColors.argb(it) != null }.orEmpty(), input.category.trim().take(60), input.online, input.dailyLimit.coerceIn(0, 500), input.weekdays.filter { it in 0..6 }.distinct().sorted(), input.customerNote.trim().take(500), input.minNoticeMinutes?.coerceIn(0, 30 * 24 * 60), input.maxDaysAhead?.coerceIn(1, 365), input.priceFrom, input.cancelUntilHours?.coerceIn(0, 24 * 30))
            .also { services += it }
    }

    override suspend fun updateService(id: Int, input: ServiceInput): Service = mutex.withLock {
        val index = services.indexOfFirst { it.id == id }.takeIf { it >= 0 } ?: fail(404, "service_not_found")
        input.resourceIds.forEach { resource(it) }
        Service(id, input.name, input.description, input.durationMinutes, input.priceMinor, input.depositKind, input.depositValue, input.active, input.resourceIds, input.bufferMinutes, input.questions, input.capacity.coerceIn(1, 200), input.rebookDays.coerceIn(0, 365), input.newCustomersOnly, input.color.takeIf { ServiceColors.argb(it) != null }.orEmpty(), input.category.trim().take(60), input.online, input.dailyLimit.coerceIn(0, 500), input.weekdays.filter { it in 0..6 }.distinct().sorted(), input.customerNote.trim().take(500), input.minNoticeMinutes?.coerceIn(0, 30 * 24 * 60), input.maxDaysAhead?.coerceIn(1, 365), input.priceFrom, input.cancelUntilHours?.coerceIn(0, 24 * 30))
            .also { services[index] = it }
    }

    override suspend fun resources(): List<Resource> = mutex.withLock { resources.map { it.copy(locationId = placeAt[it.id]) } }

    override suspend fun createResource(name: String, kind: String): Resource = mutex.withLock {
        Resource(id(), name, kind).also { resources += it }
    }

    override suspend fun setResourceActive(id: Int, active: Boolean): Resource = mutex.withLock {
        val index = resources.indexOfFirst { it.id == id }.takeIf { it >= 0 } ?: fail(404, "resource_not_found")
        resources[index].copy(active = active).also { resources[index] = it }
    }

    override suspend fun specialDays(resourceId: Int): List<SpecialDay> = mutex.withLock { specialDaysOf(resourceId) }

    private fun specialDaysOf(resourceId: Int): List<SpecialDay> {
        resource(resourceId)
        val today = now().atZone(zone).toLocalDate()
        return specialHours.filterKeys { it.first == resourceId && it.second >= today }
            .map { (key, hours) -> SpecialDay(key.second, hours.sortedBy { it.starts }) }
            .sortedBy { it.day }
    }

    override suspend fun setSpecialDay(resourceId: Int, day: LocalDate, hours: List<SpecialRange>): List<SpecialDay> = mutex.withLock {
        resource(resourceId)
        val sorted = hours.sortedBy { it.starts }
        if (sorted.size > 10 || sorted.zipWithNext().any { (a, b) -> b.starts < a.ends }) fail(422, "invalid")
        if (sorted.isEmpty()) specialHours.remove(resourceId to day) else specialHours[resourceId to day] = sorted
        specialDaysOf(resourceId)
    }

    override suspend fun replaceHours(id: Int, hours: List<HoursRange>): Resource = mutex.withLock {
        val index = resources.indexOfFirst { it.id == id }.takeIf { it >= 0 } ?: fail(404, "resource_not_found")
        resources[index].copy(hours = hours.sortedWith(compareBy({ it.weekday }, { it.starts }))).also { resources[index] = it }
    }

    // Booker

    override suspend fun business(slug: String): PublicBusiness = mutex.withLock {
        if (slug != business.slug) fail(404, "business_not_found")
        PublicBusiness(
            loyaltyVisits = business.loyaltyVisits,
            loyaltyReward = business.loyaltyReward,
            name = business.name,
            slug = business.slug,
            timezone = zone,
            currency = business.currency,
            maxDaysAhead = business.maxDaysAhead,
            cancelUntilHours = business.cancelUntilHours,
            profile = business.profile,
            requiresApproval = business.requiresApproval,
            allowFullPayment = business.allowFullPayment,
            bookingPolicy = business.bookingPolicy,
            announcement = business.announcement,
            onlinePaused = business.onlinePaused,
            onlinePausedUntil = business.onlinePausedUntil,
            brandColor = business.brandColor,
            faq = business.faq,
            amenities = listOf("wifi", "card", "coffee"),
            posts = listOf(PostItem(LocalDate.now(clock.withZone(zone)), "Abrimos los sábados", "Datos de ejemplo de la demo.")),
            queueEnabled = true,
            hasPlans = true,
            awayMessage = moreValues["away_message"] as? String ?: "",
            askNps = moreValues["ask_nps"] == true,
            locations = places.filter { it.active }.map { loc -> loc.copy(resources = resources.count { placeAt[it.id] == loc.id }) },
            pointsPerThousand = moreLong("points_per_thousand").toInt(),
            customerPortal = moreValues["customer_portal"] == true,
            finder = Finder.forPage(finderSteps, services.filter { it.active && it.online }.map { it.id }.toSet()),
            delayMinutes = delayNow(),
            sellPackages = salesPackages.any { it.active },
            packages = salesPackages.filter { it.active }.map { p ->
                PublicPackage(p.name, p.sessions, p.priceMinor, services.filter { it.id in p.serviceIds }.map { it.name }, p.id, p.validDays)
            },
            giftCardAmounts = (moreValues["gift_card_amounts"] as? List<*>)?.mapNotNull { it as? Long }?.takeIf { it.isNotEmpty() } ?: listOf(1_000_000, 2_000_000, 5_000_000),
            walkInWeekdays = (moreValues["walk_in_weekdays"] as? List<*>)?.mapNotNull { (it as? Long)?.toInt() }.orEmpty(),
            lateCancelHours = (moreValues["late_cancel_hours"] as? Long)?.toInt() ?: 0,
            lateCancelFeeMinor = moreValues["late_cancel_fee_minor"] as? Long ?: 0,
            noShowFeeMinor = moreValues["no_show_fee_minor"] as? Long ?: 0,
            closures = now().let { at ->
                closures.filter { it.endsAt.isAfter(at) && it.startsAt.isBefore(at.plus(Duration.ofDays(60))) }.sortedBy { it.startsAt }.take(5)
            },
            openingHours = OpeningHours.join(
                services.filter { it.active && it.online }.flatMap { it.resourceIds }.distinct()
                    .map(::resource).filter { it.active }.flatMap { it.hours },
            ),
            services = services.filter { it.active && it.online }.map { service ->
                val since = now().minus(Duration.ofDays(60))
                val counts = bookings.map { current(it.booking) }
                    .filter { (it.createdAt ?: it.startsAt).isAfter(since) && it.status != BookingStatus.CANCELLED && it.status != BookingStatus.EXPIRED }
                    .groupingBy { it.serviceId }.eachCount()
                val popularId = counts.entries.sortedWith(compareBy({ -it.value }, { it.key })).firstOrNull()?.takeIf { it.value >= 3 }?.key
                PublicService(
                    id = service.id,
                    name = service.name,
                    description = service.description,
                    durationMinutes = service.durationMinutes,
                    bufferMinutes = service.bufferMinutes,
                    priceMinor = service.priceMinor,
                    depositMinor = service.depositMinor,
                    resources = service.resourceIds.map(::resource).filter { it.active }.map { PublicResource(it.id, it.name, it.kind, resourcePrices[service.id to it.id], it.bio, locationId = placeAt[it.id]) },
                    questions = service.questions,
                    capacity = service.capacity,
                    extras = extras.filter { it.serviceId == service.id && it.active },
                    hasPriceRules = priceRules.any { it.active && (it.serviceId == null || it.serviceId == service.id) },
                    newCustomersOnly = service.newCustomersOnly,
                    category = service.category,
                    weekdays = service.weekdays,
                    customerNote = service.customerNote,
                    maxDaysAhead = service.maxDaysAhead,
                    priceFrom = service.priceFrom,
                    cancelUntilHours = service.cancelUntilHours,
                    color = service.color,
                    popular = service.id == popularId,
                )
            },
            ratingAverage = reviews.filter { !it.hidden }.map { it.rating }.takeIf { it.isNotEmpty() }?.average(),
            ratingCount = reviews.count { !it.hidden },
            reviews = reviews.filter { !it.hidden }.sortedByDescending { it.createdAt }.take(10).map {
                PublicReview(it.customerName.substringBefore(' '), it.rating, it.comment, it.createdAt, it.reply)
            },
        )
    }

    override suspend fun soonest(slug: String): Map<Int, Instant> {
        val page = business(slug)
        val today = LocalDate.now(clock.withZone(page.timezone))
        return page.services.mapNotNull { service ->
            (0L..13L).asSequence().map { today.plusDays(it) }
                .firstNotNullOfOrNull { day -> availability(slug, service.id, day, null).firstOrNull()?.startsAt }
                ?.let { service.id to it }
        }.toMap()
    }

    override suspend fun availability(slug: String, serviceId: Int, day: LocalDate, resourceId: Int?, seats: Int, extraIds: List<Int>): List<Slot> = mutex.withLock {
        if (slug != business.slug) fail(404, "business_not_found")
        expireHolds()
        val service = service(serviceId).takeIf { it.active } ?: fail(404, "service_not_found")
        if (dayIsFull(service, day)) return@withLock emptyList()
        slotsFor(service, day, resourceId, seats = seats, extraMinutes = chosenExtras(service, extraIds).sumOf { it.minutes })
    }

    override suspend fun book(
        slug: String,
        serviceId: Int,
        resourceId: Int?,
        startsAt: Instant,
        customer: CustomerInput,
        note: String,
        answers: List<String>,
        codes: BookingCodes,
        seats: Int,
        extraIds: List<Int>,
        payInFull: Boolean,
    ): NewBooking = mutex.withLock {
        if (slug != business.slug) fail(404, "business_not_found")
        expireHolds()
        if (business.onlinePaused) fail(409, "online_paused")
        val service = service(serviceId).takeIf { it.active && it.online } ?: fail(404, "service_not_found")
        val day = startsAt.atZone(zone).toLocalDate()
        if (seats > 1 && !service.isClass) fail(422, "one_seat")
        if (codes.usePackage && seats > 1) fail(422, "package_one_seat")
        if (payInFull && !business.allowFullPayment) fail(422, "full_payment_off")
        if (business.bookingPolicy.isNotBlank() && !codes.acceptPolicy) fail(422, "policy_not_accepted")
        val linkIndex = codes.linkCode.trim().takeIf { it.isNotEmpty() }?.let { code ->
            clubLinks.indexOfFirst { it.code == code.uppercase() }.takeIf { it >= 0 } ?: fail(404, "link_not_found")
        }
        linkIndex?.let { index ->
            if (clubLinks[index].usedAt != null) fail(409, "link_used")
            if (clubLinks[index].serviceId != null && clubLinks[index].serviceId != serviceId) fail(409, "link_other_service")
        }
        val added = chosenExtras(service, extraIds)
        val slot = slotsFor(service, day, resourceId, seats = seats, extraMinutes = added.sumOf { it.minutes })
            .firstOrNull { it.startsAt == startsAt } ?: fail(422, "slot_unavailable")
        val base = basePrice(service, resourceId)
        val adjustment = Pricing.adjustment(base, ruleFor(service, startsAt)?.percent)
        val resource = resource(slot.resourceIds.first())
        val who = customerFor(customer)
        if (who.id in blockedCustomers) fail(403, "customer_blocked")
        val rule = noShowRuleFor(who.id)
        if (rule == NoShowRule.BLOCK) fail(403, "too_many_no_shows")
        if (service.newCustomersOnly && bookings.any {
                it.booking.customer.id == who.id && it.booking.status != BookingStatus.CANCELLED && it.booking.status != BookingStatus.EXPIRED
            }
        ) fail(403, "new_customers_only")
        if (notOffered(service, day)) fail(409, "day_not_offered")
        if (dayIsFull(service, day)) fail(409, "day_full")
        if (business.maxActiveBookings > 0) {
            val upcoming = bookings.count { it.booking.customer.id == who.id && it.booking.status.active && !it.booking.startsAt.isBefore(now()) }
            if (upcoming >= business.maxActiveBookings) fail(409, "too_many_bookings")
        }
        val answered = answersFor(service, answers)
        val key = takeSeats(service, resource.id, startsAt, seats)
        val coupon = codes.coupon.takeIf { it.isNotBlank() }?.let { findCoupon(it, service) }
        val card = codes.giftCard.takeIf { it.isNotBlank() }?.let { findGiftCard(it) }
        val pack = if (codes.usePackage) usablePackage(who.id, service) ?: fail(422, "no_package") else null
        val fullPrice = (base + adjustment + added.sumOf { it.priceMinor }) * seats
        val discount = coupon?.let { Sales.discount(fullPrice, it.kind, it.value) } ?: 0
        val price = fullPrice - discount
        val inFull = payInFull && pack == null
        val deposit = when {
            pack != null -> 0
            inFull -> price
            rule == NoShowRule.DEPOSIT -> service.depositFor(price, seats).takeIf { it > 0 } ?: (price / 2)
            who.trusted -> 0
            else -> service.depositFor(price, seats)
        }
        val fromCard = card?.let { Sales.fromGiftCard(deposit, it.balanceMinor) } ?: 0
        val owed = deposit - fromCard
        coupon?.let { c -> coupons.replaceAll { if (it.id == c.id) it.copy(uses = it.uses + 1) else it } }
        pack?.let { it.owned = it.owned.copy(sessionsLeft = it.owned.sessionsLeft - 1) }
        card?.let { c -> giftCards.replaceAll { if (it.id == c.id) it.copy(balanceMinor = it.balanceMinor - fromCard) else it } }
        val now = now()
        val status = when {
            business.requiresApproval -> BookingStatus.PENDING_APPROVAL
            owed > 0 -> BookingStatus.PENDING_DEPOSIT
            else -> BookingStatus.CONFIRMED
        }
        val holds = status == BookingStatus.PENDING_DEPOSIT
        val b = Booking(
            id = id(),
            createdAt = now(),
            status = status,
            serviceId = service.id,
            serviceName = service.name,
            resourceId = resource.id,
            resourceName = resource.name,
            customer = who,
            startsAt = startsAt,
            endsAt = slot.endsAt,
            priceMinor = price,
            depositMinor = deposit,
            currency = business.currency,
            depositPaid = deposit > 0 && owed == 0L,
            refundDue = false,
            holdExpiresAt = if (holds) now.plus(Duration.ofMinutes(business.depositHoldMinutes.toLong())) else null,
            note = note,
            cancelledBy = null,
            online = true,
            answers = answered,
            discountMinor = discount,
            couponCode = coupon?.code,
            giftCardMinor = fromCard,
            customerPackageId = pack?.owned?.id,
            seats = seats,
            extras = added.map { BookedExtra(it.name, it.priceMinor, it.minutes) },
            adjustmentMinor = adjustment * seats,
        )
        val item = DemoBooking(
            b,
            UUID.randomUUID().toString().replace("-", ""),
            slot.endsAt.plus(extraOf(service.id)),
            giftCardId = card?.id?.takeIf { fromCard > 0 },
            classKey = key,
            paidInFull = inFull && deposit > 0,
        )
        bookings += item
        if (holds) newPayment(b)
        changed(b, null, token = item.token)
        linkIndex?.let { clubLinks[it] = clubLinks[it].copy(usedAt = now(), bookingId = item.booking.id) }
        NewBooking(item.token, view(item))
    }

    private fun findCoupon(code: String, service: Service): Coupon {
        val today = LocalDate.now(clock.withZone(zone))
        val coupon = coupons.firstOrNull { it.code == Sales.normalize(code) }
        if (coupon == null || !coupon.active || (coupon.validUntil != null && coupon.validUntil < today) ||
            (coupon.maxUses != null && coupon.uses >= coupon.maxUses) ||
            (coupon.serviceIds.isNotEmpty() && service.id !in coupon.serviceIds)
        ) {
            fail(422, "invalid_coupon")
        }
        return coupon
    }

    private fun findGiftCard(code: String): GiftCard {
        val today = LocalDate.now(clock.withZone(zone))
        val card = giftCards.firstOrNull { it.code == Sales.normalize(code) }
        if (card == null || !card.active || card.balanceMinor <= 0 || (card.expiresAt != null && card.expiresAt < today)) {
            fail(422, "invalid_gift_card")
        }
        return card
    }

    /** The customer's package that runs out first and covers the service. */
    private fun usablePackage(customerId: Int, service: Service): DemoOwned? = owned
        .filter {
            it.customerId == customerId && it.owned.sessionsLeft > 0 && it.owned.expiresAt.isAfter(now()) &&
                (it.serviceIds.isEmpty() || service.id in it.serviceIds)
        }
        .minByOrNull { it.owned.expiresAt }

    override suspend fun quote(
        slug: String,
        serviceId: Int,
        coupon: String,
        giftCard: String,
        seats: Int,
        extraIds: List<Int>,
        startsAt: Instant?,
        payInFull: Boolean,
        resourceId: Int?,
    ): Quote = mutex.withLock {
        if (slug != business.slug) fail(404, "business_not_found")
        val service = service(serviceId).takeIf { it.active && it.online } ?: fail(404, "service_not_found")
        if (resourceId != null && resourceId !in service.resourceIds) fail(404, "resource_not_found")
        val added = chosenExtras(service, extraIds)
        val rule = ruleFor(service, startsAt)
        val base = basePrice(service, resourceId)
        val adjustment = Pricing.adjustment(base, rule?.percent)
        val c = coupon.takeIf { it.isNotBlank() }?.let { findCoupon(it, service) }
        val card = giftCard.takeIf { it.isNotBlank() }?.let { findGiftCard(it) }
        val fullPrice = (base + adjustment + added.sumOf { it.priceMinor }) * seats
        val discount = c?.let { Sales.discount(fullPrice, it.kind, it.value) } ?: 0
        val price = fullPrice - discount
        if (payInFull && !business.allowFullPayment) fail(422, "full_payment_off")
        val deposit = if (payInFull) price else service.depositFor(price, seats)
        val fromCard = card?.let { Sales.fromGiftCard(deposit, it.balanceMinor) } ?: 0
        Quote(
            price, discount, deposit, fromCard, deposit - fromCard, card?.balanceMinor,
            extrasMinor = added.sumOf { it.priceMinor } * seats,
            adjustmentMinor = adjustment * seats,
            ruleName = rule?.name.orEmpty(),
            extraMinutes = added.sumOf { it.minutes },
        )
    }

    // Sales

    override suspend fun coupons(): List<Coupon> = mutex.withLock { coupons.sortedByDescending { it.id } }

    override suspend fun createCoupon(input: CouponInput): Coupon = mutex.withLock {
        val code = Sales.normalize(input.code)
        if (code.length !in 3..30 || !code.all { it.isLetterOrDigit() || it == '-' }) fail(422, "invalid_code")
        if (input.kind == CouponKind.PERCENT && input.value !in 1..100) fail(422, "invalid_value")
        if (input.value <= 0) fail(422, "invalid_value")
        if (coupons.any { it.code == code }) fail(409, "code_taken")
        input.serviceIds.forEach { service(it) }
        Coupon(id(), code, input.kind, input.value, input.serviceIds, input.maxUses, 0, input.validUntil, true).also { coupons += it }
    }

    override suspend fun setCouponActive(id: Int, active: Boolean): Coupon = mutex.withLock {
        val index = coupons.indexOfFirst { it.id == id }.takeIf { it >= 0 } ?: fail(404, "coupon_not_found")
        coupons[index] = coupons[index].copy(active = active)
        coupons[index]
    }

    override suspend fun packages(): List<SalesPackage> = mutex.withLock { salesPackages.toList() }

    override suspend fun createPackage(input: PackageInput): SalesPackage = mutex.withLock {
        if (input.name.isBlank() || input.sessions < 1 || input.priceMinor < 0 || input.validDays < 1) fail(422, "invalid_package")
        input.serviceIds.forEach { service(it) }
        SalesPackage(id(), input.name.trim(), input.serviceIds, input.sessions, input.priceMinor, input.validDays, true)
            .also { salesPackages += it }
    }

    override suspend fun setPackageActive(id: Int, active: Boolean): SalesPackage = mutex.withLock {
        val index = salesPackages.indexOfFirst { it.id == id }.takeIf { it >= 0 } ?: fail(404, "package_not_found")
        salesPackages[index] = salesPackages[index].copy(active = active)
        salesPackages[index]
    }

    override suspend fun customerPackages(customerId: Int): List<OwnedPackage> = mutex.withLock {
        customers.firstOrNull { it.id == customerId } ?: fail(404, "customer_not_found")
        owned.filter { it.customerId == customerId }.map { it.owned }.sortedByDescending { it.id }
    }

    override suspend fun sellPackage(customerId: Int, packageId: Int): OwnedPackage = mutex.withLock {
        customers.firstOrNull { it.id == customerId } ?: fail(404, "customer_not_found")
        val pack = salesPackages.firstOrNull { it.id == packageId && it.active } ?: fail(404, "package_not_found")
        val item = OwnedPackage(id(), pack.id, pack.name, pack.sessions, pack.sessions, now().plus(Duration.ofDays(pack.validDays.toLong())))
        owned += DemoOwned(customerId, item, pack.serviceIds)
        item
    }

    override suspend fun giftCards(): List<GiftCard> = mutex.withLock { giftCards.sortedByDescending { it.id } }

    override suspend fun createGiftCard(amountMinor: Long, recipient: String, expiresAt: LocalDate?): GiftCard = mutex.withLock {
        if (amountMinor <= 0) fail(422, "invalid_amount")
        val letters = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789"
        var code: String
        do {
            code = (1..3).joinToString("-") { (1..4).map { letters.random() }.joinToString("") }
        } while (giftCards.any { it.code == code })
        GiftCard(id(), code, amountMinor, amountMinor, recipient.trim().take(120), expiresAt, true, now()).also { giftCards += it }
    }

    override suspend fun setGiftCardActive(id: Int, active: Boolean): GiftCard = mutex.withLock {
        val index = giftCards.indexOfFirst { it.id == id }.takeIf { it >= 0 } ?: fail(404, "gift_card_not_found")
        giftCards[index] = giftCards[index].copy(active = active)
        giftCards[index]
    }

    // Extras and price rules

    override suspend fun resourcePrices(serviceId: Int): List<ResourcePrice> = mutex.withLock {
        service(serviceId)
        resourcePrices.filterKeys { it.first == serviceId }.map { (key, price) -> ResourcePrice(key.second, price) }.sortedBy { it.resourceId }
    }

    override suspend fun setResourcePrices(serviceId: Int, prices: List<ResourcePrice>): List<ResourcePrice> = mutex.withLock {
        val service = service(serviceId)
        val ids = prices.map { it.resourceId }
        if (ids.toSet().size != ids.size || !service.resourceIds.containsAll(ids)) fail(422, "unknown_resource")
        if (prices.any { it.priceMinor < 0 }) fail(422, "invalid_price")
        resourcePrices.keys.removeAll { it.first == serviceId }
        prices.forEach { resourcePrices[serviceId to it.resourceId] = it.priceMinor }
        prices.sortedBy { it.resourceId }
    }

    override suspend fun extras(serviceId: Int): List<Extra> = mutex.withLock {
        service(serviceId)
        extras.filter { it.serviceId == serviceId }
    }

    override suspend fun createExtra(serviceId: Int, name: String, priceMinor: Long, minutes: Int): Extra = mutex.withLock {
        val service = service(serviceId)
        if (name.isBlank()) fail(422, "invalid_name")
        if (priceMinor < 0 || minutes !in 0..240) fail(422, "invalid_extra")
        if (service.isClass && minutes > 0) fail(422, "extra_time_class")
        Extra(id(), name.trim(), priceMinor, minutes, serviceId = serviceId).also { extras += it }
    }

    override suspend fun setExtraActive(id: Int, active: Boolean): Extra = mutex.withLock {
        val index = extras.indexOfFirst { it.id == id }.takeIf { it >= 0 } ?: fail(404, "extra_not_found")
        extras[index].copy(active = active).also { extras[index] = it }
    }

    override suspend fun priceRules(): List<PriceRule> = mutex.withLock { priceRules.toList() }

    override suspend fun createPriceRule(input: PriceRuleInput): PriceRule = mutex.withLock {
        Pricing.validate(input)?.let { fail(422, it) }
        input.serviceId?.let { service(it) }
        PriceRule(id(), input.name.trim(), input.serviceId, input.weekdays.distinct().sorted(), input.starts, input.ends, input.percent)
            .also { priceRules += it }
    }

    override suspend fun setPriceRuleActive(id: Int, active: Boolean): PriceRule = mutex.withLock {
        val index = priceRules.indexOfFirst { it.id == id }.takeIf { it >= 0 } ?: fail(404, "price_rule_not_found")
        priceRules[index].copy(active = active).also { priceRules[index] = it }
    }

    override suspend fun myBooking(token: String): MyBooking = mutex.withLock {
        expireHolds()
        view(mine(token))
    }

    override suspend fun review(token: String, rating: Int, comment: String, nps: Int?): MyBooking = mutex.withLock {
        val b = mine(token).booking
        if (rating !in 1..5 || nps != null && nps !in 0..10) fail(422, "invalid_rating")
        nps?.let { npsAnswers[b.id] = it }
        if (b.status != BookingStatus.COMPLETED) fail(409, "not_completed")
        if (reviews.any { it.bookingId == b.id }) fail(409, "already_reviewed")
        reviews += Review(id(), b.id, b.customer.fullName, b.serviceName, rating, comment.trim().take(500), false, now())
        view(mine(token))
    }

    // The demo business never proposes another time.
    override suspend fun answerProposal(token: String, accept: Boolean): MyBooking = mutex.withLock {
        mine(token)
        fail(409, "no_proposal")
    }

    override suspend fun confirmAttendance(token: String): MyBooking = mutex.withLock {
        expireHolds()
        val b = mine(token).booking
        if (!b.status.active) fail(409, "not_active")
        if (b.attendanceConfirmedAt == null) replace(b.copy(attendanceConfirmedAt = now()))
        view(mine(token))
    }

    override suspend fun arrive(token: String): MyBooking = mutex.withLock {
        expireHolds()
        val b = mine(token).booking
        if (b.status != BookingStatus.CONFIRMED) fail(409, "not_active")
        val at = now()
        if (at < b.startsAt.minus(java.time.Duration.ofMinutes(30)) || at > b.endsAt) fail(409, "not_now")
        if (b.arrivedAt == null) replace(b.copy(arrivedAt = at, attendanceConfirmedAt = b.attendanceConfirmedAt ?: at))
        view(mine(token))
    }

    override suspend fun joinWaitlist(slug: String, serviceId: Int, day: LocalDate, customer: CustomerInput, resourceId: Int?, fromHour: Int?, untilHour: Int?) = mutex.withLock {
        if (fromHour != null && fromHour !in 0..23 || untilHour != null && untilHour !in 1..24 || fromHour != null && untilHour != null && untilHour <= fromHour) fail(422, "invalid_hours")
        resourceId?.let { resource(it) }
        if (slug != business.slug) fail(404, "business_not_found")
        service(serviceId).takeIf { it.active && it.online } ?: fail(404, "service_not_found")
        val who = customerFor(customer)
        if (who.id in blockedCustomers) fail(403, "customer_blocked")
        val existing = waiting.firstOrNull { it.serviceId == serviceId && it.customerId == who.id && it.day == day }
        if (existing != null) existing.notifiedAt = null else waiting += DemoWaiting(id(), serviceId, who.id, day)
    }

    override suspend fun cancel(token: String, reason: String): MyBooking = mutex.withLock {
        expireHolds()
        val item = mine(token)
        val b = item.booking
        if (!b.status.active) fail(409, "not_active")
        if (!canChange(b)) fail(409, "too_late")
        val cancelled = replace(
            b.copy(status = BookingStatus.CANCELLED, cancelledBy = CancelledBy.CUSTOMER, holdExpiresAt = null, refundDue = b.depositPaid, cancelReason = reason.trim().take(200)),
        )
        changed(cancelled, b.status, byCustomer = true)
        view(mine(token))
    }

    override suspend fun move(token: String, startsAt: Instant, resourceId: Int?): MyBooking = mutex.withLock {
        expireHolds()
        val b = mine(token).booking
        if (!b.status.active) fail(409, "not_active")
        if (!canChange(b)) fail(409, "too_late")
        val service = service(b.serviceId)
        if (notOffered(service, startsAt.atZone(zone).toLocalDate())) fail(409, "day_not_offered")
        if (dayIsFull(service, startsAt.atZone(zone).toLocalDate(), except = b.id)) fail(409, "day_full")
        val slot = slotsFor(service, startsAt.atZone(zone).toLocalDate(), resourceId, except = b.id, seats = b.seats, extraMinutes = b.extras.sumOf { it.minutes })
            .firstOrNull { it.startsAt == startsAt } ?: fail(422, "slot_unavailable")
        val resource = resource(slot.resourceIds.first())
        val key = takeSeats(service, resource.id, startsAt, b.seats, except = b.id)
        val index = bookings.indexOfFirst { it.token == token }
        bookings[index] = bookings[index].copy(blockedUntil = slot.endsAt.plus(extraOf(service.id)), classKey = key)
        val moved = replace(b.copy(resourceId = resource.id, resourceName = resource.name, startsAt = startsAt, endsAt = slot.endsAt))
        if (startsAt != b.startsAt) changed(moved, b.status, token = token, movedFrom = b.startsAt)
        view(mine(token))
    }

    override suspend fun pay(token: String): MyBooking = mutex.withLock {
        expireHolds()
        val b = mine(token).booking
        if (b.status != BookingStatus.PENDING_DEPOSIT || b.depositPaid) fail(409, "not_pending")
        newPayment(b)
        view(mine(token))
    }

    private fun mockView(payment: DemoPayment): MockPayment {
        val b = bookings.first { it.booking.id == payment.bookingId }.booking
        val inFull = bookings.first { it.booking.id == payment.bookingId }.paidInFull
        return MockPayment(payment.reference, business.name, b.serviceName, payment.amountMinor, business.currency, payment.status, inFull && !payment.rest, payment.rest)
    }

    override suspend fun mockPayment(reference: String): MockPayment = mutex.withLock {
        mockView(payments.firstOrNull { it.reference == reference } ?: fail(404, "payment_not_found"))
    }

    override suspend fun completeMockPayment(reference: String, approved: Boolean): MockPayment = mutex.withLock {
        val payment = payments.firstOrNull { it.reference == reference } ?: fail(404, "payment_not_found")
        if (payment.status != "pending") return@withLock mockView(payment)
        payment.status = if (approved) "approved" else "rejected"
        if (approved) payment.paidAt = now()
        if (approved) {
            val b = bookings.first { it.booking.id == payment.bookingId }.booking.copy(depositPaid = true)
            val updated = when {
                b.status == BookingStatus.CANCELLED -> replace(b.copy(refundDue = true))
                b.status == BookingStatus.PENDING_DEPOSIT || b.status == BookingStatus.EXPIRED -> {
                    val item = bookings.first { it.booking.id == b.id }
                    // A late payment gets its class seats back only while the class has room.
                    val full = b.status == BookingStatus.EXPIRED && item.classKey != null &&
                        runCatching { takeSeats(service(b.serviceId), b.resourceId, b.startsAt, b.seats, except = b.id) }.isFailure
                    if (full || clashes(b.resourceId, b.startsAt, b.endsAt.plus(extraOf(b.serviceId)), b.id, item.classKey)) {
                        replace(b.copy(status = BookingStatus.EXPIRED, refundDue = true))
                    } else {
                        replace(b.copy(status = BookingStatus.CONFIRMED, holdExpiresAt = null))
                    }
                }
                else -> replace(b)
            }
            changed(updated, b.status)
        }
        mockView(payment)
    }

    companion object {
        /** The demo business's page; the customer side opens it by default. */
        const val SLUG = "demo"

        /** Where the demo's links point; the app opens them itself, like the simulated checkout. */
        private const val WEB = "demo:/"
    }

    // Round 53: the panel's visit times and messages.

    override suspend fun startVisit(bookingId: Int): Booking = mutex.withLock {
        val b = bookings.firstOrNull { it.booking.id == bookingId }?.booking ?: fail(404, "booking_not_found")
        if (b.status != BookingStatus.CONFIRMED) fail(409, "not_active")
        replace(b.copy(startedAt = b.startedAt ?: now(), arrivedAt = b.arrivedAt ?: now()))
    }

    override suspend fun finishVisit(bookingId: Int): Booking = mutex.withLock {
        val b = bookings.firstOrNull { it.booking.id == bookingId }?.booking ?: fail(404, "booking_not_found")
        if (b.status != BookingStatus.CONFIRMED) fail(409, "not_active")
        val at = now()
        replace(b.copy(startedAt = b.startedAt ?: at, finishedAt = at, status = BookingStatus.COMPLETED))
    }

    override suspend fun callIn(bookingId: Int) = mutex.withLock {
        val b = bookings.firstOrNull { it.booking.id == bookingId }?.booking ?: fail(404, "booking_not_found")
        queue("called", b.customer, "Hola ${b.customer.fullName.substringBefore(' ')}, ya te atendemos en ${business.name}.", now(), b.id)
    }

    override suspend fun askConfirm(day: LocalDate): Int = mutex.withLock {
        val asked = bookings.map { it.booking }.filter {
            it.status == BookingStatus.CONFIRMED && it.attendanceConfirmedAt == null && it.startsAt.atZone(zone).toLocalDate() == day
        }
        asked.forEach { queue("confirm_ask", it.customer, "Hola ${it.customer.fullName.substringBefore(' ')}, ¿confirmás tu turno de ${it.serviceName} del ${whenText(it.startsAt)}?", now(), it.id) }
        asked.size
    }

    override suspend fun tomorrowToTeam(): Int = mutex.withLock {
        val tomorrow = now().atZone(zone).toLocalDate().plusDays(1)
        bookings.map { it.booking }.filter { it.status.active && it.startsAt.atZone(zone).toLocalDate() == tomorrow }.map { it.resourceId }.distinct().size
    }

    // Round 53: the customer's side.

    override suspend fun requestTime(slug: String, serviceId: Int, day: LocalDate, part: String, note: String, customer: CustomerInput) = mutex.withLock {
        if (slug != business.slug) fail(404, "business_not_found")
        service(serviceId).takeIf { it.active && it.online } ?: fail(404, "service_not_found")
        val who = customerFor(customer)
        waiting += DemoWaiting(id(), serviceId, who.id, day)
    }

    override suspend fun explore(query: String, kind: String, city: String): List<ExploreBusiness> = mutex.withLock {
        val text = "${business.name} ${business.profile.description} ${services.joinToString(" ") { it.name }}".lowercase()
        if (query.isBlank() || query.trim().lowercase().split(Regex("\\s+")).all { it in text }) {
            listOf(ExploreBusiness(business.slug, business.name, "Peluquería", "Buenos Aires", business.profile.description))
        } else {
            emptyList()
        }
    }

    override suspend fun toggleEarlier(token: String): MyBooking = mutex.withLock {
        val item = mine(token)
        if (!item.booking.status.active) fail(409, "not_active")
        if (!earlier.add(token)) earlier.remove(token)
        view(mine(token))
    }

    override suspend fun tip(token: String, amountMinor: Long): MyBooking = mutex.withLock {
        val item = mine(token)
        if (item.booking.status != BookingStatus.COMPLETED) fail(409, "not_completed")
        if (amountMinor < 100) fail(422, "invalid_amount")
        tips[token] = (tips[token] ?: 0) + amountMinor
        view(mine(token))
    }

    override suspend fun forget(token: String): MyBooking = mutex.withLock {
        mine(token)
        forgotten += token
        view(mine(token))
    }

    override suspend fun joinQueue(slug: String, name: String, phone: String, preferential: Boolean): String = mutex.withLock {
        if (slug != business.slug) fail(404, "business_not_found")
        if (name.isBlank()) fail(422, "name_required")
        val token = java.util.UUID.randomUUID().toString().replace("-", "")
        val entry = DemoQueued(token, name.trim().take(120), phone.trim().take(40), "waiting", now(), preferential, line.size + 1, id())
        // Preferential ones go after the other preferential ones waiting, before everyone else.
        val place = if (preferential) line.indexOfFirst { it.status == "waiting" && !it.preferential }.takeIf { it >= 0 } ?: line.size else line.size
        line.add(place, entry)
        token
    }

    private fun placeOf(token: String): QueuePlace {
        val me = line.firstOrNull { it.token == token } ?: fail(404, "not_found")
        // The line keeps its order: preferential first, then who came first.
        val ahead = line.take(line.indexOf(me)).count { it.status == "waiting" }
        val waiting = me.status == "waiting"
        return QueuePlace(business.name, me.name, me.status, if (waiting) ahead else 0, me.number, me.preferential, if (waiting) ahead * 20 else 0)
    }

    override suspend fun plans(slug: String): List<MembershipPlanItem> = mutex.withLock {
        if (slug != business.slug) fail(404, "business_not_found")
        clubPlans.filter { it.active && it.online }
            .map { MembershipPlanItem(it.id, it.name, it.description, it.priceMinor, it.discountPercent, it.includedPerMonth, business.currency) }
    }

    override suspend fun joinPlan(slug: String, planId: Int, customer: CustomerInput): String = mutex.withLock {
        if (slug != business.slug) fail(404, "business_not_found")
        val plan = clubPlans.firstOrNull { it.id == planId && it.active && it.online } ?: fail(404, "plan_not_found")
        val who = customerFor(customer)
        if (planOf(who.id) != null) fail(409, "already_member")
        val today = now().atZone(zone).toLocalDate()
        clubMemberships += DemoMembership(id(), who.id, plan.id, today, today.plusMonths(1))
        plan.name
    }

    override suspend fun popularTimes(slug: String): List<PopularHour> = mutex.withLock {
        if (slug != business.slug) fail(404, "business_not_found")
        bookings.map { it.booking }.filter { it.status != BookingStatus.CANCELLED }
            .groupBy { it.startsAt.atZone(zone).dayOfWeek.value - 1 }
            .map { (day, items) -> PopularHour(day, items.groupingBy { it.startsAt.atZone(zone).hour }.eachCount().entries.sortedByDescending { it.value }.take(3).map { it.key }) }
            .sortedBy { it.weekday }
    }

    override suspend fun onTheWay(token: String): MyBooking = mutex.withLock {
        val item = mine(token)
        if (!item.booking.status.active) fail(409, "not_active")
        onTheWay[token] = now()
        view(mine(token))
    }

    override suspend fun myData(token: String): String = mutex.withLock {
        val b = mine(token).booking
        val list = bookings.map { it.booking }.filter { it.customer.id == b.customer.id }.sortedBy { it.startsAt }
        // Plain JVM tests have no org.json, so the export is written by hand.
        val rows = list.joinToString(",\n") {
            "    {\"service\": ${jsonText(it.serviceName)}, \"starts_at\": ${jsonText(it.startsAt.toString())}, " +
                "\"status\": ${jsonText(it.status.name.lowercase())}}"
        }
        "{\n  \"business_name\": ${jsonText(business.name)},\n  \"full_name\": ${jsonText(b.customer.fullName)},\n" +
            "  \"phone\": ${jsonText(b.customer.phone)},\n  \"bookings\": [\n$rows\n  ],\n" +
            "  \"membership\": ${jsonText(planOf(b.customer.id)?.name.orEmpty())}\n}"
    }

    override suspend fun queueToday(): List<QueueEntryItem> = mutex.withLock {
        line.filter { it.status == "waiting" || it.status == "called" }.map { QueueEntryItem(it.id, it.name, it.status, it.number, it.preferential) }
    }

    override suspend fun queueCallNext() = mutex.withLock {
        val first = line.firstOrNull { it.status == "waiting" } ?: fail(404, "queue_empty")
        first.status = "called"
    }

    override suspend fun clubFlags(): ClubFlags = mutex.withLock { ClubFlags(
        clubMemberships.filter { !it.ended }.map { it.customerId }.toSet(),
        clubCharges.filter { it.open }.groupBy { it.customerId }.mapValues { (_, list) -> list.sumOf { it.amountMinor } },
    ) }

    override suspend fun queuePlace(token: String): QueuePlace = mutex.withLock { placeOf(token) }

    override suspend fun leaveQueue(token: String): QueuePlace = mutex.withLock {
        line.firstOrNull { it.token == token }?.let { if (it.status == "waiting") it.status = "left" }
        placeOf(token)
    }
    // The panel's plans, fees, links, supplies, quotes, time clock and to-dos, all on this phone.
    private val clubCharges = mutableListOf<Charge>()
    private val clubIncome = mutableListOf<OtherIncome>()
    private val clubLinks = mutableListOf<OneUseLink>()
    private val clubSupplies = mutableMapOf<Int, List<Pair<Int, Int>>>()
    private val clubQuotes = mutableListOf<PriceQuote>()
    private val clubClock = mutableListOf<ClockEntry>()
    private val clubTodos = mutableListOf<Todo>()

    init {
        // One example fee, so the screen shows how it looks.
        customers.firstOrNull()?.let { first ->
            clubCharges += Charge(id(), first.id, first.fullName, null, ChargeKind.NO_SHOW, 300_000, 0, null, null, now())
        }
    }

    /** What a product costs the business; the demo has no costs, so it takes 40% of its price. */
    private fun costOf(product: Product): Long = product.priceMinor * 40 / 100

    private fun monthOf(instant: Instant): YearMonth = YearMonth.from(instant.atZone(zone))

    private fun checkPlan(input: PlanInput) {
        if (input.name.isBlank() || input.priceMinor < 0 || input.discountPercent !in 0..100 || input.includedPerMonth !in 0..100) fail(422, "invalid")
    }

    override suspend fun plans(): List<Plan> = mutex.withLock { clubPlans.sortedBy { it.name } }

    override suspend fun createPlan(input: PlanInput): Plan = mutex.withLock {
        checkPlan(input)
        Plan(id(), input.name.trim().take(80), input.description.trim().take(300), input.priceMinor, input.discountPercent, input.includedPerMonth, input.online, true)
            .also { clubPlans += it }
    }

    override suspend fun updatePlan(id: Int, input: PlanInput): Plan = mutex.withLock {
        checkPlan(input)
        val index = clubPlans.indexOfFirst { it.id == id }.takeIf { it >= 0 } ?: fail(404, "plan_not_found")
        clubPlans[index] = clubPlans[index].copy(
            name = input.name.trim().take(80), description = input.description.trim().take(300), priceMinor = input.priceMinor,
            discountPercent = input.discountPercent, includedPerMonth = input.includedPerMonth, online = input.online, active = input.active,
        )
        clubPlans[index]
    }

    private fun membershipView(m: DemoMembership): Membership {
        val plan = clubPlans.first { it.id == m.planId }
        val name = customers.firstOrNull { it.id == m.customerId }?.fullName.orEmpty()
        val month = YearMonth.from(now().atZone(zone))
        val used = bookings.count {
            it.booking.customer.id == m.customerId && it.booking.status.active && monthOf(it.booking.startsAt) == month
        }
        return Membership(
            m.id, m.customerId, name, plan.id, plan.name, plan.priceMinor, m.startedOn, m.renewsOn, m.paused, m.ended,
            if (m.paused) 0 else maxOf(0, plan.includedPerMonth - used),
        )
    }

    override suspend fun memberships(): List<Membership> = mutex.withLock {
        val today = now().atZone(zone).toLocalDate()
        // Renews those past their day, a month at a time, unless they're paused.
        clubMemberships.filter { !it.ended && !it.paused }.forEach { m -> while (m.renewsOn <= today) m.renewsOn = m.renewsOn.plusMonths(1) }
        clubMemberships.filter { !it.ended }.sortedBy { it.renewsOn }.map(::membershipView)
    }

    override suspend fun sellMembership(customerId: Int, planId: Int, method: CounterMethod?): Membership = mutex.withLock {
        val customer = customers.firstOrNull { it.id == customerId } ?: fail(404, "customer_not_found")
        val plan = clubPlans.firstOrNull { it.id == planId && it.active } ?: fail(404, "plan_not_found")
        if (planOf(customer.id) != null) fail(409, "already_member")
        val today = now().atZone(zone).toLocalDate()
        val m = DemoMembership(id(), customer.id, plan.id, today, today.plusMonths(1))
        clubMemberships += m
        if (method != null && plan.priceMinor > 0) clubIncome += OtherIncome(id(), customer.id, "membership", plan.priceMinor, method, plan.name, now())
        membershipView(m)
    }

    override suspend fun changeMembership(id: Int, action: MembershipAction): Membership = mutex.withLock {
        val m = clubMemberships.firstOrNull { it.id == id } ?: fail(404, "membership_not_found")
        when (action) {
            MembershipAction.PAUSE -> m.paused = true
            MembershipAction.RESUME -> m.paused = false
            MembershipAction.END -> m.ended = true
        }
        membershipView(m)
    }

    override suspend fun charges(pending: Boolean): List<Charge> = mutex.withLock {
        clubCharges.filter { !pending || it.open }.sortedByDescending { it.createdAt }
    }

    private fun closeCharge(id: Int, change: (Charge) -> Charge): Charge {
        val index = clubCharges.indexOfFirst { it.id == id }.takeIf { it >= 0 } ?: fail(404, "charge_not_found")
        if (!clubCharges[index].open) fail(409, "charge_closed")
        clubCharges[index] = change(clubCharges[index])
        return clubCharges[index]
    }

    override suspend fun payCharge(id: Int, method: CounterMethod): Charge = mutex.withLock {
        closeCharge(id) { it.copy(paidAt = now()) }.also { clubIncome += OtherIncome(id(), it.customerId, "charge", it.amountMinor, method, "", now()) }
    }

    override suspend fun waiveCharge(id: Int): Charge = mutex.withLock { closeCharge(id) { it.copy(waivedAt = now()) } }

    override suspend fun chargeReport(month: YearMonth): ChargeReport = mutex.withLock {
        val list = clubCharges.filter { monthOf(it.createdAt) == month }
        ChargeReport(
            generatedMinor = list.sumOf { it.amountMinor },
            paidMinor = list.filter { it.paidAt != null }.sumOf { it.amountMinor },
            pendingMinor = list.filter { it.open }.sumOf { it.amountMinor },
            waivedMinor = list.filter { it.waivedAt != null }.sumOf { it.amountMinor },
            count = list.size,
            staff = emptyList(),
        )
    }

    override suspend fun otherIncome(day: LocalDate): List<OtherIncome> = mutex.withLock {
        clubIncome.filter { it.createdAt.atZone(zone).toLocalDate() == day }.sortedByDescending { it.createdAt }
    }

    override suspend fun links(): List<OneUseLink> = mutex.withLock { clubLinks.sortedByDescending { it.createdAt } }

    override suspend fun createLink(label: String, serviceId: Int?): OneUseLink = mutex.withLock {
        if (serviceId != null && services.none { it.id == serviceId }) fail(404, "service_not_found")
        val letters = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789"
        val code = "L" + (1..7).map { letters[(nextId * 7 + it * 13) % letters.length] }.joinToString("")
        OneUseLink(id(), code, label.trim().take(80), serviceId, null, null, now()).also { clubLinks += it }
    }

    override suspend fun deleteLink(id: Int) = mutex.withLock {
        if (!clubLinks.removeIf { it.id == id }) fail(404, "link_not_found")
    }

    private fun supplyView(serviceId: Int): List<Supply> = clubSupplies[serviceId].orEmpty().mapNotNull { (productId, quantity) ->
        products.firstOrNull { it.id == productId }?.let { Supply(it.id, it.name, quantity, costOf(it)) }
    }

    override suspend fun supplies(serviceId: Int): List<Supply> = mutex.withLock {
        if (services.none { it.id == serviceId }) fail(404, "service_not_found")
        supplyView(serviceId)
    }

    override suspend fun setSupplies(serviceId: Int, items: List<Pair<Int, Int>>): List<Supply> = mutex.withLock {
        if (services.none { it.id == serviceId }) fail(404, "service_not_found")
        if (items.any { (product, quantity) -> quantity !in 1..100 || products.none { it.id == product } }) fail(422, "invalid_supplies")
        clubSupplies[serviceId] = items.distinctBy { it.first }
        supplyView(serviceId)
    }

    override suspend fun margins(): List<Margin> = mutex.withLock {
        services.filter { it.active }.sortedBy { it.name }.map { service ->
            val cost = supplyView(service.id).sumOf { it.costMinor * it.quantity }
            Margin(service.id, service.name, service.priceMinor, cost, service.priceMinor - cost)
        }
    }

    override suspend fun suppliesUsed(month: YearMonth): List<NamedAmount> = mutex.withLock {
        val done = bookings.map { current(it.booking) }.filter { it.status == BookingStatus.COMPLETED && monthOf(it.startsAt) == month }
        val used = mutableMapOf<Int, Int>()
        done.forEach { b -> clubSupplies[b.serviceId].orEmpty().forEach { (product, quantity) -> used[product] = (used[product] ?: 0) + quantity } }
        used.mapNotNull { (productId, quantity) ->
            products.firstOrNull { it.id == productId }?.let { NamedAmount(it.name, costOf(it) * quantity, quantity) }
        }.sortedByDescending { it.amountMinor }
    }

    override suspend fun shoppingList(): List<ShoppingItem> = mutex.withLock {
        // The demo warns at 3 units or fewer.
        products.filter { it.active && it.stock != null && it.stock <= 3 }.sortedBy { it.name }.map {
            ShoppingItem(it.id, it.name, it.stock ?: 0, 3, maxOf(1, 6 - (it.stock ?: 0)), "", "")
        }
    }

    override suspend fun priceQuotes(): List<PriceQuote> = mutex.withLock { clubQuotes.sortedByDescending { it.createdAt } }

    override suspend fun createPriceQuote(input: PriceQuoteInput): PriceQuote = mutex.withLock {
        if (input.customerName.isBlank() || input.items.isEmpty() || input.items.any { it.name.isBlank() || it.priceMinor < 0 }) fail(422, "invalid")
        val letters = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789"
        val code = "P" + (1..7).map { letters[(nextId * 11 + it * 5) % letters.length] }.joinToString("")
        PriceQuote(
            id(), code, input.customerName.trim().take(120), input.phone.trim().take(40), input.items.take(20),
            input.note.trim().take(500), input.validUntil, now(), input.items.take(20).sumOf { it.priceMinor },
        ).also { clubQuotes += it }
    }

    override suspend fun deletePriceQuote(id: Int) = mutex.withLock {
        if (!clubQuotes.removeIf { it.id == id }) fail(404, "quote_not_found")
    }

    override suspend fun clockInOut(): ClockEntry = mutex.withLock {
        val me = staff.first { it.owner }.id
        val open = clubClock.indexOfFirst { it.userId == me && it.outAt == null }
        if (open >= 0) {
            clubClock[open] = clubClock[open].copy(outAt = now())
            clubClock[open]
        } else {
            ClockEntry(id(), me, now(), null).also { clubClock += it }
        }
    }

    override suspend fun clockMonth(month: YearMonth): ClockMonth = mutex.withLock {
        val entries = clubClock.filter { monthOf(it.inAt) == month }.sortedByDescending { it.inAt }
        val people = staff.filter { it.active }.map { person ->
            val theirs = entries.filter { it.userId == person.id }
            val minutes = theirs.sumOf { Duration.between(it.inAt, it.outAt ?: now()).toMinutes() }.toInt()
            ClockPerson(person.id, person.fullName, minutes, theirs.any { it.outAt == null })
        }
        ClockMonth(people, entries)
    }

    override suspend fun todos(): List<Todo> = mutex.withLock {
        clubTodos.sortedWith(compareBy<Todo> { it.doneAt != null }.thenBy { it.dueOn ?: LocalDate.MAX }.thenBy { it.id })
    }

    override suspend fun createTodo(text: String, dueOn: LocalDate?, customerId: Int?): Todo = mutex.withLock {
        if (text.isBlank()) fail(422, "invalid")
        if (customerId != null && customers.none { it.id == customerId }) fail(404, "customer_not_found")
        Todo(id(), text.trim().take(300), null, dueOn, null, now(), customerId).also { clubTodos += it }
    }

    override suspend fun setTodoDone(id: Int, done: Boolean): Todo = mutex.withLock {
        val index = clubTodos.indexOfFirst { it.id == id }.takeIf { it >= 0 } ?: fail(404, "todo_not_found")
        clubTodos[index] = clubTodos[index].copy(doneAt = if (done) clubTodos[index].doneAt ?: now() else null)
        clubTodos[index]
    }

    override suspend fun deleteTodo(id: Int) = mutex.withLock {
        if (!clubTodos.removeIf { it.id == id }) fail(404, "todo_not_found")
    }

    // Reports, the line's tools, day tools and the customer's club card, on this phone.
    private val clubFormulas = mutableMapOf<Int, MutableList<Formula>>()
    private val clubFiles = mutableMapOf<Int, MutableList<CustomerFile>>()
    private var queueClosed = false

    private fun localDay(at: Instant): LocalDate = at.atZone(zone).toLocalDate()

    private fun lastDays(days: Int): List<Booking> {
        val from = localDay(now()).minusDays(days.toLong())
        return bookings.map { current(it.booking) }.filter { localDay(it.startsAt) in from..localDay(now()) }
    }

    override suspend fun atRisk(): AtRisk = mutex.withLock {
        val today = localDay(now())
        val upcoming = bookings.map { current(it.booking) }.filter { it.startsAt > now() && it.status.active }.map { it.customer.id }.toSet()
        val found = bookings.map { current(it.booking) }.filter { it.status == BookingStatus.COMPLETED }
            .groupBy { it.customer.id }
            .filter { (id, list) -> list.size >= 2 && id !in upcoming }
            .mapNotNull { (_, list) ->
                val sorted = list.sortedBy { it.startsAt }
                val gaps = sorted.zipWithNext { a, b -> Duration.between(a.startsAt, b.startsAt).toDays() }
                val usual = maxOf(1, Math.round(gaps.average()).toInt())
                val last = localDay(sorted.last().startsAt)
                val since = Duration.between(last.atStartOfDay(), today.atStartOfDay()).toDays().toInt()
                if (since <= maxOf(30, usual * 2)) return@mapNotNull null
                val who = sorted.last().customer
                AtRiskCustomer(who.id, who.fullName, who.phone, last, since, usual, sorted.size, sorted.sumOf { it.priceMinor } / sorted.size)
            }
            .sortedByDescending { it.averageMinor }
        AtRisk(found, found.sumOf { it.averageMinor })
    }

    override suspend fun noShowRates(by: NoShowsBy, days: Int): List<NoShowRate> = mutex.withLock {
        lastDays(days).filter { it.status == BookingStatus.COMPLETED || it.status == BookingStatus.NO_SHOW }
            .groupBy { if (by == NoShowsBy.SERVICE) it.serviceName else "%02d:00".format(it.startsAt.atZone(zone).hour) }
            .map { (label, list) ->
                val missed = list.count { it.status == BookingStatus.NO_SHOW }
                NoShowRate(label, list.size, missed, missed.toDouble() / list.size)
            }
            .sortedWith(compareByDescending<NoShowRate> { it.rate }.thenBy { it.label })
    }

    override suspend fun revenueByHour(days: Int): List<HourAmount> = mutex.withLock {
        lastDays(days).filter { it.status == BookingStatus.COMPLETED }
            .groupBy { it.startsAt.atZone(zone).hour }
            .map { (hour, list) -> HourAmount(hour, list.sumOf { it.priceMinor }, list.size) }
            .sortedBy { it.hour }
    }

    override suspend fun lowDemand(days: Int): List<NamedAmount> = mutex.withLock {
        val recent = lastDays(days).filter { it.status != BookingStatus.CANCELLED && it.status != BookingStatus.EXPIRED }
        services.filter { it.active }.map { s ->
            val theirs = recent.filter { it.serviceId == s.id }
            NamedAmount(s.name, theirs.sumOf { it.priceMinor }, theirs.size)
        }.sortedWith(compareBy<NamedAmount> { it.count }.thenBy { it.name })
    }

    override suspend fun freeHours(): List<WeekdayHours> = mutex.withLock {
        val today = localDay(now())
        val days = (0 until 28).map { today.plusDays(it.toLong()) }
        (0..6).map { weekday ->
            val dates = days.filter { Availability.weekday(it) == weekday }
            val open = resources.filter { it.active }.sumOf { r ->
                r.hours.filter { it.weekday == weekday }.sumOf { Duration.between(it.starts, it.ends).toMinutes() }
            } * dates.size
            val booked = bookings.map { current(it.booking) }
                .filter { it.status.active && localDay(it.startsAt) in dates }
                .sumOf { Duration.between(it.startsAt, it.endsAt).toMinutes() }
            WeekdayHours(weekday, maxOf(0L, open - booked) / 60.0, booked / 60.0)
        }
    }

    override suspend fun teamPay(month: YearMonth): List<TeamPay> = mutex.withLock {
        val done = bookings.map { current(it.booking) }.filter { it.status == BookingStatus.COMPLETED && monthOf(it.startsAt) == month }
        resources.filter { it.active }.map { r ->
            val theirs = done.filter { it.resourceId == r.id }
            val hours = theirs.sumOf { Duration.between(it.startsAt, it.endsAt).toMinutes() } / 60.0
            val revenue = theirs.sumOf { it.priceMinor }
            // The demo has no hourly pay or chair rent: the hours come from attended bookings.
            TeamPay(r.id, r.name, hours, 0, 0, revenue, if (hours > 0) (revenue / hours).toLong() else null, 0)
        }
    }

    override suspend fun outlook(month: YearMonth): MonthOutlook = mutex.withLock {
        val inMonth = bookings.map { current(it.booking) }.filter { monthOf(it.startsAt) == month }
        val earned = inMonth.filter { it.status == BookingStatus.COMPLETED }.sumOf { it.priceMinor }
        val ahead = inMonth.filter { it.status.active && it.startsAt > now() }.sumOf { it.priceMinor }
        val spent = spending.filter { YearMonth.from(it.day) == month }.sumOf { it.amountMinor }
        val active = clubMemberships.filter { !it.ended && !it.paused }
        val monthly = active.sumOf { m -> clubPlans.firstOrNull { it.id == m.planId }?.priceMinor ?: 0 }
        MonthOutlook(month.toString(), earned, ahead, spent, 0, maxOf(0, spent - earned), earned + ahead, active.size, monthly)
    }

    override suspend fun yearReport(year: Int): YearReport = mutex.withLock {
        val all = bookings.map { current(it.booking) }
        val firstVisit = all.groupBy { it.customer.id }.mapValues { (_, list) -> list.minOf { it.startsAt } }
        YearReport(
            year, business.currency,
            (1..12).map { number ->
                val month = YearMonth.of(year, number)
                val theirs = all.filter { monthOf(it.startsAt) == month }
                MonthTotals(
                    month.toString(),
                    theirs.count { it.status != BookingStatus.CANCELLED && it.status != BookingStatus.EXPIRED },
                    theirs.count { it.status == BookingStatus.COMPLETED },
                    theirs.filter { it.status == BookingStatus.COMPLETED }.sumOf { it.priceMinor },
                    spending.filter { YearMonth.from(it.day) == month }.sumOf { it.amountMinor },
                    firstVisit.values.count { monthOf(it) == month },
                )
            },
        )
    }

    override suspend fun tipsSplit(day: LocalDate): List<NamedAmount> = mutex.withLock {
        counter.filter { localDay(it.createdAt) == day && it.tipMinor > 0 }
            .groupBy { it.resourceId }
            .map { (resourceId, list) ->
                NamedAmount(resources.firstOrNull { it.id == resourceId }?.name.orEmpty(), list.sumOf { it.tipMinor }, list.size)
            }
            .sortedByDescending { it.amountMinor }
    }

    override suspend fun queueReport(days: Int): QueueReport = mutex.withLock {
        val from = now().minus(Duration.ofDays(days.toLong()))
        val recent = line.filter { it.at >= from }
        QueueReport(recent.size, recent.count { it.status == "done" }, recent.count { it.status == "left" }, recent.count { it.preferential }, null)
    }

    override suspend fun freeNow(): List<FreeNow> = mutex.withLock {
        val at = now()
        val todays = bookings.map { current(it.booking) }.filter { it.status.active && localDay(it.startsAt) == localDay(at) }
        resources.filter { it.active }
            .filter { r -> todays.none { it.resourceId == r.id && it.startsAt <= at && it.endsAt > at } }
            .map { r -> FreeNow(r.id, r.name, todays.filter { it.resourceId == r.id && it.startsAt > at }.minOfOrNull { it.startsAt }) }
    }

    override suspend fun queueAction(entryId: Int, action: QueueAction) = mutex.withLock {
        val index = line.indexOfFirst { it.id == entryId }.takeIf { it >= 0 } ?: fail(404, "queue_entry_not_found")
        val entry = line[index]
        when (action) {
            QueueAction.CALL -> entry.status = "called"
            QueueAction.DONE -> entry.status = "done"
            QueueAction.LEFT -> entry.status = "left"
            QueueAction.UP, QueueAction.DOWN -> {
                val waiting = line.withIndex().filter { it.value.status == "waiting" }.map { it.index }
                val at = waiting.indexOf(index)
                val other = waiting.getOrNull(if (action == QueueAction.UP) at - 1 else at + 1)
                if (at >= 0 && other != null) {
                    line[index] = line[other]
                    line[other] = entry
                }
            }
        }
        Unit
    }

    override suspend fun addToQueue(name: String, phone: String, preferential: Boolean) {
        if (name.isBlank()) fail(422, "invalid")
        if (queueClosed) fail(409, "queue_closed")
        joinQueue(business.slug, name, phone, preferential)
    }

    override suspend fun queueTool(tool: QueueTool): Int = mutex.withLock {
        when (tool) {
            QueueTool.CLOSE -> {
                queueClosed = true
                line.count { it.status == "waiting" }
            }
            QueueTool.OPEN -> {
                queueClosed = false
                0
            }
            QueueTool.NEXT -> {
                val first = line.firstOrNull { it.status == "waiting" } ?: fail(404, "queue_empty")
                first.status = "called"
                1
            }
        }
    }

    override suspend fun findSlots(serviceId: Int, resourceId: Int?, count: Int): List<FoundSlot> {
        val today = localDay(now())
        val found = mutableListOf<FoundSlot>()
        for (offset in 0 until 60) {
            if (found.size >= count) break
            val slots = availability(business.slug, serviceId, today.plusDays(offset.toLong()), resourceId, 1, emptyList())
            slots.filter { it.startsAt > now() }.forEach { slot ->
                val id = resourceId ?: slot.resourceIds.first()
                if (found.size < count) found += FoundSlot(slot.startsAt, id, resources.firstOrNull { it.id == id }?.name.orEmpty())
            }
        }
        return found
    }

    override suspend fun closeRestOfDay(reason: String): Int = mutex.withLock {
        expireHolds()
        val at = now()
        val end = localDay(at).plusDays(1).atStartOfDay(zone).toInstant()
        val later = bookings.map { current(it.booking) }.filter { it.status.active && it.startsAt >= at && it.startsAt < end }
        later.forEach { item ->
            val cancelled = replace(item.copy(status = BookingStatus.CANCELLED, cancelledBy = CancelledBy.BUSINESS, holdExpiresAt = null, refundDue = item.depositPaid))
            changed(cancelled, item.status)
        }
        closures += Block(id(), at, end, reason.trim().take(200))
        later.size
    }

    override suspend fun notifyResourceCustomers(resourceId: Int, body: String): Int = mutex.withLock {
        if (resources.none { it.id == resourceId }) fail(404, "resource_not_found")
        if (body.isBlank()) fail(422, "invalid")
        val at = now()
        val end = localDay(at).plusDays(1).atStartOfDay(zone).toInstant()
        val theirs = bookings.map { current(it.booking) }.filter { it.resourceId == resourceId && it.status.active && it.startsAt >= at && it.startsAt < end }
        if (theirs.isEmpty()) fail(422, "no_recipients")
        theirs.forEach { queue("resource_notice", it.customer, body.trim().take(500), at, it.id) }
        theirs.size
    }

    override suspend fun customerClub(customerId: Int): CustomerClub = mutex.withLock {
        if (customers.none { it.id == customerId }) fail(404, "customer_not_found")
        val membership = clubMemberships.firstOrNull { it.customerId == customerId && !it.ended }?.let(::membershipView)
        val charges = clubCharges.filter { it.customerId == customerId }.sortedByDescending { it.createdAt }
        CustomerClub(
            membership, charges.filter { it.open }.sumOf { it.amountMinor }, charges,
            clubFormulas[customerId].orEmpty().sortedByDescending { it.createdAt }, clubFiles[customerId].orEmpty().sortedByDescending { it.createdAt },
        )
    }

    override suspend fun addFormula(customerId: Int, text: String): Formula = mutex.withLock {
        if (customers.none { it.id == customerId }) fail(404, "customer_not_found")
        if (text.isBlank()) fail(422, "invalid")
        Formula(id(), text.trim().take(1000), now()).also { clubFormulas.getOrPut(customerId) { mutableListOf() } += it }
    }

    override suspend fun deleteFormula(id: Int) = mutex.withLock {
        if (clubFormulas.values.none { list -> list.removeIf { it.id == id } }) fail(404, "formula_not_found")
    }

    override suspend fun addCustomerFile(customerId: Int, name: String, contentType: String, data: ByteArray): CustomerFile = mutex.withLock {
        if (customers.none { it.id == customerId }) fail(404, "customer_not_found")
        if (contentType !in setOf("image/png", "image/jpeg", "image/webp", "application/pdf") || data.isEmpty() || data.size > 2 * 1024 * 1024) fail(422, "invalid_file")
        val list = clubFiles.getOrPut(customerId) { mutableListOf() }
        if (list.size >= 20) fail(409, "too_many_files")
        CustomerFile(id(), name.trim().take(120).ifBlank { "archivo" }, contentType, now()).also { list += it }
    }

    override suspend fun deleteCustomerFile(id: Int) = mutex.withLock {
        if (clubFiles.values.none { list -> list.removeIf { it.id == id } }) fail(404, "file_not_found")
    }

    // The back office on this phone: customers in bulk, booking fixes, whole days, prices, team, account.
    private val clubCredit = mutableMapOf<Int, Long>()

    private fun bookingAt(id: Int): Booking = bookings.firstOrNull { it.booking.id == id }?.let { current(it.booking) } ?: fail(404, "booking_not_found")

    private fun updateCustomer(updated: Customer) {
        val index = customers.indexOfFirst { it.id == updated.id }
        if (index >= 0) customers[index] = updated
        bookings.indices.forEach { i ->
            if (bookings[i].booking.customer.id == updated.id) bookings[i] = bookings[i].copy(booking = bookings[i].booking.copy(customer = updated))
        }
    }

    private fun cancelByBusiness(list: List<Booking>) {
        list.forEach { item ->
            val cancelled = replace(item.copy(status = BookingStatus.CANCELLED, cancelledBy = CancelledBy.BUSINESS, holdExpiresAt = null, refundDue = item.depositPaid))
            changed(cancelled, item.status)
        }
    }

    override suspend fun customerTags(): List<TagCount> = mutex.withLock {
        customers.flatMap { it.tags }.groupingBy { it }.eachCount().map { (tag, count) -> TagCount(tag, count) }.sortedByDescending { it.count }
    }

    override suspend fun tagCustomers(customerIds: List<Int>, tag: String): Int = mutex.withLock {
        val clean = tag.trim().take(30)
        if (clean.isEmpty()) fail(422, "invalid")
        customers.filter { it.id in customerIds && clean !in it.tags }.onEach { updateCustomer(it.copy(tags = it.tags + clean)) }.size
    }

    override suspend fun renameTag(tag: String, to: String): Int = mutex.withLock {
        val clean = to.trim().take(30)
        if (clean.isEmpty()) fail(422, "invalid")
        customers.filter { tag in it.tags }.onEach { c -> updateCustomer(c.copy(tags = (c.tags.map { if (it == tag) clean else it }).distinct())) }.size
    }

    override suspend fun duplicates(): List<DuplicatePair> = mutex.withLock {
        val found = mutableListOf<DuplicatePair>()
        customers.forEachIndexed { i, a ->
            customers.drop(i + 1).forEach { b ->
                val samePhone = a.phone.filter(Char::isDigit).takeLast(8) == b.phone.filter(Char::isDigit).takeLast(8) && a.phone.isNotBlank()
                val sameName = a.fullName.trim().equals(b.fullName.trim(), ignoreCase = true)
                if (samePhone || sameName) found += DuplicatePair(a.id, a.fullName, b.id, b.fullName, if (samePhone) "phone" else "name")
            }
        }
        found
    }

    override suspend fun mergeCustomers(otherId: Int, intoId: Int) = mutex.withLock {
        if (otherId == intoId) fail(422, "same_customer")
        val into = customers.firstOrNull { it.id == intoId } ?: fail(404, "customer_not_found")
        val other = customers.firstOrNull { it.id == otherId } ?: fail(404, "customer_not_found")
        bookings.indices.forEach { i ->
            if (bookings[i].booking.customer.id == otherId) bookings[i] = bookings[i].copy(booking = bookings[i].booking.copy(customer = into))
        }
        updateCustomer(into.copy(tags = (into.tags + other.tags).distinct()))
        customers.removeIf { it.id == otherId }
        Unit
    }

    override suspend fun changeCredit(customerId: Int, amountMinor: Long, reason: String): Long = mutex.withLock {
        if (customers.none { it.id == customerId }) fail(404, "customer_not_found")
        val after = (clubCredit[customerId] ?: 0) + amountMinor
        if (after < 0) fail(422, "not_enough_credit")
        clubCredit[customerId] = after
        after
    }

    override suspend fun cancelUpcoming(customerId: Int, reason: String): Int = mutex.withLock {
        expireHolds()
        val later = bookings.map { current(it.booking) }.filter { it.customer.id == customerId && it.status.active && it.startsAt > now() }
        cancelByBusiness(later)
        later.size
    }

    private fun erase(customer: Customer) {
        updateCustomer(customer.copy(fullName = "Cliente borrado", phone = "", email = null, tags = emptyList()))
        customerNotes.remove(customer.id)
        acceptsMarketing -= customer.id
    }

    override suspend fun eraseCustomer(customerId: Int) = mutex.withLock {
        erase(customers.firstOrNull { it.id == customerId } ?: fail(404, "customer_not_found"))
    }

    override suspend fun eraseInactive(months: Int): Int = mutex.withLock {
        if (months !in 6..120) fail(422, "invalid")
        val since = now().atZone(zone).minusMonths(months.toLong()).toInstant()
        val gone = customers.filter { c ->
            c.phone.isNotBlank() && bookings.none { it.booking.customer.id == c.id && it.booking.startsAt > since }
        }
        gone.forEach(::erase)
        gone.size
    }

    override suspend fun importCustomers(csv: String): ImportResult = mutex.withLock {
        val lines = csv.lines().map { it.trim() }.filter { it.isNotEmpty() }
        if (lines.isEmpty()) fail(422, "empty_csv")
        var created = 0
        var updated = 0
        val skipped = mutableListOf<ImportSkip>()
        lines.drop(1).forEachIndexed { index, line ->
            val cells = line.split(',', ';').map { it.trim().trim('"') }
            val name = cells.getOrNull(0).orEmpty()
            val phone = cells.getOrNull(1).orEmpty()
            if (name.isEmpty()) {
                skipped += ImportSkip(index + 2, "no_name")
                return@forEachIndexed
            }
            val existed = customers.any { it.phone == phone.filter { c -> c.isDigit() || c == '+' } }
            try {
                val customer = customerFor(CustomerInput(name, phone, cells.getOrNull(2)?.ifBlank { null }))
                val tags = cells.getOrNull(3).orEmpty().split('|').map { it.trim() }.filter { it.isNotEmpty() }
                if (tags.isNotEmpty()) updateCustomer(customer.copy(tags = (customer.tags + tags).distinct()))
                if (existed) updated++ else created++
            } catch (e: TurnosException) {
                skipped += ImportSkip(index + 2, e.code ?: "invalid")
            }
        }
        ImportResult(created, updated, skipped)
    }

    override suspend fun exportContacts(): String = mutex.withLock {
        customers.filter { it.phone.isNotBlank() }.joinToString("") { c ->
            "BEGIN:VCARD\r\nVERSION:3.0\r\nFN:${c.fullName}\r\nTEL:${c.phone}\r\n" + (c.email?.let { "EMAIL:$it\r\n" } ?: "") + "END:VCARD\r\n"
        }
    }

    override suspend fun unpaid(): List<UnpaidBooking> = mutex.withLock {
        bookings.map { current(it.booking) }.filter { it.status == BookingStatus.COMPLETED && it.startsAt < now() }.mapNotNull { b ->
            val due = b.priceMinor - (if (b.depositPaid) b.depositMinor else 0) - b.counterPaidMinor
            if (due <= 0) null else UnpaidBooking(b.id, b.startsAt, b.customer.id, b.customer.fullName, b.customer.phone, b.serviceName, b.priceMinor, due)
        }.sortedByDescending { it.startsAt }
    }

    override suspend fun completePast(): Int = mutex.withLock {
        val past = bookings.map { current(it.booking) }.filter { it.status == BookingStatus.CONFIRMED && it.endsAt < now() }
        past.forEach { b -> changed(replace(b.copy(status = BookingStatus.COMPLETED)), b.status) }
        past.size
    }

    override suspend fun resendConfirmation(bookingId: Int) = mutex.withLock {
        val b = bookingAt(bookingId)
        if (!b.status.active) fail(409, "not_active")
        queue("confirmation", b.customer, "Hola ${b.customer.fullName.substringBefore(' ')}, te recordamos tu turno de ${b.serviceName} el ${whenText(b.startsAt)}.", now(), b.id)
    }

    override suspend fun changePrice(bookingId: Int, priceMinor: Long, reason: String): Booking = mutex.withLock {
        if (priceMinor < 0) fail(422, "invalid")
        replace(bookingAt(bookingId).copy(priceMinor = priceMinor))
    }

    override suspend fun changeDuration(bookingId: Int, minutes: Int): Booking = mutex.withLock {
        if (minutes !in 5..720) fail(422, "invalid")
        val b = bookingAt(bookingId)
        val end = b.startsAt.plus(Duration.ofMinutes(minutes.toLong()))
        val clash = bookings.map { current(it.booking) }.any { it.id != b.id && it.resourceId == b.resourceId && it.status.active && it.startsAt < end && it.endsAt > b.startsAt }
        if (clash) fail(409, "slot_taken")
        val updated = replace(b.copy(endsAt = end))
        val index = bookings.indexOfFirst { it.booking.id == bookingId }
        bookings[index] = bookings[index].copy(blockedUntil = end)
        updated
    }

    override suspend fun proposeTime(bookingId: Int, startsAt: Instant): Booking = mutex.withLock {
        val b = bookingAt(bookingId)
        if (!b.status.active) fail(409, "not_active")
        if (startsAt <= now()) fail(422, "in_the_past")
        queue("proposal", b.customer, "Hola ${b.customer.fullName.substringBefore(' ')}, ¿te queda bien el ${whenText(startsAt)}? Respondé desde tu turno.", now(), b.id)
        replace(b.copy(proposedStartsAt = startsAt))
    }

    override suspend fun setFlag(bookingId: Int, flagged: Boolean): Booking = mutex.withLock { replace(bookingAt(bookingId).copy(flagged = flagged)) }

    override suspend fun setLabels(bookingId: Int, labels: List<String>): Booking = mutex.withLock {
        replace(bookingAt(bookingId).copy(labels = labels.map { it.trim().take(30) }.filter { it.isNotEmpty() }.distinct().take(5)))
    }

    override suspend fun cancelDay(day: LocalDate, reason: String, close: Boolean): DayCancelled = mutex.withLock {
        expireHolds()
        val theirs = bookings.map { current(it.booking) }.filter { it.status.active && localDay(it.startsAt) == day }
        cancelByBusiness(theirs)
        if (close) closures += Block(id(), day.atStartOfDay(zone).toInstant(), day.plusDays(1).atStartOfDay(zone).toInstant(), reason.trim().take(200))
        DayCancelled(theirs.size, close)
    }

    override suspend fun reassignDay(day: LocalDate, fromResourceId: Int, toResourceId: Int, notify: Boolean): DayReassigned = mutex.withLock {
        resource(fromResourceId)
        val to = resource(toResourceId)
        if (fromResourceId == toResourceId) fail(422, "same_resource")
        var moved = 0
        var kept = 0
        bookings.map { current(it.booking) }.filter { it.resourceId == fromResourceId && it.status.active && localDay(it.startsAt) == day }.forEach { b ->
            val busy = bookings.map { current(it.booking) }.any { it.resourceId == toResourceId && it.status.active && it.startsAt < b.endsAt && it.endsAt > b.startsAt }
            if (busy) {
                kept++
            } else {
                replace(b.copy(resourceId = to.id, resourceName = to.name))
                if (notify) queue("reassigned", b.customer, "Hola ${b.customer.fullName.substringBefore(' ')}, tu turno del ${whenText(b.startsAt)} ahora es con ${to.name}.", now(), b.id)
                moved++
            }
        }
        DayReassigned(moved, kept)
    }

    override suspend fun bulkPrices(percent: Double, category: String, roundTo: Int, includeProfessionals: Boolean): BulkPriced = mutex.withLock {
        if (percent < -90 || percent > 500) fail(422, "invalid")
        fun round(value: Long): Long {
            val raised = Math.round(value * (1 + percent / 100))
            // Whole units, like the server: 100 rounds to $100.
            val step = roundTo * 100L
            return if (roundTo > 1) Math.round(raised.toDouble() / step) * step else raised
        }
        val chosen = services.filter { category.isBlank() || it.category == category }
        chosen.forEach { s -> services[services.indexOf(s)] = s.copy(priceMinor = round(s.priceMinor)) }
        var pros = 0
        if (includeProfessionals) {
            resourcePrices.keys.filter { (serviceId, _) -> chosen.any { it.id == serviceId } }.forEach { key ->
                resourcePrices[key] = round(resourcePrices.getValue(key))
                pros++
            }
        }
        BulkPriced(chosen.size, pros)
    }

    override suspend fun reorderServices(ids: List<Int>) = mutex.withLock {
        val sorted = services.sortedBy { s -> ids.indexOf(s.id).let { if (it < 0) Int.MAX_VALUE else it } }
        services.clear()
        services += sorted
    }

    override suspend fun importServices(csv: String): ServicesImported = mutex.withLock {
        val template = services.firstOrNull() ?: fail(409, "no_template")
        var created = 0
        var skipped = 0
        csv.lines().map { it.trim() }.filter { it.isNotEmpty() }.drop(1).forEach { line ->
            val cells = line.split(',', ';').map { it.trim().trim('"') }
            val name = cells.getOrNull(0).orEmpty()
            val minutes = cells.getOrNull(1)?.toIntOrNull()
            val price = cells.getOrNull(2)?.let { Money.parse(it, business.currency) }
            if (name.isEmpty() || minutes == null || minutes !in 5..720 || price == null || services.any { it.name.equals(name, ignoreCase = true) }) {
                skipped++
            } else {
                services += template.copy(id = id(), name = name.take(80), description = "", durationMinutes = minutes, priceMinor = price, category = cells.getOrNull(3).orEmpty())
                created++
            }
        }
        ServicesImported(created, skipped)
    }

    override suspend fun approveTimeOff(resourceId: Int, timeOffId: Int) = mutex.withLock {
        val list = timeOff[resourceId] ?: fail(404, "time_off_not_found")
        val index = list.indexOfFirst { it.id == timeOffId }.takeIf { it >= 0 } ?: fail(404, "time_off_not_found")
        list[index] = list[index].copy(pending = false)
    }

    override suspend fun staffMessages(): List<StaffMessage> = mutex.withLock {
        // The demo has no team besides the owner, so nothing is sent to the team.
        emptyList()
    }

    override suspend fun cancelMessage(id: Int) = mutex.withLock {
        val message = messages.firstOrNull { it.id == id } ?: fail(404, "notification_not_found")
        if (statusOf(message) != MessageStatus.SCHEDULED) fail(409, "not_scheduled")
        message.cancelled = true
    }

    override suspend fun anniversaries(): List<Anniversary> = mutex.withLock {
        val today = localDay(now())
        val week = today.get(java.time.temporal.IsoFields.WEEK_OF_WEEK_BASED_YEAR)
        bookings.map { it.booking }.filter { it.status == BookingStatus.COMPLETED }.groupBy { it.customer.id }
            .mapNotNull { (_, list) ->
                val first = localDay(list.minOf { it.startsAt })
                val who = list.first().customer
                if (first.year < today.year && first.get(java.time.temporal.IsoFields.WEEK_OF_WEEK_BASED_YEAR) == week) {
                    Anniversary(who.id, who.fullName, who.phone, first, who.id in acceptsMarketing)
                } else {
                    null
                }
            }
    }

    override suspend fun sendAnniversaries(): Int {
        val list = anniversaries().filter { it.acceptsMarketing }
        mutex.withLock {
            list.forEach { a -> customers.firstOrNull { it.id == a.customerId }?.let { queue("anniversary", it, "¡Hola ${a.fullName.substringBefore(' ')}! Hoy hace años de tu primera visita a ${business.name}. ¡Gracias!", now(), null) } }
        }
        return list.size
    }

    override suspend fun couponBatch(prefix: String, count: Int, kind: CouponKind, value: Long, validUntil: LocalDate?): List<Coupon> = mutex.withLock {
        val clean = Sales.normalize(prefix)
        if (clean.length !in 2..12 || count !in 1..200 || value <= 0 || (kind == CouponKind.PERCENT && value > 100)) fail(422, "invalid")
        val letters = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789"
        (1..count).map { n ->
            var code: String
            var salt = 0
            do {
                code = "$clean-" + (1..5).map { letters[(n * 7 + it * 11 + salt * 3 + nextId) % letters.length] }.joinToString("")
                salt++
            } while (coupons.any { it.code == code })
            Coupon(id(), code, kind, value, emptyList(), 1, 0, validUntil, true).also { coupons += it }
        }
    }

    override suspend fun expiringPackages(days: Int): List<ExpiringPackage> = mutex.withLock {
        val until = now().plus(Duration.ofDays(days.toLong()))
        owned.filter { it.owned.sessionsLeft > 0 && it.owned.expiresAt > now() && it.owned.expiresAt <= until }.mapNotNull { o ->
            customers.firstOrNull { it.id == o.customerId }?.let { c ->
                ExpiringPackage(o.owned.id, c.id, c.fullName, c.phone, o.owned.name, o.owned.sessionsLeft, o.owned.expiresAt)
            }
        }.sortedBy { it.expiresAt }
    }

    override suspend fun copyFixedExpenses(month: YearMonth): FixedCopied = mutex.withLock {
        // The demo's expenses aren't marked as fixed, so there's nothing to copy.
        FixedCopied(0, 0)
    }

    override suspend fun reassignPayment(paymentId: Int, resourceId: Int) = mutex.withLock {
        resource(resourceId)
        val index = counter.indexOfFirst { it.id == paymentId }.takeIf { it >= 0 } ?: fail(404, "payment_not_found")
        counter[index] = counter[index].copy(resourceId = resourceId)
    }

    override suspend fun changePassword(current: String, new: String) = mutex.withLock {
        // The demo has no account: it only checks the new password's length, as the server does.
        if (new.length < 10) fail(422, "password_too_short")
    }

    override suspend fun sessions(): List<AccountSession> = mutex.withLock {
        listOf(AccountSession(1, now().minus(Duration.ofDays(1)), now().plus(Duration.ofDays(30)), "Este teléfono (demo)", current = true))
    }

    override suspend fun closeOtherSessions(): Int = 0

    override suspend fun exportBusiness(): String = mutex.withLock {
        "{\n  \"business\": ${jsonText(business.name)},\n  \"services\": ${services.size},\n  \"customers\": ${customers.size},\n  \"bookings\": ${bookings.size}\n}"
    }

    override suspend fun exportBookings(from: LocalDate, to: LocalDate): String = mutex.withLock {
        val rows = bookings.map { current(it.booking) }.filter { localDay(it.startsAt) in from..to }.sortedBy { it.startsAt }
        "fecha,hora,cliente,servicio,profesional,estado,precio\n" + rows.joinToString("\n") { b ->
            val at = b.startsAt.atZone(zone)
            listOf(at.toLocalDate().toString(), "%02d:%02d".format(at.hour, at.minute), b.customer.fullName, b.serviceName, b.resourceName, b.status.name.lowercase(), Money.format(b.priceMinor, b.currency))
                .joinToString(",") { "\"" + it.replace("\"", "\"\"") + "\"" }
        }
    }

    override suspend fun exportReviews(): String = mutex.withLock {
        "fecha,cliente,servicio,puntaje,comentario\n" + reviews.sortedBy { it.createdAt }.joinToString("\n") { r ->
            listOf(localDay(r.createdAt).toString(), r.customerName, r.serviceName, r.rating.toString(), r.comment).joinToString(",") { "\"" + it.replace("\"", "\"\"") + "\"" }
        }
    }

    // The customer's extras on this phone: notes, lateness, quiet, shared places, contact and photos.
    private val visitNotes = mutableMapOf<String, String>()
    private val visitLate = mutableMapOf<String, Int>()
    private val visitQuiet = mutableSetOf<String>()
    private val visitSpots = mutableMapOf<String, Pair<Int, String>>()
    private val visitContact = mutableMapOf<String, String>()
    private val visitPhotos = mutableMapOf<String, Int>()
    private var visitViews = 0

    override suspend fun soonestByPro(slug: String, serviceId: Int): List<ProSoonest> {
        val service = mutex.withLock {
            if (slug != business.slug) fail(404, "business_not_found")
            service(serviceId)
        }
        val today = localDay(now())
        return service.resourceIds.mapNotNull { id -> resources.firstOrNull { it.id == id && it.active } }.map { r ->
            var first: Instant? = null
            for (offset in 0 until 30) {
                first = availability(slug, serviceId, today.plusDays(offset.toLong()), r.id, 1, emptyList()).firstOrNull { it.startsAt > now() }?.startsAt
                if (first != null) break
            }
            ProSoonest(r.id, r.name, first)
        }.sortedBy { it.startsAt ?: Instant.MAX }
    }

    override suspend fun link(code: String): LinkInfo = mutex.withLock {
        val found = clubLinks.firstOrNull { it.code == code.trim().uppercase() } ?: fail(404, "link_not_found")
        LinkInfo(business.slug, found.serviceId, found.label, found.usedAt != null)
    }

    override suspend fun recordView(slug: String) = mutex.withLock {
        if (slug != business.slug) fail(404, "business_not_found")
        visitViews++
        Unit
    }

    override suspend fun buyGiftCard(slug: String, amountMinor: Long, buyer: CustomerInput, recipient: String, message: String, recipientPhone: String?, deliverAt: Instant?): GiftCardBought = mutex.withLock {
        if (slug != business.slug) fail(404, "business_not_found")
        if (amountMinor < 100_000 || amountMinor > 50_000_000) fail(422, "invalid_amount")
        customerFor(buyer)
        val letters = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789"
        val code = "G" + (1..7).map { letters[(nextId * 5 + it * 17) % letters.length] }.joinToString("")
        val expires = localDay(now()).plusYears(1)
        giftCards += GiftCard(id(), code, amountMinor, amountMinor, recipient.trim().take(120), expires, true, now())
        GiftCardBought(code, amountMinor, recipient.trim().take(120), expires.atStartOfDay(zone).toInstant())
    }

    override suspend fun checkGiftCard(slug: String, code: String): GiftCardBalance = mutex.withLock {
        if (slug != business.slug) fail(404, "business_not_found")
        val card = giftCards.firstOrNull { it.code == Sales.normalize(code) } ?: fail(404, "gift_card_not_found")
        val expired = card.expiresAt != null && card.expiresAt < localDay(now())
        GiftCardBalance(card.balanceMinor, card.amountMinor, business.currency, card.expiresAt?.atStartOfDay(zone)?.toInstant(), card.active && !expired && card.balanceMinor > 0, card.recipient, "")
    }

    override suspend fun buyPackage(slug: String, packageId: Int, buyer: CustomerInput, giftTo: CustomerInput?, message: String): PackageBought = mutex.withLock {
        if (slug != business.slug) fail(404, "business_not_found")
        val pack = salesPackages.firstOrNull { it.id == packageId && it.active } ?: fail(404, "package_not_found")
        customerFor(buyer)
        val who = customerFor(giftTo ?: buyer)
        val item = OwnedPackage(id(), pack.id, pack.name, pack.sessions, pack.sessions, now().plus(Duration.ofDays(pack.validDays.toLong())))
        owned += DemoOwned(who.id, item, pack.serviceIds)
        PackageBought(pack.name, pack.sessions, item.expiresAt)
    }

    override suspend fun classes(slug: String, days: Int): List<ClassTime> {
        val group = mutex.withLock {
            if (slug != business.slug) fail(404, "business_not_found")
            services.filter { it.active && it.online && it.isClass }
        }
        val today = localDay(now())
        return group.flatMap { s ->
            (0 until days).flatMap { offset ->
                availability(slug, s.id, today.plusDays(offset.toLong()), null, 1, emptyList()).filter { it.startsAt > now() }.map { slot ->
                    val id = slot.resourceIds.first()
                    ClassTime(s.id, s.name, id, resources.firstOrNull { it.id == id }?.name.orEmpty(), slot.startsAt, slot.seatsLeft ?: s.capacity, slot.priceMinor ?: s.priceMinor)
                }
            }
        }.sortedBy { it.startsAt }.take(50)
    }

    override suspend fun openSpots(slug: String): List<OpenSpot> = mutex.withLock {
        if (slug != business.slug) fail(404, "business_not_found")
        visitSpots.filter { it.value.first > 0 }.mapNotNull { (token, spots) ->
            bookings.firstOrNull { it.token == token }?.let { item ->
                val b = current(item.booking)
                if (!b.status.active || b.startsAt <= now()) null else OpenSpot(b.serviceName, b.startsAt, b.resourceName, spots.first, spots.second, view(item).code)
            }
        }.sortedBy { it.startsAt }
    }

    override suspend fun shareSpots(token: String, spots: Int, note: String): MyBooking = mutex.withLock {
        val item = mine(token)
        if (spots !in 0..20) fail(422, "invalid")
        if (spots > 0 && !current(item.booking).status.active) fail(409, "not_active")
        if (spots == 0) visitSpots.remove(token) else visitSpots[token] = spots to note.trim().take(200)
        view(mine(token))
    }

    override suspend fun publicQuote(code: String): PublicQuote = mutex.withLock {
        val q = clubQuotes.firstOrNull { it.code == code.trim().uppercase() } ?: fail(404, "quote_not_found")
        PublicQuote(business.name, business.slug, q.customerName, q.items, q.totalMinor, q.note, q.validUntil, business.currency)
    }

    override suspend fun nextFreeDay(slug: String, serviceId: Int, resourceId: Int?, fromDay: LocalDate?): NextFreeDay {
        val start = fromDay ?: localDay(now())
        for (offset in 0 until 60) {
            val day = start.plusDays(offset.toLong())
            val slots = availability(slug, serviceId, day, resourceId, 1, emptyList()).filter { it.startsAt > now() }
            if (slots.isNotEmpty()) return NextFreeDay(day, slots)
        }
        return NextFreeDay(null, emptyList())
    }

    override suspend fun setBookingNote(token: String, note: String): MyBooking = mutex.withLock {
        mine(token)
        visitNotes[token] = note.trim().take(500)
        view(mine(token))
    }

    override suspend fun runningLate(token: String, minutes: Int): MyBooking = mutex.withLock {
        val item = mine(token)
        if (minutes !in 5..120) fail(422, "invalid")
        if (!current(item.booking).status.active) fail(409, "not_active")
        visitLate[token] = minutes
        view(mine(token))
    }

    override suspend fun setMessagesOff(token: String, off: Boolean): MyBooking = mutex.withLock {
        mine(token)
        if (off) visitQuiet += token else visitQuiet -= token
        view(mine(token))
    }

    override suspend fun setContactPreference(token: String, preference: String): MyBooking = mutex.withLock {
        mine(token)
        if (preference !in setOf("", "whatsapp", "llamada", "email", "sms")) fail(422, "invalid")
        visitContact[token] = preference
        view(mine(token))
    }

    override suspend fun otherBookings(token: String): List<OtherBooking> = mutex.withLock {
        val me = current(mine(token).booking)
        bookings.filter { it.token != token && it.booking.customer.id == me.customer.id }.map { item ->
            val b = current(item.booking)
            OtherBooking(b.serviceName, b.resourceName, b.startsAt, b.status, view(item).code)
        }.sortedByDescending { it.startsAt }
    }

    override suspend fun checkIn(slug: String, phone: String?, code: String): CheckedIn = mutex.withLock {
        if (slug != business.slug) fail(404, "business_not_found")
        val today = localDay(now())
        val digits = phone?.filter(Char::isDigit).orEmpty()
        val item = bookings.firstOrNull { item ->
            val b = current(item.booking)
            b.status.active && localDay(b.startsAt) == today &&
                ((digits.length >= 6 && b.customer.phone.filter(Char::isDigit).endsWith(digits.takeLast(8))) || (code.isNotBlank() && view(item).code.equals(code.trim(), ignoreCase = true)))
        } ?: fail(404, "booking_not_found")
        val b = current(item.booking)
        replace(b.copy(arrivedAt = now()))
        CheckedIn(b.customer.fullName.substringBefore(' '), b.startsAt, b.serviceName, b.resourceName)
    }

    override suspend fun reviewsPage(slug: String, offset: Int, sort: ReviewSort, stars: Int?): ReviewsPage = mutex.withLock {
        if (slug != business.slug) fail(404, "business_not_found")
        val shown = reviews.filter { !it.hidden && (stars == null || it.rating == stars) }
        val sorted = when (sort) {
            ReviewSort.NEWEST -> shown.sortedByDescending { it.createdAt }
            ReviewSort.BEST -> shown.sortedWith(compareByDescending<Review> { it.rating }.thenByDescending { it.createdAt })
            ReviewSort.WORST -> shown.sortedWith(compareBy<Review> { it.rating }.thenByDescending { it.createdAt })
        }
        val all = reviews.filter { !it.hidden }
        val page = sorted.drop(offset).take(10)
        ReviewsPage(
            if (all.isEmpty()) null else all.map { it.rating }.average(), all.size,
            page.map { ReviewPageItem(it.customerName.substringBefore(' '), it.rating, it.comment, it.createdAt, "", false, emptyList()) },
            if (offset + 10 < sorted.size) offset + 10 else null,
        )
    }

    override suspend fun addBookingPhoto(token: String, contentType: String, data: ByteArray): MyBooking = mutex.withLock {
        mine(token)
        if (contentType !in setOf("image/png", "image/jpeg", "image/webp") || data.isEmpty() || data.size > 2 * 1024 * 1024) fail(422, "invalid_photo")
        val count = visitPhotos[token] ?: 0
        if (count >= 5) fail(409, "too_many_photos")
        visitPhotos[token] = count + 1
        view(mine(token))
    }

    // The settings the app edits on its "more settings" page; the demo keeps them on this phone.
    private val moreValues = mutableMapOf<String, Any?>()

    override suspend fun moreSettings(): Map<String, Any?> = mutex.withLock {
        MORE_SETTINGS.associate { it.key to (if (it.key in moreValues) moreValues[it.key] else it.default) }
    }

    override suspend fun saveMoreSettings(changes: Map<String, Any?>): Map<String, Any?> = mutex.withLock {
        changes.forEach { (key, value) ->
            val spec = MORE_SETTINGS.firstOrNull { it.key == key } ?: fail(422, "invalid")
            val number = value as? Long
            if (number != null && (number < spec.min || (spec.max > 0 && number > spec.max))) fail(422, "invalid")
            if (value is String && spec.maxLength > 0 && value.length > spec.maxLength) fail(422, "invalid")
            if (value is List<*> && spec.maxItems > 0 && value.size > spec.maxItems) fail(422, "invalid")
            moreValues[key] = value
        }
        MORE_SETTINGS.associate { it.key to (if (it.key in moreValues) moreValues[it.key] else it.default) }
    }

    // Tanda 121: polls, stock, pay links, checklist, search and customer extras.

    private val servicePrefs = mutableMapOf<Pair<Int, Int>, ServicePref>()
    private val familyOf = mutableMapOf<Int, Int>()
    private data class DemoPoll(var poll: Poll, val votes: MutableList<Pair<String, List<PollPick>>> = mutableListOf())
    private val demoPolls = mutableListOf<DemoPoll>()
    private val orders = mutableListOf<PurchaseOrder>()
    private val stockMoves = mutableListOf<StockMove>()
    private val demoPayLinks = mutableListOf<PayLink>()
    private val checklistItems = mutableListOf(
        ChecklistItem(9001, "Prender las luces y el aire", "open", false, "", null),
        ChecklistItem(9002, "Revisar la agenda del día", "open", false, "", null),
        ChecklistItem(9003, "Cerrar la caja", "close", false, "", null),
    )
    private val checklistTicks = mutableMapOf<Pair<Int, LocalDate>, Instant>()
    private val budgets = sortedMapOf<String, Long>()
    private var overbookNext = false
    private val npsAnswers = mutableMapOf<Int, Int>()

    private fun moreLong(key: String, default: Long = 0): Long = moreValues[key] as? Long ?: default

    private fun yearSpent(customerId: Int): Long {
        val year = now().atZone(zone).year
        return bookings.map { it.booking }.filter { it.customer.id == customerId && it.status == BookingStatus.COMPLETED && it.startsAt.atZone(zone).year == year }.sumOf { it.priceMinor }
    }

    private fun tierOf(customerId: Int): Pair<String, Int> {
        val spent = yearSpent(customerId)
        val gold = moreLong("tier_gold_minor")
        val silver = moreLong("tier_silver_minor")
        return when {
            gold > 0 && spent >= gold -> "gold" to moreLong("tier_gold_percent").toInt()
            silver > 0 && spent >= silver -> "silver" to moreLong("tier_silver_percent").toInt()
            else -> "" to 0
        }
    }

    private fun member(id: Int): FamilyMember = customers.firstOrNull { it.id == id }?.let { FamilyMember(it.id, it.fullName, it.phone) } ?: fail(404, "customer_not_found")

    override suspend fun customerExtras(customerId: Int): CustomerExtras = mutex.withLock {
        member(customerId)
        val (tier, percent) = tierOf(customerId)
        CustomerExtras(
            familyOf[customerId]?.let { member(it) },
            familyOf.filterValues { it == customerId }.keys.map { member(it) },
            tier, percent, yearSpent(customerId),
            servicePrefs.values.filter { it.customerId == customerId }.sortedBy { it.serviceName },
            demoPayLinks.filter { it.customerId == customerId },
        )
    }

    override suspend fun setServicePref(customerId: Int, serviceId: Int, durationMinutes: Int?, priceMinor: Long?, note: String): ServicePref? = mutex.withLock {
        val who = member(customerId)
        val service = service(serviceId)
        if (durationMinutes != null && durationMinutes !in 5..720 || priceMinor != null && priceMinor < 0) fail(422, "invalid")
        if (durationMinutes == null && priceMinor == null) {
            servicePrefs.remove(customerId to serviceId)
            return@withLock null
        }
        ServicePref(serviceId, service.name, customerId, who.fullName, durationMinutes, priceMinor, service.durationMinutes, service.priceMinor, note.trim().take(200))
            .also { servicePrefs[customerId to serviceId] = it }
    }

    override suspend fun setFamily(customerId: Int, familyOfId: Int?): FamilyMember = mutex.withLock {
        val who = member(customerId)
        if (familyOfId == null) {
            familyOf.remove(customerId)
        } else {
            member(familyOfId)
            if (familyOfId == customerId || familyOf[familyOfId] != null) fail(422, "invalid_family")
            familyOf[customerId] = familyOfId
        }
        who
    }

    private fun pollView(item: DemoPoll): Poll {
        val p = item.poll
        val options = p.options.mapIndexed { i, o ->
            val yes = item.votes.filter { (_, picks) -> picks.any { it.index == i && !it.maybe } }
            o.copy(
                yes = yes.size,
                maybe = item.votes.count { (_, picks) -> picks.any { it.index == i && it.maybe } },
                names = yes.map { it.first },
                full = o.cap > 0 && yes.size >= o.cap,
            )
        }
        return p.copy(options = options, votes = item.votes.size, noneFit = item.votes.count { it.second.isEmpty() })
    }

    override suspend fun polls(): List<Poll> = mutex.withLock { demoPolls.map(::pollView).sortedByDescending { it.id } }

    override suspend fun createPoll(title: String, note: String, options: List<PollOptionInput>, closesAt: Instant?, resourceId: Int?): Poll = mutex.withLock {
        if (title.isBlank() || options.size !in 2..10 || options.any { it.minutes !in 5..720 || it.cap !in 0..500 }) fail(422, "invalid")
        resourceId?.let { resource(it) }
        val code = UUID.randomUUID().toString().replace("-", "").take(10)
        val poll = Poll(
            id(), code, title.trim().take(120), note.trim().take(500),
            options.sortedBy { it.startsAt }.map { PollOption(it.startsAt, it.minutes, it.cap, 0, 0, emptyList(), false) },
            closesAt, false, null, 0, 0, "demo://encuesta/$code", "${business.name}: ${title.trim()}. Elegí los horarios que te sirven: demo://encuesta/$code",
        )
        DemoPoll(poll).also { demoPolls += it }.let(::pollView)
    }

    override suspend fun closePoll(id: Int, chosen: Int, block: Boolean, tell: Boolean): PollClosed = mutex.withLock {
        val item = demoPolls.firstOrNull { it.poll.id == id } ?: fail(404, "poll_not_found")
        if (item.poll.closed) fail(409, "poll_closed")
        if (chosen !in item.poll.options.indices) fail(422, "invalid")
        item.poll = item.poll.copy(closed = true, chosen = chosen)
        PollClosed(pollView(item), if (tell) item.votes.size else 0, block)
    }

    override suspend fun deletePoll(id: Int) = mutex.withLock {
        if (!demoPolls.removeAll { it.poll.id == id }) fail(404, "poll_not_found")
    }

    /** A customer's answer, as the poll's page sends it. */
    suspend fun votePoll(code: String, name: String, picks: List<PollPick>): Poll = mutex.withLock {
        val item = demoPolls.firstOrNull { it.poll.code == code } ?: fail(404, "poll_not_found")
        if (item.poll.closed) fail(409, "poll_closed")
        item.votes.removeAll { it.first == name.trim() }
        item.votes += name.trim() to picks.filter { it.index in item.poll.options.indices }
        pollView(item)
    }

    private fun orderMessage(supplier: String, lines: List<OrderLine>): String =
        "Hola${if (supplier.isBlank()) "" else " $supplier"}, te hago un pedido para ${business.name}:\n" + lines.joinToString("\n") { "- ${it.quantity} x ${it.productName}" }

    override suspend fun purchaseOrders(): List<PurchaseOrder> = mutex.withLock {
        orders.map { o -> o.copy(late = o.receivedAt == null && o.sentAt != null && Duration.between(o.sentAt, now()).toDays() >= 7) }.sortedByDescending { it.createdAt }
    }

    override suspend fun createOrder(supplier: String, supplierPhone: String, note: String, lines: List<OrderLineInput>): PurchaseOrder = mutex.withLock {
        if (lines.isEmpty() || lines.any { it.quantity !in 1..100000 }) fail(422, "invalid")
        val read = lines.map { l ->
            val p = products.firstOrNull { it.id == l.productId } ?: fail(404, "product_not_found")
            OrderLine(p.id, p.name, l.quantity, l.costMinor)
        }
        PurchaseOrder(
            id(), supplier.trim().take(120), supplierPhone.trim().take(32), note.trim().take(300), read,
            read.sumOf { (it.costMinor ?: 0) * it.quantity }, null, null, now(), orderMessage(supplier.trim(), read), false,
        ).also { orders += it }
    }

    override suspend fun ordersFromShoppingList(): List<PurchaseOrder> {
        val low = shoppingList()
        if (low.isEmpty()) return emptyList()
        return listOf(createOrder("", "", "", low.map { OrderLineInput(it.productId, it.suggested) }))
    }

    private fun order(id: Int): Int = orders.indexOfFirst { it.id == id }.takeIf { it >= 0 } ?: fail(404, "order_not_found")

    override suspend fun sendOrder(id: Int): PurchaseOrder = mutex.withLock {
        val i = order(id)
        orders[i].copy(sentAt = orders[i].sentAt ?: now()).also { orders[i] = it }
    }

    override suspend fun receiveOrder(id: Int): PurchaseOrder = mutex.withLock {
        val i = order(id)
        val o = orders[i]
        if (o.receivedAt != null) fail(409, "already_received")
        o.lines.forEach { l ->
            val p = products.indexOfFirst { it.id == l.productId }
            if (p >= 0) {
                products[p] = products[p].copy(stock = (products[p].stock ?: 0) + l.quantity)
                stockMoves += StockMove(id(), l.productId, l.productName, l.quantity, "order", "", l.costMinor ?: 0, staff.first { it.owner }.fullName, now())
            }
        }
        o.copy(receivedAt = now(), sentAt = o.sentAt ?: now()).also { orders[i] = it }
    }

    override suspend fun deleteOrder(id: Int) = mutex.withLock {
        orders.removeAt(order(id))
        Unit
    }

    override suspend fun adjustStock(productId: Int, change: Int?, counted: Int?, reason: StockReason, note: String): StockMove = mutex.withLock {
        val i = products.indexOfFirst { it.id == productId }.takeIf { it >= 0 } ?: fail(404, "product_not_found")
        val p = products[i]
        val stock = p.stock ?: fail(409, "no_stock")
        val delta = when {
            counted != null -> counted - stock
            change != null -> change
            else -> fail(422, "invalid")
        }
        if (delta == 0) fail(422, "no_change")
        products[i] = p.copy(stock = maxOf(0, stock + delta))
        val why = if (counted != null) StockReason.COUNT else reason
        StockMove(id(), p.id, p.name, delta, why.wire, note.trim().take(200), costOf(p) * -minOf(delta, 0), staff.first { it.owner }.fullName, now()).also { stockMoves += it }
    }

    override suspend fun stockMoves(productId: Int): List<StockMove> = mutex.withLock {
        stockMoves.filter { it.productId == productId }.sortedByDescending { it.createdAt }
    }

    override suspend fun stockReport(): StockReport = mutex.withLock {
        val tracked = products.filter { it.active && it.stock != null }
        val losses = stockMoves.filter { it.reason == "loss" || it.reason == "breakage" }
        val since = now().minus(Duration.ofDays(60))
        StockReport(
            business.currency,
            tracked.sumOf { it.stock ?: 0 },
            tracked.sumOf { costOf(it) * (it.stock ?: 0) },
            tracked.sumOf { it.priceMinor * (it.stock ?: 0) },
            losses.sumOf { it.costMinor },
            losses.sortedByDescending { it.createdAt }.take(20),
            tracked.filter { p -> sales.none { it.productId == p.id && it.createdAt > since } }.map { it.name },
            orders.count { it.receivedAt == null && it.sentAt != null && Duration.between(it.sentAt, now()).toDays() >= 7 },
        )
    }

    private fun payLinkView(link: PayLink): PayLink =
        if (link.paidAt == null && link.expiresAt != null && link.expiresAt < now()) link.copy(status = "expired") else link

    override suspend fun payLinks(): List<PayLink> = mutex.withLock { demoPayLinks.map(::payLinkView).sortedByDescending { it.createdAt } }

    override suspend fun createPayLink(concept: String, amountMinor: Long, customerId: Int?, expiresOn: LocalDate?): PayLink = mutex.withLock {
        if (concept.isBlank() || amountMinor < 100) fail(422, "invalid")
        val who = customerId?.let { member(it) }
        val code = UUID.randomUUID().toString().replace("-", "").take(10)
        val amount = com.fodorico.turnos.domain.Money.format(amountMinor, business.currency)
        PayLink(
            id(), code, concept.trim().take(120), amountMinor, business.currency, who?.id, who?.fullName.orEmpty(),
            expiresOn?.plusDays(1)?.atStartOfDay(zone)?.toInstant(), null, "", "open", "demo://cobro/$code",
            "${business.name}: $concept por $amount. Pagalo acá: demo://cobro/$code", now(),
        ).also { demoPayLinks += it }
    }

    override suspend fun deletePayLink(id: Int) = mutex.withLock {
        val link = demoPayLinks.firstOrNull { it.id == id } ?: fail(404, "pay_link_not_found")
        if (link.paidAt != null) fail(409, "already_paid")
        demoPayLinks.remove(link)
        Unit
    }

    /** What the pay link's page does when someone pays (simulated). */
    suspend fun payPayLink(code: String, fullName: String): PayLink = mutex.withLock {
        val i = demoPayLinks.indexOfFirst { it.code == code }.takeIf { it >= 0 } ?: fail(404, "pay_link_not_found")
        val link = payLinkView(demoPayLinks[i])
        if (link.status != "open") fail(409, if (link.status == "paid") "already_paid" else "link_expired")
        link.copy(paidAt = now(), paidBy = fullName.trim(), status = "paid").also { demoPayLinks[i] = it }
    }

    private fun tick(item: ChecklistItem, day: LocalDate): ChecklistItem {
        val at = checklistTicks[item.id to day]
        return item.copy(done = at != null, doneAt = at, by = if (at != null) staff.first { it.owner }.fullName else "")
    }

    override suspend fun checklist(day: LocalDate): List<ChecklistItem> = mutex.withLock {
        checklistItems.sortedWith(compareBy({ it.part != "open" }, { it.id })).map { tick(it, day) }
    }

    override suspend fun addChecklistItem(text: String, part: String): ChecklistItem = mutex.withLock {
        if (text.isBlank() || part !in listOf("open", "close")) fail(422, "invalid")
        ChecklistItem(id(), text.trim().take(120), part, false, "", null).also { checklistItems += it }
    }

    override suspend fun deleteChecklistItem(id: Int) = mutex.withLock {
        if (!checklistItems.removeAll { it.id == id }) fail(404, "item_not_found")
        checklistTicks.keys.removeAll { it.first == id }
        Unit
    }

    override suspend fun tickChecklist(id: Int, day: LocalDate, done: Boolean): ChecklistItem = mutex.withLock {
        val item = checklistItems.firstOrNull { it.id == id } ?: fail(404, "item_not_found")
        if (done) checklistTicks[id to day] = now() else checklistTicks.remove(id to day)
        tick(item, day)
    }

    override suspend fun checklistHistory(days: Int): List<ChecklistDay> = mutex.withLock {
        val today = now().atZone(zone).toLocalDate()
        (0 until days.coerceIn(1, 90)).map { back ->
            val day = today.minusDays(back.toLong())
            ChecklistDay(day, checklistItems.count { checklistTicks.containsKey(it.id to day) }, checklistItems.size)
        }
    }

    override suspend fun search(query: String): List<SearchHit> = mutex.withLock {
        val q = query.trim().lowercase()
        if (q.length < 2) fail(422, "invalid")
        val digits = q.filter { it.isDigit() }
        val hits = mutableListOf<SearchHit>()
        customers.filter { it.fullName.lowercase().contains(q) || digits.length >= 3 && it.phone.contains(digits) }.take(8)
            .forEach { hits += SearchHit("customer", it.id, it.fullName, it.phone, null) }
        bookings.map { it.booking }.filter { it.customer.fullName.lowercase().contains(q) || it.serviceName.lowercase().contains(q) || it.note.lowercase().contains(q) }
            .sortedByDescending { it.startsAt }.take(8)
            .forEach { hits += SearchHit("booking", it.id, "${it.customer.fullName} · ${it.serviceName}", it.resourceName, it.startsAt) }
        services.filter { it.name.lowercase().contains(q) }.take(5).forEach { hits += SearchHit("service", it.id, it.name, "", null) }
        products.filter { it.name.lowercase().contains(q) }.take(5).forEach { hits += SearchHit("product", it.id, it.name, it.stock?.toString().orEmpty(), null) }
        resources.filter { it.name.lowercase().contains(q) }.take(5).forEach { hits += SearchHit("resource", it.id, it.name, it.kind, null) }
        hits
    }

    override suspend fun refundPart(bookingId: Int, amountMinor: Long): Booking = mutex.withLock {
        val b = bookings.firstOrNull { it.booking.id == bookingId }?.booking ?: fail(404, "booking_not_found")
        val paid = if (b.depositPaid) b.depositMinor else 0
        if (amountMinor < 1 || amountMinor > paid - b.refundedMinor) fail(422, "too_much")
        logActivity("refund_part", b, amountMinor = amountMinor)
        replace(b.copy(refundedMinor = b.refundedMinor + amountMinor, refundDue = false))
    }

    override suspend fun confirmPencil(bookingId: Int): Booking = mutex.withLock {
        val b = bookings.firstOrNull { it.booking.id == bookingId }?.booking ?: fail(404, "booking_not_found")
        if (b.tentativeUntil == null) fail(409, "not_pencilled")
        replace(b.copy(tentativeUntil = null))
    }

    override suspend fun restoreBooking(bookingId: Int): Booking = mutex.withLock {
        val item = bookings.firstOrNull { it.booking.id == bookingId } ?: fail(404, "booking_not_found")
        val b = item.booking
        if (b.status != BookingStatus.CANCELLED) fail(409, "not_cancelled")
        if (b.startsAt <= now()) fail(409, "already_started")
        val taken = bookings.any {
            val o = it.booking
            o.id != b.id && !o.overbooked && o.resourceId == b.resourceId && holdsTime(o, now()) && b.startsAt < it.blockedUntil && o.startsAt < item.blockedUntil
        }
        if (taken) fail(409, "slot_taken")
        logActivity("booking_restored", b)
        replace(b.copy(status = BookingStatus.CONFIRMED, cancelledBy = null))
    }

    override suspend fun bookingHistory(bookingId: Int): List<HistoryEntry> = mutex.withLock {
        val b = bookings.firstOrNull { it.booking.id == bookingId }?.booking ?: fail(404, "booking_not_found")
        listOf(HistoryEntry(b.createdAt ?: b.startsAt, "booking_created", if (b.online) b.customer.fullName else staff.first { it.owner }.fullName)) +
            activityLog.filter { it.bookingId == bookingId && it.action != "booking_created" }.map { HistoryEntry(it.at, it.action, it.userName) }
    }

    override suspend fun bookSpecial(
        serviceId: Int,
        resourceId: Int,
        startsAt: Instant,
        customer: CustomerInput,
        note: String,
        tentative: Boolean,
        overbook: Boolean,
        seats: Int,
        extraIds: List<Int>,
    ): Booking {
        if (overbook) {
            mutex.withLock {
                val cap = moreLong("overbook_daily")
                if (cap <= 0) fail(409, "overbook_off")
                val day = startsAt.atZone(zone).toLocalDate()
                val taken = bookings.count { it.booking.overbooked && it.booking.startsAt.atZone(zone).toLocalDate() == day && it.booking.status in listOf(BookingStatus.CONFIRMED, BookingStatus.COMPLETED) }
                if (taken >= cap) fail(409, "overbook_full")
                overbookNext = true
            }
        }
        val made = try {
            book(serviceId, resourceId, startsAt, customer, note, seats, extraIds)
        } finally {
            overbookNext = false
        }
        return mutex.withLock {
            val pencil = if (tentative) now().plus(Duration.ofHours(moreLong("pencil_hours", 24))) else null
            replace(made.copy(tentativeUntil = pencil, overbooked = overbook))
        }
    }

    override suspend fun moreReports(from: LocalDate, to: LocalDate): MoreReports = mutex.withLock {
        val inRange = bookings.map { it.booking }.filter { it.startsAt.atZone(zone).toLocalDate() in from..to }
        val done = inRange.filter { it.status == BookingStatus.COMPLETED }
        val firstVisit = bookings.map { it.booking }.filter { it.status == BookingStatus.COMPLETED }.groupBy { it.customer.id }.mapValues { (_, list) -> list.minOf { it.startsAt } }
        val (newOnes, returning) = done.partition { firstVisit[it.customer.id] == it.startsAt }
        val ratings = reviews.groupBy { r -> bookings.firstOrNull { it.booking.id == r.bookingId }?.booking?.resourceId }
        MoreReports(
            business.currency,
            giftCards.sumOf { it.balanceMinor },
            giftCards.count { it.balanceMinor > 0 },
            newOnes.takeIf { it.isNotEmpty() }?.let { l -> l.sumOf { it.priceMinor } / l.size },
            returning.takeIf { it.isNotEmpty() }?.let { l -> l.sumOf { it.priceMinor } / l.size },
            resources.map { r ->
                val mine = done.filter { it.resourceId == r.id }
                TeamRank(r.id, r.name, mine.sumOf { it.priceMinor }, mine.size, ratings[r.id]?.map { it.rating }?.average(), null)
            }.sortedByDescending { it.revenueMinor },
            customers.count { it.email.isNullOrBlank() },
            inRange.filter { it.status == BookingStatus.CANCELLED && it.cancelReason.isNotBlank() }.groupingBy { it.cancelReason }.eachCount().toList().sortedByDescending { it.second },
            npsAnswers.values.toList().let { a -> NpsSummary(a.size, a.count { it >= 9 }, a.count { it in 7..8 }, a.count { it <= 6 }, Nps.score(a)) },
        )
    }

    override suspend fun budget(month: YearMonth): List<BudgetLine> = mutex.withLock {
        budgets.map { (category, amount) ->
            val spent = spending.filter { it.category == category && YearMonth.from(it.day) == month }.sumOf { it.amountMinor }
            BudgetLine(category, amount, spent, spent > amount)
        }
    }

    override suspend fun setBudget(category: String, amountMinor: Long): List<BudgetLine> {
        mutex.withLock {
            if (category.isBlank() || amountMinor < 0) fail(422, "invalid")
            if (amountMinor == 0L) budgets.remove(category.trim()) else budgets[category.trim().take(40)] = amountMinor
        }
        return budget(YearMonth.now(clock.withZone(zone)))
    }

    // Tanda 122: points, referrals, branches and integrations (the webhooks only keep what they'd send).

    private val pointsOf = mutableMapOf<Int, Int>()
    private val pointEntries = mutableListOf<Pair<Int, PointEntry>>()
    private val places = mutableListOf<Location>()
    private val placeAt = mutableMapOf<Int, Int>()
    private val keys = mutableListOf<ApiKeyItem>()
    private val hooks = mutableListOf<WebhookItem>()
    private val hookSent = mutableListOf<Pair<Int, WebhookDelivery>>()

    private fun moreLong(key: String): Long =
        (moreValues[key] ?: MORE_SETTINGS.firstOrNull { it.key == key }?.default) as? Long ?: 0

    private fun placeOf(resourceId: Int): Location? = placeAt[resourceId]?.let { id -> places.firstOrNull { it.id == id } }

    private fun canRedeem(customerId: Int): Boolean {
        val points = pointsOf[customerId] ?: 0
        return moreLong("point_value_minor") > 0 && points > 0 && points >= maxOf(1, moreLong("points_min_redeem").toInt())
    }

    private fun addPoints(customerId: Int, change: Int, reason: String, note: String = "", by: String = "", bookingId: Int? = null) {
        if (change == 0) return
        pointsOf[customerId] = maxOf(0, (pointsOf[customerId] ?: 0) + change)
        pointEntries += customerId to PointEntry(id(), change, reason, note, by, bookingId, now())
    }

    private fun earnPoints(b: Booking) {
        if (pointEntries.any { it.second.bookingId == b.id && it.second.reason == "visit" }) return
        addPoints(b.customer.id, Points.earned(b.priceMinor, moreLong("points_per_thousand").toInt()), "visit", bookingId = b.id)
    }

    private fun undoPoints(bookingId: Int) {
        val earned = pointEntries.filter { it.second.bookingId == bookingId && it.second.change > 0 && it.second.reason != "undo" }
        earned.forEach { (customerId, entry) -> addPoints(customerId, -entry.change, "undo", bookingId = bookingId) }
    }

    private fun pointsInfo(customerId: Int): PointsInfo {
        val points = pointsOf[customerId] ?: 0
        return PointsInfo(
            points, Points.worth(points, moreLong("point_value_minor")), canRedeem(customerId),
            pointEntries.filter { it.first == customerId }.map { it.second }.sortedWith(compareByDescending<PointEntry> { it.createdAt }.thenByDescending { it.id }).take(50),
        )
    }

    private fun redeemFor(customerId: Int, wanted: Int?): Int {
        if (!canRedeem(customerId)) fail(409, "cant_redeem")
        val have = pointsOf[customerId] ?: 0
        val use = wanted ?: have
        if (use > have) fail(422, "not_enough_points")
        if (use < maxOf(1, moreLong("points_min_redeem").toInt())) fail(422, "below_min_points")
        addPoints(customerId, -use, "redeem")
        clubCredit[customerId] = (clubCredit[customerId] ?: 0) + Points.worth(use, moreLong("point_value_minor"))
        return use
    }

    private fun hookEvent(event: String?, bookingId: Int) {
        if (event == null) return
        hooks.filter { it.active && event in it.events }.forEach { hook ->
            hookSent += hook.id to WebhookDelivery(id(), event, "sha256=demo$bookingId", now())
        }
    }

    override suspend fun redeemMyPoints(token: String): MyBooking = mutex.withLock {
        val b = mine(token).booking
        redeemFor(b.customer.id, null)
        view(mine(token))
    }

    override suspend fun customerPoints(customerId: Int): PointsInfo = mutex.withLock {
        if (customers.none { it.id == customerId }) fail(404, "customer_not_found")
        pointsInfo(customerId)
    }

    override suspend fun adjustPoints(customerId: Int, change: Int, note: String): PointsInfo = mutex.withLock {
        if (customers.none { it.id == customerId }) fail(404, "customer_not_found")
        if (change == 0) fail(422, "invalid")
        addPoints(customerId, change, "adjust", note.trim().take(200), business.name)
        pointsInfo(customerId)
    }

    override suspend fun redeemPoints(customerId: Int, points: Int?): PointsInfo = mutex.withLock {
        if (customers.none { it.id == customerId }) fail(404, "customer_not_found")
        redeemFor(customerId, points)
        pointsInfo(customerId)
    }

    override suspend fun pointsReport(): PointsReport = mutex.withLock {
        val outstanding = pointsOf.values.sum()
        val entries = pointEntries.map { it.second }
        PointsReport(
            business.currency, outstanding, Points.worth(outstanding, moreLong("point_value_minor")),
            entries.filter { it.change > 0 && it.reason != "undo" }.sumOf { it.change },
            -entries.filter { it.reason == "redeem" }.sumOf { it.change },
            -entries.filter { it.reason == "expire" }.sumOf { it.change },
            pointsOf.filter { it.value > 0 }.entries.sortedByDescending { it.value }.take(10).mapNotNull { (id, points) ->
                customers.firstOrNull { it.id == id }?.let { PointsHolder(id, it.fullName, points) }
            },
        )
    }

    // The demo has no referral codes in use yet.
    override suspend fun referrers(): List<Referrer> = mutex.withLock { emptyList() }

    override suspend fun locations(): List<Location> = mutex.withLock {
        places.map { loc -> loc.copy(resources = resources.count { placeAt[it.id] == loc.id }) }
    }

    override suspend fun createLocation(input: LocationInput): Location = mutex.withLock {
        if (input.name.isBlank()) fail(422, "invalid")
        if (places.size >= 20) fail(409, "too_many_locations")
        Location(id(), input.name.trim().take(80), input.address.trim().take(200), input.phone.trim().take(40), input.note.trim().take(200), places.size)
            .also { places += it }
    }

    override suspend fun deleteLocation(id: Int) = mutex.withLock {
        if (!places.removeIf { it.id == id }) fail(404, "location_not_found")
        placeAt.entries.removeIf { it.value == id }
        Unit
    }

    override suspend fun setResourceLocation(resourceId: Int, locationId: Int?) = mutex.withLock {
        resource(resourceId)
        if (locationId == null) {
            placeAt.remove(resourceId)
        } else {
            if (places.none { it.id == locationId }) fail(404, "location_not_found")
            placeAt[resourceId] = locationId
        }
        Unit
    }

    override suspend fun apiKeys(): List<ApiKeyItem> = mutex.withLock { keys.sortedByDescending { it.createdAt } }

    override suspend fun createApiKey(name: String): ApiKeyItem = mutex.withLock {
        if (name.isBlank()) fail(422, "invalid")
        if (keys.count { it.revokedAt == null } >= 10) fail(409, "too_many_keys")
        val seed = id()
        val key = "tk_" + (1..32).joinToString("") { "abcdefghijkmnpqrstuvwxyz23456789"[(seed * 7 + it * 13) % 32].toString() }
        val item = ApiKeyItem(id(), name.trim().take(80), key.take(10), null, null, now())
        keys += item
        item.copy(key = key)
    }

    override suspend fun revokeApiKey(id: Int) = mutex.withLock {
        val index = keys.indexOfFirst { it.id == id }.takeIf { it >= 0 } ?: fail(404, "key_not_found")
        if (keys[index].revokedAt == null) keys[index] = keys[index].copy(revokedAt = now())
        Unit
    }

    override suspend fun webhooks(): List<WebhookItem> = mutex.withLock {
        hooks.map { hook -> hook.copy(deliveries = hookSent.count { it.first == hook.id }) }
    }

    override suspend fun createWebhook(url: String, events: List<String>): WebhookItem = mutex.withLock {
        if (!url.trim().startsWith("https://") || url.trim().contains(' ')) fail(422, "invalid_url")
        if (events.isEmpty() || events.any { it !in Points.WEBHOOK_EVENTS }) fail(422, "invalid")
        if (hooks.size >= 5) fail(409, "too_many_webhooks")
        WebhookItem(id(), url.trim(), events.distinct(), "whsec_demo${hooks.size + 1}", true, 0).also { hooks += it }
    }

    override suspend fun setWebhookActive(item: WebhookItem, active: Boolean): WebhookItem = mutex.withLock {
        val index = hooks.indexOfFirst { it.id == item.id }.takeIf { it >= 0 } ?: fail(404, "webhook_not_found")
        hooks[index].copy(active = active).also { hooks[index] = it }
    }

    override suspend fun deleteWebhook(id: Int) = mutex.withLock {
        if (!hooks.removeIf { it.id == id }) fail(404, "webhook_not_found")
        hookSent.removeIf { it.first == id }
        Unit
    }

    override suspend fun testWebhook(id: Int): WebhookDelivery = mutex.withLock {
        if (hooks.none { it.id == id }) fail(404, "webhook_not_found")
        WebhookDelivery(id(), "test", "sha256=demotest", now()).also { hookSent += id to it }
    }

    override suspend fun webhookDeliveries(id: Int): List<WebhookDelivery> = mutex.withLock {
        if (hooks.none { it.id == id }) fail(404, "webhook_not_found")
        hookSent.filter { it.first == id }.map { it.second }.sortedByDescending { it.createdAt }
    }

    override suspend fun embedCode(): EmbedCode = mutex.withLock {
        val url = "$WEB/embed/${business.slug}"
        val label = (moreValues["embed_label"] as? String)?.ifBlank { null } ?: "Reservar turno"
        EmbedCode(
            url,
            "<iframe src=\"$url\" width=\"100%\" height=\"720\" style=\"border:0\" loading=\"lazy\"></iframe>",
            "<a href=\"$WEB/${business.slug}\" target=\"_blank\">$label</a>",
        )
    }

    override suspend fun answersReport(): List<AnswerCount> = mutex.withLock {
        bookings.flatMap { item ->
            item.booking.answers.filter { it.answer.isNotBlank() }.map { Triple(item.booking.serviceName, it.question, it.answer.trim()) }
        }.groupingBy { it }.eachCount().map { (k, n) -> AnswerCount(k.first, k.second, k.third, n) }
            .sortedWith(compareBy({ it.serviceName }, { it.question }, { -it.count })).take(200)
    }

    // Tanda 123: automations and consultation forms (the messages stay in the outbox).

    private val rules = mutableListOf<Automation>()
    private val intake = mutableListOf<IntakeForm>()
    private val formSent = mutableListOf<FormRequest>()

    private fun firstVisit(b: Booking): Boolean = bookings.none {
        it.booking.customer.id == b.customer.id && it.booking.id != b.id && it.booking.status == BookingStatus.COMPLETED
    }

    private fun runAutomations(event: String?, b: Booking) {
        if (event == null) return
        val events = if (event == "booking.completed" && firstVisit(b)) listOf(event, "first_visit") else listOf(event)
        rules.indices.filter { i ->
            rules[i].active && rules[i].trigger in events && (rules[i].serviceId == null || rules[i].serviceId == b.serviceId)
        }.forEach { i ->
            val rule = rules[i]
            val customer = customers.firstOrNull { it.id == b.customer.id } ?: return@forEach
            if (rule.message.isNotBlank()) {
                val body = Flows.fillIn(rule.message, customer.fullName.substringBefore(' '), b.serviceName, business.name, "$WEB/${business.slug}")
                queue("notice", customer, body, now().plusSeconds(rule.delayHours * 3600L), b.id)
            }
            val tag = rule.addTag.trim()
            if (tag.isNotEmpty() && tag !in customer.tags) updateCustomer(customer.copy(tags = (customer.tags + tag).take(20)))
            if (rule.givePoints > 0) addPoints(customer.id, rule.givePoints, "adjust", rule.name, bookingId = b.id)
            rules[i] = rule.copy(runs = rule.runs + 1, lastRunAt = now())
        }
    }

    private fun formToken(): String = "f" + (id() * 7919L + 104729L).toString(36)

    private fun sendForm(form: IntakeForm, customer: Customer, bookingId: Int?): FormRequest {
        val pending = formSent.firstOrNull { it.formId == form.id && it.customerId == customer.id && it.doneAt == null }
        val request = pending ?: FormRequest(id(), form.id, form.name, customer.id, customer.fullName, bookingId, "/formulario/${formToken()}", emptyList(), "", null)
        if (pending == null) formSent += request
        queue("notice", customer, "Hola ${customer.fullName.substringBefore(' ')}, antes de tu turno en ${business.name} completá este formulario (${form.name}): $WEB${request.url}", now(), bookingId)
        return request
    }

    private fun formsFor(b: Booking) {
        val customer = customers.firstOrNull { it.id == b.customer.id } ?: return
        intake.filter { it.active && (it.serviceIds.isEmpty() || b.serviceId in it.serviceIds) }.forEach { form ->
            val last = formSent.filter { it.formId == form.id && it.customerId == customer.id }.mapNotNull { it.doneAt }.maxOrNull()
            if (last != null && (form.everyDays == 0 || java.time.Duration.between(last, now()).toDays() < form.everyDays)) return@forEach
            sendForm(form, customer, b.id)
        }
    }

    private fun pendingFor(customerId: Int): List<PendingForm> =
        formSent.filter { it.customerId == customerId && it.doneAt == null }.map { PendingForm(it.formName, it.url) }

    /** The demo's own way to fill a form, as the customer's web page would. */
    suspend fun fillDemoForm(url: String, answers: List<String>, signedName: String): FormRequest = mutex.withLock {
        val index = formSent.indexOfFirst { it.url == url }.takeIf { it >= 0 } ?: fail(404, "form_not_found")
        val sent = formSent[index]
        if (sent.doneAt != null) fail(409, "form_done")
        val form = intake.firstOrNull { it.id == sent.formId } ?: fail(404, "form_not_found")
        if (form.askName && signedName.isBlank()) fail(422, "missing_name")
        val paired = form.fields.mapIndexed { i, q ->
            val answer = answers.getOrNull(i).orEmpty().trim()
            if (q.required && answer.isEmpty()) fail(422, "missing_answer")
            if (!q.accepts(answer)) fail(422, "invalid_answer")
            Answer(q.label, answer.take(300))
        }
        sent.copy(answers = paired, signedName = signedName.trim().take(120), doneAt = now()).also { formSent[index] = it }
    }

    override suspend fun automations(): List<Automation> = mutex.withLock { rules.toList() }

    override suspend fun saveAutomation(automation: Automation): Automation = mutex.withLock {
        if (automation.name.isBlank() || automation.trigger !in Flows.TRIGGERS) fail(422, "invalid")
        if (!automation.doesSomething) fail(422, "does_nothing")
        if (automation.delayHours !in 0..720 || automation.givePoints !in 0..10_000) fail(422, "invalid")
        automation.serviceId?.let { service(it) }
        if (automation.id == 0) {
            if (rules.size >= 20) fail(409, "too_many_automations")
            automation.copy(id = id(), name = automation.name.trim().take(80), runs = 0, lastRunAt = null).also { rules += it }
        } else {
            val index = rules.indexOfFirst { it.id == automation.id }.takeIf { it >= 0 } ?: fail(404, "automation_not_found")
            automation.copy(runs = rules[index].runs, lastRunAt = rules[index].lastRunAt).also { rules[index] = it }
        }
    }

    override suspend fun deleteAutomation(id: Int) = mutex.withLock {
        if (!rules.removeIf { it.id == id }) fail(404, "automation_not_found")
        Unit
    }

    private fun counted(form: IntakeForm) = form.copy(
        sent = formSent.count { it.formId == form.id },
        filled = formSent.count { it.formId == form.id && it.doneAt != null },
    )

    override suspend fun intakeForms(): List<IntakeForm> = mutex.withLock { intake.map(::counted) }

    override suspend fun saveIntakeForm(form: IntakeForm): IntakeForm = mutex.withLock {
        if (form.name.isBlank() || form.fields.isEmpty() || form.fields.size > 30 || form.fields.any { it.label.isBlank() }) fail(422, "invalid")
        if (form.fields.any { it.kind == "choice" && it.options.size < 2 }) fail(422, "invalid_options")
        form.serviceIds.forEach { service(it) }
        if (form.id == 0) {
            if (intake.size >= 20) fail(409, "too_many_forms")
            counted(form.copy(id = id(), name = form.name.trim().take(80)).also { intake += it })
        } else {
            val index = intake.indexOfFirst { it.id == form.id }.takeIf { it >= 0 } ?: fail(404, "form_not_found")
            intake[index] = form
            counted(form)
        }
    }

    override suspend fun deleteIntakeForm(id: Int) = mutex.withLock {
        if (!intake.removeIf { it.id == id }) fail(404, "form_not_found")
        formSent.removeIf { it.formId == id }
        Unit
    }

    override suspend fun sendIntakeForm(formId: Int, customerId: Int): FormRequest = mutex.withLock {
        val form = intake.firstOrNull { it.id == formId } ?: fail(404, "form_not_found")
        val customer = customers.firstOrNull { it.id == customerId } ?: fail(404, "customer_not_found")
        sendForm(form, customer, null)
    }

    override suspend fun formRequests(customerId: Int?, formId: Int?): List<FormRequest> = mutex.withLock {
        formSent.filter { (customerId == null || it.customerId == customerId) && (formId == null || it.formId == formId) }.sortedByDescending { it.id }
    }

    private var finderSteps = listOf<FinderStep>()

    override suspend fun finder(): List<FinderStep> = mutex.withLock { finderSteps }

    override suspend fun saveFinder(steps: List<FinderStep>): List<FinderStep> = mutex.withLock {
        Finder.problem(steps)?.let { fail(422, it) }
        steps.flatMap { it.answers }.flatMap { it.serviceIds }.distinct().forEach { service(it) }
        finderSteps = steps.map { step -> step.copy(question = step.question.trim().take(120), answers = step.answers.map { it.copy(label = it.label.trim().take(60)) }) }
        finderSteps
    }

    // Tanda 125: combos and raises scheduled for a day.

    private val schedules = mutableListOf<PriceSchedule>()
    private val wasPrices = mutableMapOf<Int, Long>()

    override suspend fun schedulePrices(percent: Double, category: String, roundTo: Int, includeProfessionals: Boolean, applyOn: LocalDate): PriceSchedule = mutex.withLock {
        if (percent < -90 || percent > 500 || percent == 0.0) fail(422, "invalid")
        if (!applyOn.isAfter(LocalDate.now(clock.withZone(zone)))) fail(422, "past_date")
        if (schedules.count { it.appliedAt == null } >= 12) fail(409, "too_many_schedules")
        PriceSchedule(id(), percent, category.trim(), roundTo, includeProfessionals, applyOn, null).also { schedules += it }
    }

    override suspend fun priceSchedules(): List<PriceSchedule> = mutex.withLock { schedules.sortedByDescending { it.applyOn } }

    override suspend fun deletePriceSchedule(id: Int) = mutex.withLock {
        val found = schedules.firstOrNull { it.id == id } ?: fail(404, "schedule_not_found")
        if (found.appliedAt != null) fail(409, "already_applied")
        schedules.remove(found)
        Unit
    }

    override suspend fun makeCombo(name: String, serviceIds: List<Int>, discountPercent: Int): Service = mutex.withLock {
        if (serviceIds.size !in 2..5 || discountPercent !in 0..50) fail(422, "invalid")
        if (serviceIds.distinct().size != serviceIds.size) fail(422, "same_service")
        val parts = serviceIds.map { service(it) }
        val common = Combos.commonResources(parts.map { it.resourceIds })
        if (common.isEmpty()) fail(422, "no_common_resource")
        val total = parts.sumOf { it.priceMinor }
        val price = Combos.price(parts.map { it.priceMinor }, discountPercent)
        val first = parts.first()
        Service(
            id(), name.trim().ifBlank { parts.joinToString(" + ") { it.name } }.take(80), "Incluye: ${parts.joinToString(" + ") { it.name }}.",
            (parts.sumOf { it.durationMinutes } + parts.dropLast(1).sumOf { it.bufferMinutes }).coerceAtMost(1440), price,
            first.depositKind, first.depositValue, true, common, parts.last().bufferMinutes, category = first.category,
        ).also { services += it; if (price < total) wasPrices[it.id] = total }
    }


    // Tanda 128: running late today.
    private var delayMinutes = 0
    private var delayOn: LocalDate? = null

    private fun delayNow(): Int = if (delayOn == localDay(now())) delayMinutes else 0

    private fun delayFor(b: Booking): Int {
        val at = now()
        val minutes = delayNow()
        if (minutes == 0 || localDay(b.startsAt) != localDay(at) || !b.endsAt.isAfter(at) || !b.status.active) return 0
        return minutes
    }

    override suspend fun delayToday(): Int = mutex.withLock { delayNow() }

    override suspend fun setDelayToday(minutes: Int, tell: Boolean): Int = mutex.withLock {
        if (minutes !in 0..240) fail(422, "invalid")
        val at = now()
        delayMinutes = minutes
        delayOn = if (minutes > 0) localDay(at) else null
        if (!tell || minutes == 0) return@withLock 0
        val end = localDay(at).plusDays(1).atStartOfDay(zone).toInstant()
        bookings.map { current(it.booking) }
            .filter { it.status == BookingStatus.CONFIRMED && it.startsAt.isAfter(at) && it.startsAt.isBefore(end) }
            .distinctBy { it.customer.id }
            .size
    }
}

/** A JSON string literal, escaped by hand. */
private fun jsonText(value: String): String = buildString {
    append('"')
    for (c in value) {
        when {
            c == '"' -> append("\\\"")
            c == '\\' -> append("\\\\")
            c == '\n' -> append("\\n")
            c == '\r' -> append("\\r")
            c == '\t' -> append("\\t")
            c < ' ' -> append("\\u%04x".format(c.code))
            else -> append(c)
        }
    }
    append('"')
}
