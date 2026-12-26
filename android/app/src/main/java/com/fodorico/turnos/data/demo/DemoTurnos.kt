package com.fodorico.turnos.data.demo

import com.fodorico.turnos.data.Booker
import com.fodorico.turnos.data.Panel
import com.fodorico.turnos.data.TurnosException
import com.fodorico.turnos.domain.Availability
import com.fodorico.turnos.domain.Booking
import com.fodorico.turnos.domain.BookingStatus
import com.fodorico.turnos.domain.Business
import com.fodorico.turnos.domain.CancelledBy
import com.fodorico.turnos.domain.Customer
import com.fodorico.turnos.domain.CustomerInput
import com.fodorico.turnos.domain.DepositKind
import com.fodorico.turnos.domain.HoursRange
import com.fodorico.turnos.domain.MockPayment
import com.fodorico.turnos.domain.MyBooking
import com.fodorico.turnos.domain.NewBooking
import com.fodorico.turnos.domain.PublicBusiness
import com.fodorico.turnos.domain.PublicResource
import com.fodorico.turnos.domain.PublicService
import com.fodorico.turnos.domain.Resource
import com.fodorico.turnos.domain.Service
import com.fodorico.turnos.domain.ServiceInput
import com.fodorico.turnos.domain.Slot
import com.fodorico.turnos.domain.Transitions
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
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
    )
    private val resources = mutableListOf<Resource>()
    private val services = mutableListOf<Service>()
    private val customers = mutableListOf<Customer>()
    private val bookings = mutableListOf<DemoBooking>()
    private val payments = mutableListOf<DemoPayment>()
    private var nextId = 1

    private data class DemoBooking(val booking: Booking, val token: String)

    private data class DemoPayment(val reference: String, val bookingId: Int, val amountMinor: Long, var status: String)

    init {
        val week = (0..5).flatMap { day ->
            listOf(HoursRange(day, LocalTime.of(9, 0), LocalTime.of(13, 0)), HoursRange(day, LocalTime.of(15, 0), LocalTime.of(19, 0)))
        }
        resources += Resource(id(), "Rosa", "Peluquera", hours = week)
        resources += Resource(id(), "Julián", "Barbero", hours = week)
        val all = resources.map { it.id }
        services += Service(id(), "Corte", "Lavado, corte y peinado", 30, 1_200_000, DepositKind.PERCENT, 30, true, all)
        services += Service(id(), "Color", "Tintura completa", 90, 3_500_000, DepositKind.FIXED, 1_000_000, true, listOf(all[0]))
        services += Service(id(), "Barba", "Perfilado y toalla caliente", 20, 600_000, DepositKind.NONE, 0, true, listOf(all[1]))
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
            val customer = Customer(id(), name, phone, null).also { customers += it }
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
                item.copy(booking = b.copy(status = BookingStatus.EXPIRED))
            } else {
                item
            }
        }
    }

    private fun holdsTime(b: Booking, now: Instant): Boolean =
        b.status == BookingStatus.CONFIRMED ||
            (b.status == BookingStatus.PENDING_DEPOSIT && b.holdExpiresAt?.isAfter(now) == true)

    private fun clashes(resourceId: Int, start: Instant, end: Instant, except: Int?): Boolean = bookings.any {
        val b = it.booking
        b.id != except && b.resourceId == resourceId && holdsTime(b, now()) && start < b.endsAt && b.startsAt < end
    }

    private fun service(id: Int): Service = services.firstOrNull { it.id == id } ?: fail(404, "service_not_found")

    private fun resource(id: Int): Resource = resources.firstOrNull { it.id == id } ?: fail(404, "resource_not_found")

    private fun slotsFor(service: Service, day: LocalDate, resourceId: Int?, except: Int? = null): List<Slot> {
        val ids = service.resourceIds.filter { id -> resources.first { it.id == id }.active }
        if (resourceId != null && resourceId !in ids) fail(404, "resource_not_found")
        val candidates = if (resourceId != null) listOf(resourceId) else ids
        val dayStart = day.atStartOfDay(zone).toInstant()
        val dayEnd = day.plusDays(1).atStartOfDay(zone).toInstant()
        val duration = Duration.ofMinutes(service.durationMinutes.toLong())
        val window = Availability.window(business, now())
        val byStart = sortedMapOf<Instant, MutableList<Int>>()
        for (id in candidates) {
            val busy = bookings.map { it.booking }
                .filter { it.id != except && it.resourceId == id && holdsTime(it, now()) && it.startsAt < dayEnd && it.endsAt > dayStart }
                .map { it.startsAt to it.endsAt }
            val hours = resource(id).hours.filter { it.weekday == Availability.weekday(day) }
            Availability.freeStarts(day, zone, hours, busy, duration, Duration.ofMinutes(business.slotStepMinutes.toLong()), window)
                .forEach { byStart.getOrPut(it) { mutableListOf() } += id }
        }
        return byStart.map { (start, ids) -> Slot(start, start.plus(duration), ids) }
    }

    private fun customerFor(input: CustomerInput): Customer {
        val phone = input.phone.filter { it.isDigit() || it == '+' }
        if (phone.count { it.isDigit() } < 6) fail(422, "invalid_phone")
        val existing = customers.indexOfFirst { it.phone == phone }
        val customer = Customer(if (existing >= 0) customers[existing].id else id(), input.fullName.trim(), phone, input.email?.ifBlank { null })
        if (existing >= 0) customers[existing] = customer else customers += customer
        return customer
    }

    private fun mine(token: String): DemoBooking = bookings.firstOrNull { it.token == token } ?: fail(404, "booking_not_found")

    private fun canChange(b: Booking): Boolean =
        b.status.active && !now().isAfter(b.startsAt.minus(Duration.ofHours(business.cancelUntilHours.toLong())))

    private fun view(item: DemoBooking): MyBooking {
        val b = item.booking
        val checkout = if (b.status == BookingStatus.PENDING_DEPOSIT && !b.depositPaid) {
            payments.lastOrNull { it.bookingId == b.id && it.status == "pending" }?.let { "demo://pagar/${it.reference}" }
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
            changeUntil = b.startsAt.minus(Duration.ofHours(business.cancelUntilHours.toLong())),
        )
    }

    private fun replace(updated: Booking): Booking {
        val index = bookings.indexOfFirst { it.booking.id == updated.id }
        bookings[index] = bookings[index].copy(booking = updated)
        return updated
    }

    private fun newPayment(b: Booking) {
        payments += DemoPayment(UUID.randomUUID().toString().replace("-", ""), b.id, b.depositMinor, "pending")
    }

    // Panel

    override suspend fun business(): Business = mutex.withLock { business }

    override suspend fun bookings(day: LocalDate): List<Booking> = mutex.withLock {
        expireHolds()
        val from = day.atStartOfDay(zone).toInstant()
        val to = day.plusDays(1).atStartOfDay(zone).toInstant()
        bookings.map { it.booking }.filter { !it.startsAt.isBefore(from) && it.startsAt.isBefore(to) }
            .sortedWith(compareBy({ it.startsAt }, { it.id }))
    }

    override suspend fun setStatus(id: Int, status: BookingStatus, depositPaid: Boolean?, refundDue: Boolean?): Booking = mutex.withLock {
        expireHolds()
        var b = bookings.firstOrNull { it.booking.id == id }?.booking ?: fail(404, "booking_not_found")
        if (status != b.status) {
            if (!Transitions.can(b.status, status)) fail(409, "invalid_transition")
            val paid = b.depositPaid || depositPaid == true
            b = b.copy(
                status = status,
                cancelledBy = if (status == BookingStatus.CANCELLED) CancelledBy.BUSINESS else b.cancelledBy,
                refundDue = if (status == BookingStatus.CANCELLED) paid else b.refundDue,
                holdExpiresAt = null,
            )
        }
        depositPaid?.let { b = b.copy(depositPaid = it) }
        refundDue?.let { b = b.copy(refundDue = it) }
        replace(b)
    }

    override suspend fun book(serviceId: Int, resourceId: Int, startsAt: Instant, customer: CustomerInput, note: String): Booking = mutex.withLock {
        expireHolds()
        val service = service(serviceId)
        if (resourceId !in service.resourceIds) fail(404, "resource_not_found")
        val resource = resource(resourceId)
        val end = startsAt.plus(Duration.ofMinutes(service.durationMinutes.toLong()))
        if (clashes(resourceId, startsAt, end, null)) fail(409, "slot_taken")
        val b = Booking(
            id = id(),
            status = BookingStatus.CONFIRMED,
            serviceId = service.id,
            serviceName = service.name,
            resourceId = resource.id,
            resourceName = resource.name,
            customer = customerFor(customer),
            startsAt = startsAt,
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
        )
        bookings += DemoBooking(b, UUID.randomUUID().toString())
        b
    }

    override suspend fun move(id: Int, startsAt: Instant, resourceId: Int?): Booking = mutex.withLock {
        expireHolds()
        val b = bookings.firstOrNull { it.booking.id == id }?.booking ?: fail(404, "booking_not_found")
        if (!b.status.active) fail(409, "not_active")
        val target = resource(resourceId ?: b.resourceId)
        if (target.id !in service(b.serviceId).resourceIds) fail(404, "resource_not_found")
        val end = startsAt.plus(Duration.between(b.startsAt, b.endsAt))
        if (clashes(target.id, startsAt, end, b.id)) fail(409, "slot_taken")
        replace(b.copy(resourceId = target.id, resourceName = target.name, startsAt = startsAt, endsAt = end))
    }

    override suspend fun services(): List<Service> = mutex.withLock { services.toList() }

    override suspend fun createService(input: ServiceInput): Service = mutex.withLock {
        input.resourceIds.forEach { resource(it) }
        Service(id(), input.name, input.description, input.durationMinutes, input.priceMinor, input.depositKind, input.depositValue, true, input.resourceIds)
            .also { services += it }
    }

    override suspend fun updateService(id: Int, input: ServiceInput): Service = mutex.withLock {
        val index = services.indexOfFirst { it.id == id }.takeIf { it >= 0 } ?: fail(404, "service_not_found")
        input.resourceIds.forEach { resource(it) }
        Service(id, input.name, input.description, input.durationMinutes, input.priceMinor, input.depositKind, input.depositValue, input.active, input.resourceIds)
            .also { services[index] = it }
    }

    override suspend fun resources(): List<Resource> = mutex.withLock { resources.toList() }

    override suspend fun createResource(name: String, kind: String): Resource = mutex.withLock {
        Resource(id(), name, kind).also { resources += it }
    }

    override suspend fun setResourceActive(id: Int, active: Boolean): Resource = mutex.withLock {
        val index = resources.indexOfFirst { it.id == id }.takeIf { it >= 0 } ?: fail(404, "resource_not_found")
        resources[index].copy(active = active).also { resources[index] = it }
    }

    override suspend fun replaceHours(id: Int, hours: List<HoursRange>): Resource = mutex.withLock {
        val index = resources.indexOfFirst { it.id == id }.takeIf { it >= 0 } ?: fail(404, "resource_not_found")
        resources[index].copy(hours = hours.sortedWith(compareBy({ it.weekday }, { it.starts }))).also { resources[index] = it }
    }

    // Booker

    override suspend fun business(slug: String): PublicBusiness = mutex.withLock {
        if (slug != business.slug) fail(404, "business_not_found")
        PublicBusiness(
            name = business.name,
            slug = business.slug,
            timezone = zone,
            currency = business.currency,
            maxDaysAhead = business.maxDaysAhead,
            cancelUntilHours = business.cancelUntilHours,
            services = services.filter { it.active }.map { service ->
                PublicService(
                    id = service.id,
                    name = service.name,
                    description = service.description,
                    durationMinutes = service.durationMinutes,
                    priceMinor = service.priceMinor,
                    depositMinor = service.depositMinor,
                    resources = service.resourceIds.map(::resource).filter { it.active }.map { PublicResource(it.id, it.name, it.kind) },
                )
            },
        )
    }

    override suspend fun availability(slug: String, serviceId: Int, day: LocalDate, resourceId: Int?): List<Slot> = mutex.withLock {
        if (slug != business.slug) fail(404, "business_not_found")
        expireHolds()
        slotsFor(service(serviceId).takeIf { it.active } ?: fail(404, "service_not_found"), day, resourceId)
    }

    override suspend fun book(
        slug: String,
        serviceId: Int,
        resourceId: Int?,
        startsAt: Instant,
        customer: CustomerInput,
        note: String,
    ): NewBooking = mutex.withLock {
        if (slug != business.slug) fail(404, "business_not_found")
        expireHolds()
        val service = service(serviceId).takeIf { it.active } ?: fail(404, "service_not_found")
        val day = startsAt.atZone(zone).toLocalDate()
        val slot = slotsFor(service, day, resourceId).firstOrNull { it.startsAt == startsAt } ?: fail(422, "slot_unavailable")
        val resource = resource(slot.resourceIds.first())
        val deposit = service.depositMinor
        val now = now()
        val b = Booking(
            id = id(),
            status = if (deposit > 0) BookingStatus.PENDING_DEPOSIT else BookingStatus.CONFIRMED,
            serviceId = service.id,
            serviceName = service.name,
            resourceId = resource.id,
            resourceName = resource.name,
            customer = customerFor(customer),
            startsAt = startsAt,
            endsAt = slot.endsAt,
            priceMinor = service.priceMinor,
            depositMinor = deposit,
            currency = business.currency,
            depositPaid = false,
            refundDue = false,
            holdExpiresAt = if (deposit > 0) now.plus(Duration.ofMinutes(business.depositHoldMinutes.toLong())) else null,
            note = note,
            cancelledBy = null,
            online = true,
        )
        val item = DemoBooking(b, UUID.randomUUID().toString().replace("-", ""))
        bookings += item
        if (deposit > 0) newPayment(b)
        NewBooking(item.token, view(item))
    }

    override suspend fun myBooking(token: String): MyBooking = mutex.withLock {
        expireHolds()
        view(mine(token))
    }

    override suspend fun cancel(token: String): MyBooking = mutex.withLock {
        expireHolds()
        val item = mine(token)
        val b = item.booking
        if (!b.status.active) fail(409, "not_active")
        if (!canChange(b)) fail(409, "too_late")
        replace(b.copy(status = BookingStatus.CANCELLED, cancelledBy = CancelledBy.CUSTOMER, holdExpiresAt = null, refundDue = b.depositPaid))
        view(mine(token))
    }

    override suspend fun move(token: String, startsAt: Instant, resourceId: Int?): MyBooking = mutex.withLock {
        expireHolds()
        val b = mine(token).booking
        if (!b.status.active) fail(409, "not_active")
        if (!canChange(b)) fail(409, "too_late")
        val service = service(b.serviceId)
        val slot = slotsFor(service, startsAt.atZone(zone).toLocalDate(), resourceId, except = b.id)
            .firstOrNull { it.startsAt == startsAt } ?: fail(422, "slot_unavailable")
        val resource = resource(slot.resourceIds.first())
        replace(b.copy(resourceId = resource.id, resourceName = resource.name, startsAt = startsAt, endsAt = slot.endsAt))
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
        return MockPayment(payment.reference, business.name, b.serviceName, payment.amountMinor, business.currency, payment.status)
    }

    override suspend fun mockPayment(reference: String): MockPayment = mutex.withLock {
        mockView(payments.firstOrNull { it.reference == reference } ?: fail(404, "payment_not_found"))
    }

    override suspend fun completeMockPayment(reference: String, approved: Boolean): MockPayment = mutex.withLock {
        val payment = payments.firstOrNull { it.reference == reference } ?: fail(404, "payment_not_found")
        if (payment.status != "pending") return@withLock mockView(payment)
        payment.status = if (approved) "approved" else "rejected"
        if (approved) {
            val b = bookings.first { it.booking.id == payment.bookingId }.booking.copy(depositPaid = true)
            when {
                b.status == BookingStatus.CANCELLED -> replace(b.copy(refundDue = true))
                b.status == BookingStatus.PENDING_DEPOSIT || b.status == BookingStatus.EXPIRED ->
                    if (clashes(b.resourceId, b.startsAt, b.endsAt, b.id)) {
                        replace(b.copy(status = BookingStatus.EXPIRED, refundDue = true))
                    } else {
                        replace(b.copy(status = BookingStatus.CONFIRMED, holdExpiresAt = null))
                    }
                else -> replace(b)
            }
        }
        mockView(payment)
    }

    companion object {
        /** The demo business's page; the customer side opens it by default. */
        const val SLUG = "demo"
    }
}
