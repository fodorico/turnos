package com.fodorico.turnos.data.remote

import com.fodorico.turnos.domain.Block
import com.fodorico.turnos.domain.Booking
import com.fodorico.turnos.domain.BookingStatus
import com.fodorico.turnos.domain.Business
import com.fodorico.turnos.domain.BusinessSettings
import com.fodorico.turnos.domain.CancelledBy
import com.fodorico.turnos.domain.Answer
import com.fodorico.turnos.domain.Customer
import com.fodorico.turnos.domain.CustomerCard
import com.fodorico.turnos.domain.CustomerInput
import com.fodorico.turnos.domain.CustomerUpdate
import com.fodorico.turnos.domain.Message
import com.fodorico.turnos.domain.MessageStatus
import com.fodorico.turnos.domain.Question
import com.fodorico.turnos.domain.WaitlistEntry
import com.fodorico.turnos.domain.DepositKind
import com.fodorico.turnos.domain.HoursRange
import com.fodorico.turnos.domain.MockPayment
import com.fodorico.turnos.domain.MyBooking
import com.fodorico.turnos.domain.Profile
import com.fodorico.turnos.domain.PublicBusiness
import com.fodorico.turnos.domain.PublicResource
import com.fodorico.turnos.domain.PublicService
import com.fodorico.turnos.domain.Resource
import com.fodorico.turnos.domain.Service
import com.fodorico.turnos.domain.ServiceInput
import com.fodorico.turnos.domain.Slot
import org.json.JSONArray
import org.json.JSONObject
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.OffsetDateTime
import java.time.ZoneId

/** The server's JSON, to and from the app's types. */
object TurnosJson {
    private fun JSONObject.instant(key: String): Instant = OffsetDateTime.parse(getString(key)).toInstant()

    private fun JSONObject.instantOrNull(key: String): Instant? =
        if (isNull(key) || !has(key)) null else instant(key)

    private fun JSONObject.stringOrNull(key: String): String? =
        if (isNull(key) || !has(key)) null else getString(key)

    private inline fun <T> JSONArray.map(read: (JSONObject) -> T): List<T> = (0 until length()).map { read(getJSONObject(it)) }

    private fun JSONArray.ints(): List<Int> = (0 until length()).map { getInt(it) }

    private fun JSONArray.strings(): List<String> = (0 until length()).map { getString(it) }

    fun questions(json: JSONArray?): List<Question> =
        json?.map { Question(it.getString("label"), it.optBoolean("required")) }.orEmpty()

    fun questionsJson(questions: List<Question>): JSONArray =
        JSONArray(questions.map { JSONObject().put("label", it.label).put("required", it.required) })

    fun profile(json: JSONObject) = Profile(
        description = json.optString("description"),
        address = json.optString("address"),
        phone = json.optString("phone"),
        whatsapp = json.optString("whatsapp"),
        instagram = json.optString("instagram"),
    )

    fun settingsJson(settings: BusinessSettings): JSONObject = JSONObject()
        .put("name", settings.name)
        .put("description", settings.profile.description)
        .put("address", settings.profile.address)
        .put("phone", settings.profile.phone)
        .put("whatsapp", settings.profile.whatsapp)
        .put("instagram", settings.profile.instagram)
        .put("requires_approval", settings.requiresApproval)
        .put("slot_step_minutes", settings.slotStepMinutes)
        .put("min_notice_minutes", settings.minNoticeMinutes)
        .put("max_days_ahead", settings.maxDaysAhead)
        .put("deposit_hold_minutes", settings.depositHoldMinutes)
        .put("cancel_until_hours", settings.cancelUntilHours)
        .put("reminder_hours", settings.reminderHours)

    fun block(json: JSONObject) = Block(json.getInt("id"), json.instant("starts_at"), json.instant("ends_at"), json.optString("reason"))

    fun blockJson(startsAt: Instant, endsAt: Instant, reason: String): JSONObject =
        JSONObject().put("starts_at", startsAt.toString()).put("ends_at", endsAt.toString()).put("reason", reason)

    fun blocks(json: JSONArray): List<Block> = json.map(::block)

    fun business(json: JSONObject) = Business(
        id = json.getInt("id"),
        name = json.getString("name"),
        slug = json.getString("slug"),
        timezone = ZoneId.of(json.getString("timezone")),
        currency = json.getString("currency"),
        slotStepMinutes = json.getInt("slot_step_minutes"),
        minNoticeMinutes = json.getInt("min_notice_minutes"),
        maxDaysAhead = json.getInt("max_days_ahead"),
        depositHoldMinutes = json.getInt("deposit_hold_minutes"),
        cancelUntilHours = json.getInt("cancel_until_hours"),
        profile = profile(json),
        requiresApproval = json.optBoolean("requires_approval"),
        reminderHours = json.optInt("reminder_hours", 24),
    )

    fun hours(json: JSONObject) = HoursRange(
        weekday = json.getInt("weekday"),
        starts = LocalTime.parse(json.getString("starts")),
        ends = LocalTime.parse(json.getString("ends")),
    )

    fun hoursJson(hours: List<HoursRange>): JSONObject = JSONObject().put(
        "hours",
        JSONArray(
            hours.map {
                JSONObject().put("weekday", it.weekday).put("starts", it.starts.toString()).put("ends", it.ends.toString())
            },
        ),
    )

    fun resource(json: JSONObject) = Resource(
        id = json.getInt("id"),
        name = json.getString("name"),
        kind = json.getString("kind"),
        active = json.getBoolean("is_active"),
        hours = json.optJSONArray("hours")?.map(::hours).orEmpty(),
    )

    fun service(json: JSONObject) = Service(
        id = json.getInt("id"),
        name = json.getString("name"),
        description = json.getString("description"),
        durationMinutes = json.getInt("duration_minutes"),
        priceMinor = json.getLong("price_minor"),
        depositKind = DepositKind.from(json.getString("deposit_kind")),
        depositValue = json.getLong("deposit_value"),
        active = json.getBoolean("is_active"),
        resourceIds = json.getJSONArray("resource_ids").ints(),
        bufferMinutes = json.optInt("buffer_minutes"),
        questions = questions(json.optJSONArray("questions")),
    )

    fun serviceJson(input: ServiceInput): JSONObject = JSONObject()
        .put("name", input.name)
        .put("description", input.description)
        .put("duration_minutes", input.durationMinutes)
        .put("buffer_minutes", input.bufferMinutes)
        .put("price_minor", input.priceMinor)
        .put("deposit_kind", input.depositKind.api)
        .put("deposit_value", if (input.depositKind == DepositKind.NONE) 0 else input.depositValue)
        .put("resource_ids", JSONArray(input.resourceIds))
        .put("questions", questionsJson(input.questions))

    fun customerJson(customer: CustomerInput): JSONObject = JSONObject()
        .put("full_name", customer.fullName)
        .put("phone", customer.phone)
        .apply { customer.email?.takeIf { it.isNotBlank() }?.let { put("email", it) } }

    fun booking(json: JSONObject): Booking {
        val customer = json.getJSONObject("customer")
        return Booking(
            id = json.getInt("id"),
            status = BookingStatus.from(json.getString("status")),
            serviceId = json.getJSONObject("service").getInt("id"),
            serviceName = json.getJSONObject("service").getString("name"),
            resourceId = json.getJSONObject("resource").getInt("id"),
            resourceName = json.getJSONObject("resource").getString("name"),
            customer = Customer(
                id = customer.getInt("id"),
                fullName = customer.getString("full_name"),
                phone = customer.getString("phone"),
                email = customer.stringOrNull("email"),
                tags = customer.optJSONArray("tags")?.strings().orEmpty(),
                trusted = customer.optBoolean("trusted"),
            ),
            startsAt = json.instant("starts_at"),
            endsAt = json.instant("ends_at"),
            priceMinor = json.getLong("price_minor"),
            depositMinor = json.getLong("deposit_minor"),
            currency = json.getString("currency"),
            depositPaid = json.getBoolean("deposit_paid"),
            refundDue = json.getBoolean("refund_due"),
            holdExpiresAt = json.instantOrNull("hold_expires_at"),
            note = json.optString("note"),
            cancelledBy = CancelledBy.from(json.stringOrNull("cancelled_by")),
            online = json.getString("source") == "online",
            answers = json.optJSONArray("answers")?.map { Answer(it.getString("question"), it.getString("answer")) }.orEmpty(),
            attendanceConfirmedAt = json.instantOrNull("attendance_confirmed_at"),
        )
    }

    fun customerCard(json: JSONObject) = CustomerCard(
        id = json.getInt("id"),
        fullName = json.getString("full_name"),
        phone = json.getString("phone"),
        email = json.stringOrNull("email"),
        notes = json.optString("notes"),
        tags = json.getJSONArray("tags").strings(),
        blocked = json.getBoolean("blocked"),
        trusted = json.getBoolean("trusted"),
        bookings = json.getInt("bookings"),
        completed = json.getInt("completed"),
        noShows = json.getInt("no_shows"),
        cancelled = json.getInt("cancelled"),
        spentMinor = json.getLong("spent_minor"),
        lastVisit = json.instantOrNull("last_visit"),
        history = json.optJSONArray("history")?.map(::booking).orEmpty(),
    )

    fun customerUpdateJson(update: CustomerUpdate): JSONObject = JSONObject().apply {
        update.notes?.let { put("notes", it) }
        update.tags?.let { put("tags", JSONArray(it)) }
        update.blocked?.let { put("blocked", it) }
        update.trusted?.let { put("trusted", it) }
    }

    fun publicBusiness(json: JSONObject) = PublicBusiness(
        name = json.getString("name"),
        slug = json.getString("slug"),
        timezone = ZoneId.of(json.getString("timezone")),
        currency = json.getString("currency"),
        maxDaysAhead = json.getInt("max_days_ahead"),
        cancelUntilHours = json.getInt("cancel_until_hours"),
        profile = profile(json),
        requiresApproval = json.optBoolean("requires_approval"),
        services = json.getJSONArray("services").map { service ->
            PublicService(
                id = service.getInt("id"),
                name = service.getString("name"),
                description = service.getString("description"),
                durationMinutes = service.getInt("duration_minutes"),
                bufferMinutes = service.optInt("buffer_minutes"),
                priceMinor = service.getLong("price_minor"),
                depositMinor = service.getLong("deposit_minor"),
                resources = service.getJSONArray("resources").map {
                    PublicResource(it.getInt("id"), it.getString("name"), it.getString("kind"))
                },
                questions = questions(service.optJSONArray("questions")),
            )
        },
    )

    fun slots(json: JSONObject): List<Slot> = json.getJSONArray("slots").map {
        Slot(it.instant("starts_at"), it.instant("ends_at"), it.getJSONArray("resource_ids").ints())
    }

    fun myBooking(json: JSONObject) = MyBooking(
        businessName = json.getString("business_name"),
        businessSlug = json.getString("business_slug"),
        serviceId = json.getInt("service_id"),
        serviceName = json.getString("service_name"),
        resourceId = json.getInt("resource_id"),
        resourceName = json.getString("resource_name"),
        customerName = json.getString("customer_name"),
        status = BookingStatus.from(json.getString("status")),
        startsAt = json.instant("starts_at"),
        endsAt = json.instant("ends_at"),
        priceMinor = json.getLong("price_minor"),
        depositMinor = json.getLong("deposit_minor"),
        currency = json.getString("currency"),
        depositPaid = json.getBoolean("deposit_paid"),
        refundDue = json.getBoolean("refund_due"),
        holdExpiresAt = json.instantOrNull("hold_expires_at"),
        checkoutUrl = json.stringOrNull("checkout_url"),
        canChange = json.getBoolean("can_change"),
        changeUntil = json.instant("change_until"),
        attendanceConfirmedAt = json.instantOrNull("attendance_confirmed_at"),
    )

    fun messages(json: JSONArray): List<Message> = json.map {
        Message(
            id = it.getInt("id"),
            kind = it.getString("kind"),
            to = it.getString("to"),
            customerName = it.getString("customer_name"),
            bookingId = if (it.isNull("booking_id")) null else it.getInt("booking_id"),
            body = it.getString("body"),
            sendAt = it.instant("send_at"),
            status = MessageStatus.from(it.getString("status")),
        )
    }

    fun waitlist(json: JSONArray): List<WaitlistEntry> = json.map {
        WaitlistEntry(
            id = it.getInt("id"),
            serviceId = it.getInt("service_id"),
            serviceName = it.getString("service_name"),
            day = LocalDate.parse(it.getString("day")),
            customerName = it.getString("customer_name"),
            customerPhone = it.getString("customer_phone"),
            notifiedAt = it.instantOrNull("notified_at"),
        )
    }

    fun mockPayment(json: JSONObject) = MockPayment(
        reference = json.getString("reference"),
        businessName = json.getString("business_name"),
        serviceName = json.getString("service_name"),
        amountMinor = json.getLong("amount_minor"),
        currency = json.getString("currency"),
        status = json.getString("status"),
    )
}
