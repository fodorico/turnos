package com.fodorico.turnos.data.remote

import com.fodorico.turnos.domain.PendingForm
import com.fodorico.turnos.domain.FinderStep
import com.fodorico.turnos.domain.FinderAnswer
import com.fodorico.turnos.domain.VisitPhoto
import com.fodorico.turnos.domain.Promo
import com.fodorico.turnos.domain.MembershipPlanItem
import com.fodorico.turnos.domain.PopularHour
import com.fodorico.turnos.domain.QueueEntryItem
import com.fodorico.turnos.domain.ClubFlags
import com.fodorico.turnos.domain.PublicPackage
import com.fodorico.turnos.domain.FaqItem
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
import com.fodorico.turnos.domain.PriceRuleInput
import com.fodorico.turnos.domain.PriceRule
import com.fodorico.turnos.domain.Extra
import com.fodorico.turnos.domain.BookedExtra
import com.fodorico.turnos.domain.Block
import com.fodorico.turnos.domain.BookingCodes
import com.fodorico.turnos.domain.Campaign
import com.fodorico.turnos.domain.Coupon
import com.fodorico.turnos.domain.CouponInput
import com.fodorico.turnos.domain.CouponKind
import com.fodorico.turnos.domain.GiftCard
import com.fodorico.turnos.domain.OwnedPackage
import com.fodorico.turnos.domain.PackageInput
import com.fodorico.turnos.domain.Quote
import com.fodorico.turnos.domain.SalesPackage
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
import com.fodorico.turnos.domain.PublicReview
import com.fodorico.turnos.domain.Question
import com.fodorico.turnos.domain.ReasonCount
import com.fodorico.turnos.domain.Report
import com.fodorico.turnos.domain.BusyHour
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
import com.fodorico.turnos.domain.MockPayment
import com.fodorico.turnos.domain.MyBooking
import com.fodorico.turnos.domain.ExploreBusiness
import com.fodorico.turnos.domain.PostItem
import com.fodorico.turnos.domain.QueuePlace
import com.fodorico.turnos.domain.ShortcutItem
import com.fodorico.turnos.domain.VariantItem
import com.fodorico.turnos.domain.ZoneItem
import com.fodorico.turnos.domain.Results
import com.fodorico.turnos.domain.ResultDay
import com.fodorico.turnos.domain.Expense
import com.fodorico.turnos.domain.CategoryTotal
import com.fodorico.turnos.domain.ProductSale
import com.fodorico.turnos.domain.Product
import com.fodorico.turnos.domain.NoShowRule
import com.fodorico.turnos.domain.Profile
import com.fodorico.turnos.domain.PublicBusiness
import com.fodorico.turnos.domain.PublicResource
import com.fodorico.turnos.domain.ResourcePrice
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


    fun explore(json: JSONArray): List<ExploreBusiness> = json.map {
        ExploreBusiness(it.getString("slug"), it.getString("name"), it.optString("kind"), it.optString("city"), it.optString("description"))
    }

    fun queuePlace(json: JSONObject) = QueuePlace(
        json.optString("business_name"),
        json.optString("name"),
        json.getString("status"),
        json.optInt("ahead"),
        number = json.optInt("number"),
        preferential = json.optBoolean("preferential"),
        waitMinutes = json.optInt("wait_minutes"),
    )

    fun plans(array: JSONArray): List<MembershipPlanItem> = array.map {
        MembershipPlanItem(it.getInt("id"), it.getString("name"), it.optString("description"), it.getLong("price_minor"),
            it.optInt("discount_percent"), it.optInt("included_per_month"), it.optString("currency", "ARS"))
    }

    fun popularTimes(array: JSONArray): List<PopularHour> = array.map { PopularHour(it.getInt("weekday"), it.getJSONArray("hours").ints()) }

    fun queueEntries(array: JSONArray): List<QueueEntryItem> = array.map {
        QueueEntryItem(it.getInt("id"), it.getString("name"), it.getString("status"), it.optInt("number"), it.optBoolean("preferential"))
    }

    fun clubFlags(json: JSONObject): ClubFlags {
        val members = json.optJSONArray("members")?.ints()?.toSet().orEmpty()
        val debts = json.optJSONObject("debts")?.let { d -> d.keys().asSequence().associate { it.toInt() to d.getLong(it) } }.orEmpty()
        return ClubFlags(members, debts)
    }

    private fun JSONArray.strings(): List<String> = (0 until length()).map { getString(it) }

    fun finder(json: JSONArray?): List<FinderStep> =
        json?.map { step ->
            FinderStep(step.getString("question"), step.getJSONArray("answers").map { FinderAnswer(it.getString("label"), it.getJSONArray("service_ids").ints()) })
        }.orEmpty()

    fun finderJson(steps: List<FinderStep>): JSONArray = JSONArray(
        steps.map { step ->
            JSONObject().put("question", step.question).put(
                "answers",
                JSONArray(step.answers.map { JSONObject().put("label", it.label).put("service_ids", JSONArray(it.serviceIds)) }),
            )
        },
    )

    fun questions(json: JSONArray?): List<Question> =
        json?.map {
            Question(
                it.getString("label"),
                it.optBoolean("required"),
                it.optString("kind").ifBlank { "text" },
                it.optJSONArray("options")?.strings().orEmpty(),
                it.optString("help"),
                it.optBoolean("new_only"),
            )
        }.orEmpty()

    fun questionsJson(questions: List<Question>): JSONArray =
        JSONArray(
            questions.map {
                JSONObject().put("label", it.label).put("required", it.required).put("kind", it.kind)
                    .put("options", JSONArray(it.options)).put("help", it.help).put("new_only", it.newOnly)
            },
        )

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
        .put("loyalty_visits", settings.loyaltyVisits)
        .put("loyalty_reward", settings.loyaltyReward)
        .put("allow_full_payment", settings.allowFullPayment)
        .put("no_show_limit", settings.noShowLimit)
        .put("max_active_bookings", settings.maxActiveBookings)
        .put("booking_policy", settings.bookingPolicy)
        .put("announcement", settings.announcement)
        .put("online_paused", settings.onlinePaused)
        .put("online_paused_until", settings.onlinePausedUntil?.toString() ?: JSONObject.NULL)
        .put("thanks_message", settings.thanksMessage.trim())
        .put("monthly_goal_minor", settings.monthlyGoalMinor)
        .put("no_show_rule", settings.noShowRule.wire)
        .put("birthday_greeting", settings.birthdayGreeting)
        .put("birthday_message", settings.birthdayMessage)
        .put("brand_color", settings.brandColor)

    fun block(json: JSONObject) = Block(json.getInt("id"), json.instant("starts_at"), json.instant("ends_at"), json.optString("reason"), json.optBoolean("pending"))

    fun blockJson(startsAt: Instant, endsAt: Instant, reason: String): JSONObject =
        JSONObject().put("starts_at", startsAt.toString()).put("ends_at", endsAt.toString()).put("reason", reason)

    fun blocks(json: JSONArray): List<Block> = json.map(::block)

    fun specialDays(json: JSONArray): List<SpecialDay> = json.map { day ->
        SpecialDay(
            LocalDate.parse(day.getString("day")),
            day.getJSONArray("hours").map { SpecialRange(LocalTime.parse(it.getString("starts")), LocalTime.parse(it.getString("ends"))) },
        )
    }

    fun specialDayJson(hours: List<SpecialRange>): JSONObject = JSONObject().put(
        "hours",
        JSONArray(hours.map { JSONObject().put("starts", it.starts.toString()).put("ends", it.ends.toString()) }),
    )

    fun business(json: JSONObject) = Business(
        lateToleranceMinutes = json.optInt("late_tolerance_minutes"),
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
        loyaltyVisits = json.optInt("loyalty_visits"),
        loyaltyReward = json.optString("loyalty_reward"),
        allowFullPayment = json.optBoolean("allow_full_payment"),
        noShowLimit = json.optInt("no_show_limit"),
        noShowRule = NoShowRule.from(json.optString("no_show_rule")),
        maxActiveBookings = json.optInt("max_active_bookings"),
        bookingPolicy = json.optString("booking_policy"),
        announcement = json.optString("announcement"),
        onlinePaused = json.optBoolean("online_paused"),
        onlinePausedUntil = json.dateOrNull("online_paused_until"),
        thanksMessage = json.optString("thanks_message"),
        monthlyGoalMinor = json.optLong("monthly_goal_minor"),
        birthdayGreeting = json.optBoolean("birthday_greeting"),
        birthdayMessage = json.optString("birthday_message"),
        brandColor = json.optString("brand_color"),
        faq = faq(json),
        quickReplies = json.optJSONArray("quick_replies")?.let { array -> (0 until array.length()).map { array.getString(it) } }.orEmpty(),
    )

    fun faq(json: JSONObject): List<FaqItem> =
        json.optJSONArray("faq")?.map { FaqItem(it.getString("question"), it.getString("answer")) }.orEmpty()

    fun faqJson(items: List<FaqItem>): JSONArray =
        JSONArray(items.map { JSONObject().put("question", it.question).put("answer", it.answer) })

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
        commissionPercent = json.optInt("commission_percent"),
        bio = json.optString("bio"),
        locationId = if (json.isNull("location_id") || !json.has("location_id")) null else json.getInt("location_id"),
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
        capacity = json.optInt("capacity", 1),
        rebookDays = json.optInt("rebook_days"),
        newCustomersOnly = json.optBoolean("new_customers_only"),
        color = json.optString("color"),
        category = json.optString("category"),
        online = json.optBoolean("online", true),
        dailyLimit = json.optInt("daily_limit"),
        weekdays = json.optJSONArray("weekdays")?.ints().orEmpty(),
        customerNote = json.optString("customer_note"),
        minNoticeMinutes = if (json.isNull("min_notice_minutes") || !json.has("min_notice_minutes")) null else json.getInt("min_notice_minutes"),
        maxDaysAhead = if (json.isNull("max_days_ahead") || !json.has("max_days_ahead")) null else json.getInt("max_days_ahead"),
        priceFrom = json.optBoolean("price_from"),
        cancelUntilHours = if (json.isNull("cancel_until_hours") || !json.has("cancel_until_hours")) null else json.getInt("cancel_until_hours"),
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
        .put("capacity", input.capacity)
        .put("rebook_days", input.rebookDays)
        .put("new_customers_only", input.newCustomersOnly)
        .put("color", input.color)
        .put("category", input.category.trim())
        .put("online", input.online)
        .put("daily_limit", input.dailyLimit)
        .put("weekdays", JSONArray(input.weekdays.distinct().sorted()))
        .put("customer_note", input.customerNote.trim())
        .put("min_notice_minutes", input.minNoticeMinutes ?: JSONObject.NULL)
        .put("max_days_ahead", input.maxDaysAhead ?: JSONObject.NULL)
        .put("price_from", input.priceFrom)
        .put("cancel_until_hours", input.cancelUntilHours ?: JSONObject.NULL)

    fun customerJson(customer: CustomerInput): JSONObject = JSONObject()
        .put("full_name", customer.fullName)
        .put("phone", customer.phone)
        .apply { customer.email?.takeIf { it.isNotBlank() }?.let { put("email", it) } }
        .apply { customer.acceptsMarketing?.let { put("accepts_marketing", it) } }

    fun booking(json: JSONObject): Booking {
        val customer = json.getJSONObject("customer")
        return Booking(
            id = json.getInt("id"),
            status = BookingStatus.from(json.getString("status")),
            serviceId = json.getJSONObject("service").getInt("id"),
            serviceName = json.getJSONObject("service").getString("name"),
            serviceColor = json.getJSONObject("service").optString("color"),
            resourceId = json.getJSONObject("resource").getInt("id"),
            resourceName = json.getJSONObject("resource").getString("name"),
            customer = Customer(
                id = customer.getInt("id"),
                fullName = customer.getString("full_name"),
                phone = customer.getString("phone"),
                email = customer.stringOrNull("email"),
                tags = customer.optJSONArray("tags")?.strings().orEmpty(),
                trusted = customer.optBoolean("trusted"),
                alert = customer.optString("alert"),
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
            arrivedAt = json.instantOrNull("arrived_at"),
            createdAt = json.instantOrNull("created_at"),
            seriesId = json.stringOrNull("series_id"),
            discountMinor = json.optLong("discount_minor"),
            couponCode = json.stringOrNull("coupon_code"),
            giftCardMinor = json.optLong("gift_card_minor"),
            customerPackageId = if (!json.has("customer_package_id") || json.isNull("customer_package_id")) null else json.getInt("customer_package_id"),
            seats = json.optInt("seats", 1),
            extras = bookedExtras(json.optJSONArray("extras")),
            adjustmentMinor = json.optLong("adjustment_minor"),
            counterPaidMinor = json.optLong("counter_paid_minor"),
            staffNote = json.optString("staff_note"),
            cancelReason = json.optString("cancel_reason"),
            visitsBefore = if (!json.has("visits_before") || json.isNull("visits_before")) null else json.getInt("visits_before"),
            startedAt = json.instantOrNull("started_at"),
            finishedAt = json.instantOrNull("finished_at"),
            zone = json.optString("zone"),
            accessNeed = json.optString("access_need"),
            onTheWayAt = json.instantOrNull("on_the_way_at"),
            flagged = json.optBoolean("flagged"),
            labels = json.optJSONArray("labels")?.let { list -> (0 until list.length()).map { list.getString(it) } }.orEmpty(),
            proposedStartsAt = json.instantOrNull("proposed_starts_at"),
            tentativeUntil = json.instantOrNull("tentative_until"),
            overbooked = json.optBoolean("overbooked"),
            refundedMinor = json.optLong("refunded_minor"),
        )
    }

    fun counterPayment(json: JSONObject) = CounterPayment(
        id = json.getInt("id"),
        bookingId = json.getInt("booking_id"),
        resourceId = json.getInt("resource_id"),
        method = CounterMethod.from(json.getString("method")),
        amountMinor = json.getLong("amount_minor"),
        tipMinor = json.optLong("tip_minor"),
        note = json.optString("note"),
        createdAt = json.instant("created_at"),
    )

    fun counterPayments(json: JSONArray) = json.map(::counterPayment)

    fun cashCount(json: JSONObject) = CashCount(
        day = LocalDate.parse(json.getString("day")),
        currency = json.getString("currency"),
        openingMinor = json.getLong("opening_minor"),
        cashInMinor = json.getLong("cash_in_minor"),
        cashOutMinor = json.getLong("cash_out_minor"),
        countedMinor = if (json.isNull("counted_minor")) null else json.getLong("counted_minor"),
        note = json.optString("note"),
    )

    fun cashDay(json: JSONObject) = CashDay(
        day = LocalDate.parse(json.getString("day")),
        currency = json.getString("currency"),
        counterMinor = json.getLong("counter_minor"),
        tipsMinor = json.getLong("tips_minor"),
        onlineMinor = json.getLong("online_minor"),
        totalMinor = json.getLong("total_minor"),
        methods = json.getJSONArray("methods").map {
            CashMethodTotal(CounterMethod.from(it.getString("method")), it.getLong("amount_minor"), it.getLong("tip_minor"), it.getInt("count"))
        },
        resources = json.getJSONArray("resources").map {
            CashResourceTotal(it.getInt("resource_id"), it.getString("name"), it.getLong("amount_minor"), it.getLong("tip_minor"))
        },
        payments = json.getJSONArray("payments").map(::counterPayment),
        productsMinor = json.optLong("products_minor"),
        sales = json.optJSONArray("sales")?.map(::productSale).orEmpty(),
        expensesMinor = json.optLong("expenses_minor"),
        netMinor = json.optLong("net_minor"),
        expenses = json.optJSONArray("expenses")?.map(::expense).orEmpty(),
    )

    fun expense(json: JSONObject) = Expense(
        id = json.getInt("id"),
        day = LocalDate.parse(json.getString("day")),
        category = json.getString("category"),
        description = json.optString("description"),
        amountMinor = json.getLong("amount_minor"),
        method = CounterMethod.from(json.getString("method")),
    )

    fun expenses(json: JSONArray): List<Expense> = json.map(::expense)

    fun results(json: JSONObject) = Results(
        from = LocalDate.parse(json.getString("from")),
        to = LocalDate.parse(json.getString("to")),
        currency = json.getString("currency"),
        incomeMinor = json.getLong("income_minor"),
        tipsMinor = json.getLong("tips_minor"),
        expensesMinor = json.getLong("expenses_minor"),
        netMinor = json.getLong("net_minor"),
        categories = json.getJSONArray("categories").map { CategoryTotal(it.getString("category"), it.getLong("amount_minor")) },
        days = json.getJSONArray("days").map { ResultDay(LocalDate.parse(it.getString("day")), it.getLong("income_minor"), it.getLong("expenses_minor")) },
    )

    fun product(json: JSONObject) = Product(
        id = json.getInt("id"),
        name = json.getString("name"),
        priceMinor = json.getLong("price_minor"),
        stock = if (json.isNull("stock")) null else json.getInt("stock"),
        active = json.optBoolean("is_active", true),
    )

    fun products(json: JSONArray): List<Product> = json.map(::product)

    fun productSale(json: JSONObject) = ProductSale(
        id = json.getInt("id"),
        productId = json.getInt("product_id"),
        bookingId = if (json.isNull("booking_id")) null else json.getInt("booking_id"),
        quantity = json.getInt("quantity"),
        unitPriceMinor = json.getLong("unit_price_minor"),
        method = CounterMethod.from(json.getString("method")),
        createdAt = json.instant("created_at"),
    )

    fun bookedExtras(json: JSONArray?): List<BookedExtra> =
        json?.map { BookedExtra(it.getString("name"), it.getLong("price_minor"), it.optInt("minutes")) }.orEmpty()

    fun extra(json: JSONObject) = Extra(
        id = json.getInt("id"),
        name = json.getString("name"),
        priceMinor = json.getLong("price_minor"),
        minutes = json.optInt("minutes"),
        active = json.optBoolean("is_active", true),
        serviceId = json.optInt("service_id"),
    )

    fun extras(json: JSONArray) = json.map(::extra)

    fun priceRules(json: JSONArray) = json.map(::priceRule)

    fun priceRule(json: JSONObject) = PriceRule(
        id = json.getInt("id"),
        name = json.getString("name"),
        serviceId = if (!json.has("service_id") || json.isNull("service_id")) null else json.getInt("service_id"),
        weekdays = json.getJSONArray("weekdays").ints(),
        starts = LocalTime.parse(json.getString("starts")),
        ends = LocalTime.parse(json.getString("ends")),
        percent = json.getInt("percent"),
        active = json.getBoolean("is_active"),
    )

    fun priceRuleJson(input: PriceRuleInput): JSONObject = JSONObject()
        .put("name", input.name)
        .put("service_id", input.serviceId ?: JSONObject.NULL)
        .put("weekdays", JSONArray(input.weekdays))
        .put("starts", input.starts.toString())
        .put("ends", input.ends.toString())
        .put("percent", input.percent)

    fun weeklySeries(json: JSONObject) = WeeklySeries(
        seriesId = json.getString("series_id"),
        created = json.getJSONArray("created").map(::booking),
        skipped = (0 until json.getJSONArray("skipped").length()).map {
            OffsetDateTime.parse(json.getJSONArray("skipped").getString(it)).toInstant()
        },
    )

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
        acceptsMarketing = json.optBoolean("accepts_marketing"),
        loyaltyStamps = json.optInt("loyalty_stamps"),
        rewardReady = json.optBoolean("reward_ready"),
        birthday = json.stringOrNull("birthday"),
        alert = json.optString("alert"),
    )

    fun campaign(json: JSONObject) = Campaign(
        id = json.getInt("id"),
        body = json.getString("body"),
        tag = json.stringOrNull("tag"),
        inactiveDays = if (json.isNull("inactive_days")) null else json.getInt("inactive_days"),
        recipients = json.getInt("recipients"),
        createdAt = json.instant("created_at"),
    )

    fun campaigns(json: JSONArray) = json.map(::campaign)

    fun audienceJson(tag: String?, inactiveDays: Int?): JSONObject = JSONObject().apply {
        tag?.takeIf { it.isNotBlank() }?.let { put("tag", it) }
        inactiveDays?.let { put("inactive_days", it) }
    }

    fun customerUpdateJson(update: CustomerUpdate): JSONObject = JSONObject().apply {
        update.notes?.let { put("notes", it) }
        update.alert?.let { put("alert", it) }
        update.tags?.let { put("tags", JSONArray(it)) }
        update.blocked?.let { put("blocked", it) }
        update.trusted?.let { put("trusted", it) }
        update.acceptsMarketing?.let { put("accepts_marketing", it) }
        update.birthday?.let { put("birthday", it) }
    }

    fun birthdays(json: JSONArray): List<UpcomingBirthday> = json.map {
        UpcomingBirthday(it.getInt("customer_id"), it.getString("full_name"), it.getString("birthday"), it.getInt("days_until"))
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
        loyaltyVisits = json.optInt("loyalty_visits"),
        loyaltyReward = json.optString("loyalty_reward"),
        allowFullPayment = json.optBoolean("allow_full_payment"),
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
                    PublicResource(
                        it.getInt("id"),
                        it.getString("name"),
                        it.getString("kind"),
                        if (it.isNull("price_minor") || !it.has("price_minor")) null else it.getLong("price_minor"),
                        it.optString("bio"),
                        it.optJSONArray("specialties")?.let { list -> (0 until list.length()).map(list::getString) }.orEmpty(),
                        it.optString("instagram"),
                        it.optJSONArray("languages")?.strings().orEmpty(),
                        it.optJSONArray("portfolio")?.strings().orEmpty().filter { url -> url.startsWith("https://") },
                        if (it.isNull("location_id") || !it.has("location_id")) null else it.getInt("location_id"),
                        it.doubleOrNull("rating_average"),
                        it.optInt("rating_count"),
                    )
                },
                questions = questions(service.optJSONArray("questions")),
                capacity = service.optInt("capacity", 1),
                maxSeats = service.optInt("max_seats"),
                startsFrom = service.stringOrNull("starts_from")?.let { runCatching { LocalTime.parse(it) }.getOrNull() },
                startsUntil = service.stringOrNull("starts_until")?.let { runCatching { LocalTime.parse(it) }.getOrNull() },
                extras = service.optJSONArray("extras")?.map(::extra).orEmpty(),
                hasPriceRules = service.optBoolean("has_price_rules"),
                newCustomersOnly = service.optBoolean("new_customers_only"),
                category = service.optString("category"),
                weekdays = service.optJSONArray("weekdays")?.ints().orEmpty(),
                customerNote = service.optString("customer_note"),
                maxDaysAhead = if (service.isNull("max_days_ahead") || !service.has("max_days_ahead")) null else service.getInt("max_days_ahead"),
                priceFrom = service.optBoolean("price_from"),
                cancelUntilHours = if (service.isNull("cancel_until_hours") || !service.has("cancel_until_hours")) null else service.getInt("cancel_until_hours"),
                color = service.optString("color"),
                isNew = service.optBoolean("is_new"),
                popular = service.optBoolean("popular"),
                featured = service.optBoolean("featured"),
                minSeats = service.optInt("min_seats"),
                onlyTag = service.optString("only_tag"),
                requiresServiceName = service.optString("requires_service_name"),
                priceNote = service.optString("price_note"),
                badge = service.optString("badge"),
                oncePerCustomer = service.optBoolean("once_per_customer"),
                hideDuration = service.optBoolean("hide_duration"),
                unlisted = service.optBoolean("unlisted"),
                includes = service.optJSONArray("includes")?.let { items -> (0 until items.length()).map(items::getString) }.orEmpty(),
                depositNonRefundable = service.optBoolean("deposit_non_refundable"),
                keywords = service.optString("keywords"),
                videoUrl = service.optString("video_url").takeIf { it.startsWith("https://") }.orEmpty(),
                wasPriceMinor = service.optLong("was_price_minor"),
                onlineMeeting = service.optBoolean("online_meeting"),
                atHome = service.optBoolean("at_home"),
                returningOnly = service.optBoolean("returning_only"),
                requiresApproval = service.optBoolean("requires_approval"),
                depositFirstVisitOnly = service.optBoolean("deposit_first_visit_only"),
                noteHint = service.optString("note_hint"),
                noteRequired = service.optBoolean("note_required"),
                asksAttendee = service.optBoolean("asks_attendee"),
                weeklyRepeatMax = service.optInt("weekly_repeat_max"),
                priceHidden = service.optBoolean("price_hidden"),
                consentText = service.optString("consent_text"),
                priceOptions = service.optJSONArray("price_options")?.let { list -> (0 until list.length()).map(list::getLong) }.orEmpty(),
                askPhoto = service.optBoolean("ask_photo"),
                variants = service.optJSONArray("variants")?.map { VariantItem(it.getString("name"), it.optInt("minutes"), it.optLong("price_minor")) }.orEmpty(),
                requestOnly = service.optBoolean("request_only"),
                groupDiscountPercent = service.optInt("group_discount_percent"),
                membersOnly = service.optBoolean("members_only"),
                prepareText = service.optString("prepare_text"),
            )
        },
        ratingAverage = json.doubleOrNull("rating_average"),
        ratingCount = json.optInt("rating_count"),
        reviews = json.optJSONArray("reviews")?.map {
            PublicReview(it.optString("first_name"), it.getInt("rating"), it.optString("comment"), it.instant("created_at"), it.optString("reply"))
        }.orEmpty(),
        bookingPolicy = json.optString("booking_policy"),
        requireEmail = json.optBoolean("require_email"),
        needsCode = json.optBoolean("needs_code"),
        askInsurance = json.optBoolean("ask_insurance"),
        askDocument = json.optBoolean("ask_document"),
        hideResourceChoice = json.optBoolean("hide_resource_choice"),
        cancelReasonRequired = json.optBoolean("cancel_reason_required"),
        fullPaymentDiscountPercent = json.optInt("full_payment_discount_percent"),
        lateToleranceMinutes = json.optInt("late_tolerance_minutes"),
        askInvoice = json.optBoolean("ask_invoice"),
        lastMinuteHours = json.optInt("last_minute_hours"),
        lastMinutePercent = json.optInt("last_minute_percent"),
        announcement = json.optString("announcement"),
        onlinePaused = json.optBoolean("online_paused"),
        onlinePausedUntil = json.dateOrNull("online_paused_until"),
        brandColor = json.optString("brand_color"),
        openingHours = json.optJSONArray("opening_hours")?.map(::hours).orEmpty(),
        faq = faq(json),
        closures = json.optJSONArray("closures")?.map {
            Block(0, it.instant("starts_at"), it.instant("ends_at"), it.optString("reason"))
        }.orEmpty(),
        askEmergency = json.optBoolean("ask_emergency"),
        birthdayPercent = json.optInt("birthday_percent"),
        firstVisitPercent = json.optInt("first_visit_percent"),
        successMessage = json.optString("success_message"),
        amenities = json.optJSONArray("amenities")?.strings().orEmpty(),
        posts = json.optJSONArray("posts")?.map { PostItem(LocalDate.parse(it.getString("date")), it.getString("title"), it.optString("body")) }.orEmpty(),
        shortcuts = json.optJSONArray("shortcuts")?.map { ShortcutItem(it.getString("label"), it.getJSONArray("service_ids").ints()) }.orEmpty(),
        zones = json.optJSONArray("zones")?.map { ZoneItem(it.getString("name"), it.optLong("surcharge_minor")) }.orEmpty(),
        giftCardAmounts = json.optJSONArray("gift_card_amounts")?.let { list -> (0 until list.length()).map(list::getLong) }.orEmpty(),
        sellPackages = json.optBoolean("sell_packages"),
        queueEnabled = json.optBoolean("queue_enabled"),
        earlyPercent = json.optInt("early_percent"),
        earlyDays = json.optInt("early_days"),
        walkInWeekdays = json.optJSONArray("walk_in_weekdays")?.ints().orEmpty(),
        lateCancelHours = json.optInt("late_cancel_hours"),
        lateCancelFeeMinor = json.optLong("late_cancel_fee_minor"),
        noShowFeeMinor = json.optLong("no_show_fee_minor"),
        hasPlans = json.optBoolean("has_plans"),
        awayMessage = json.optString("away_message"),
        askNps = json.optBoolean("ask_nps"),
        locations = json.optJSONArray("locations")?.map(GrowthJson::location).orEmpty(),
        pointsPerThousand = json.optInt("points_per_thousand"),
        customerPortal = json.optBoolean("customer_portal"),
        finder = finder(json.optJSONArray("finder")),
        delayMinutes = json.optInt("delay_minutes"),
        packages = json.optJSONArray("packages")?.map {
            PublicPackage(
                it.getString("name"),
                it.optInt("sessions"),
                it.optLong("price_minor"),
                it.optJSONArray("service_names")?.let { names -> (0 until names.length()).map(names::getString) }.orEmpty(),
                id = it.optInt("id"),
                validDays = if (it.isNull("valid_days")) null else it.optInt("valid_days"),
            )
        }.orEmpty(),
        promos = json.optJSONArray("promos")?.map {
            Promo(
                it.getString("code"),
                it.optString("kind") == "percent",
                it.optLong("value"),
                it.dateOrNull("valid_until"),
                if (it.isNull("min_price_minor")) null else it.optLong("min_price_minor"),
                it.dateOrNull("valid_from"),
            )
        }.orEmpty(),
    )

    /** /soonest: each service's first free time, leaving out those with none. */
    fun soonest(json: JSONArray): Map<Int, Instant> = json.map { it }
        .filter { !it.isNull("starts_at") }
        .associate { it.getInt("service_id") to Instant.parse(it.getString("starts_at")) }

    /** /days: how many free times each day has. */
    fun freeDays(json: JSONObject): Map<LocalDate, Int> = json.getJSONArray("days").map {
        LocalDate.parse(it.getString("date")) to it.getInt("free")
    }.toMap()

    fun slots(json: JSONObject): List<Slot> = json.getJSONArray("slots").map {
        Slot(
            it.instant("starts_at"),
            it.instant("ends_at"),
            it.getJSONArray("resource_ids").ints(),
            if (!it.has("seats_left") || it.isNull("seats_left")) null else it.getInt("seats_left"),
            if (!it.has("price_minor") || it.isNull("price_minor")) null else it.getLong("price_minor"),
            it.optString("rule_name"),
        )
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
        arrivedAt = json.instantOrNull("arrived_at"),
        timezone = json.stringOrNull("timezone")?.let { runCatching { java.time.ZoneId.of(it) }.getOrNull() },
        cancelReason = json.optString("cancel_reason"),
        customerNote = json.optString("customer_note"),
        customerPublicNote = json.optString("customer_public_note"),
        reviewRating = if (json.isNull("review_rating") || !json.has("review_rating")) null else json.getInt("review_rating"),
        discountMinor = json.optLong("discount_minor"),
        giftCardMinor = json.optLong("gift_card_minor"),
        paidWithPackage = json.optBoolean("paid_with_package"),
        seats = json.optInt("seats", 1),
        loyaltyStamps = json.optInt("loyalty_stamps"),
        loyaltyVisits = json.optInt("loyalty_visits"),
        loyaltyReward = json.optString("loyalty_reward"),
        referralCode = json.optString("referral_code"),
        referralPercent = json.optInt("referral_percent"),
        transferInfo = json.optString("transfer_info"),
        creditMinor = json.optLong("credit_minor"),
        suggestedServiceId = if (json.isNull("suggested_service_id") || !json.has("suggested_service_id")) null else json.getInt("suggested_service_id"),
        suggestedServiceName = json.optString("suggested_service_name"),
        proposedStartsAt = json.instantOrNull("proposed_starts_at"),
        extras = bookedExtras(json.optJSONArray("extras")),
        adjustmentMinor = json.optLong("adjustment_minor"),
        paidInFull = json.optBoolean("paid_in_full"),
        restDueMinor = json.optLong("rest_due_minor"),
        canPayRest = json.optBoolean("can_pay_rest"),
        restCheckoutUrl = json.stringOrNull("rest_checkout_url"),
        code = json.optString("code"),
        googleReviewUrl = json.optString("google_review_url"),
        arriveEarlyMinutes = json.optInt("arrive_early_minutes"),
        visitNumber = json.optInt("visit_number", 1),
        packageSessionsLeft = if (!json.has("package_sessions_left") || json.isNull("package_sessions_left")) null else json.getInt("package_sessions_left"),
        onlineTipMinor = json.optLong("online_tip_minor"),
        zone = json.optString("zone"),
        waitingEarlier = json.optBoolean("waiting_earlier"),
        deletionRequested = json.optBoolean("deletion_requested"),
        website = json.optString("website").takeIf { it.startsWith("https://") }.orEmpty(),
        prepareText = json.optString("prepare_text"),
        accessNeed = json.optString("access_need"),
        onTheWayAt = json.instantOrNull("on_the_way_at"),
        debtMinor = json.optLong("debt_minor"),
        cancelFeeMinor = json.optLong("cancel_fee_minor"),
        membershipName = json.optString("membership_name"),
        includedLeft = json.optInt("included_left"),
        note = json.optString("note"),
        lateMinutes = if (json.has("late_minutes") && !json.isNull("late_minutes")) json.getInt("late_minutes") else null,
        messagesOff = json.optBoolean("messages_off"),
        openSpots = json.optInt("open_spots"),
        openNote = json.optString("open_note"),
        contactPreference = json.optString("contact_preference"),
        photos = json.optInt("photos"),
        tier = json.optString("tier"),
        tierPercent = json.optInt("tier_percent"),
        refundedMinor = json.optLong("refunded_minor"),
        askNps = json.optBoolean("ask_nps"),
        points = json.optInt("points"),
        pointValueMinor = json.optLong("point_value_minor"),
        canRedeemPoints = json.optBoolean("can_redeem_points"),
        creditMinorLeft = json.optLong("credit_minor_left"),
        locationName = json.optString("location_name"),
        locationAddress = json.optString("location_address"),
        locationNote = json.optString("location_note"),
        pendingForms = json.optJSONArray("pending_forms")?.map { PendingForm(it.getString("name"), it.getString("url")) }.orEmpty(),
        visitPhotos = json.optJSONArray("visit_photos")?.map { VisitPhoto(it.getInt("id"), it.getString("kind")) }.orEmpty(),
        delayMinutes = json.optInt("delay_minutes"),
    )

    fun receipt(json: JSONObject) = Receipt(
        number = json.getString("number"),
        issuedAt = json.instant("issued_at"),
        businessName = json.getString("business_name"),
        businessAddress = json.optString("business_address"),
        businessPhone = json.optString("business_phone"),
        customerName = json.getString("customer_name"),
        customerPhone = json.optString("customer_phone"),
        serviceName = json.getString("service_name"),
        resourceName = json.getString("resource_name"),
        startsAt = json.instant("starts_at"),
        endsAt = json.instant("ends_at"),
        timezone = ZoneId.of(json.getString("timezone")),
        status = BookingStatus.from(json.getString("status")),
        seats = json.optInt("seats", 1),
        currency = json.getString("currency"),
        lines = json.getJSONArray("lines").map { ReceiptLine(it.getString("label"), it.getLong("amount_minor")) },
        priceMinor = json.getLong("price_minor"),
        paidOnlineMinor = json.getLong("paid_online_minor"),
        giftCardMinor = json.getLong("gift_card_minor"),
        paidWithPackage = json.getBoolean("paid_with_package"),
        dueMinor = json.getLong("due_minor"),
        refundDue = json.getBoolean("refund_due"),
        paidHereMinor = json.optLong("paid_here_minor"),
        tipsMinor = json.optLong("tips_minor"),
        payments = json.optJSONArray("payments")?.map {
            ReceiptPayment(it.instant("paid_at"), it.getLong("amount_minor"), it.getString("provider"))
        }.orEmpty(),
    )

    // Sales

    private fun JSONObject.dateOrNull(key: String): LocalDate? = stringOrNull(key)?.let(LocalDate::parse)

    private fun JSONObject.intOrNull(key: String): Int? = if (!has(key) || isNull(key)) null else getInt(key)

    fun coupon(json: JSONObject) = Coupon(
        id = json.getInt("id"),
        code = json.getString("code"),
        kind = CouponKind.from(json.getString("kind")),
        value = json.getLong("value"),
        serviceIds = json.getJSONArray("service_ids").ints(),
        maxUses = json.intOrNull("max_uses"),
        uses = json.getInt("uses"),
        validUntil = json.dateOrNull("valid_until"),
        active = json.getBoolean("is_active"),
    )

    fun coupons(json: JSONArray) = json.map(::coupon)

    fun couponJson(input: CouponInput): JSONObject = JSONObject()
        .put("code", input.code)
        .put("kind", input.kind.api)
        .put("value", input.value)
        .put("service_ids", JSONArray(input.serviceIds))
        .put("max_uses", input.maxUses ?: JSONObject.NULL)
        .put("valid_until", input.validUntil?.toString() ?: JSONObject.NULL)

    fun salesPackage(json: JSONObject) = SalesPackage(
        id = json.getInt("id"),
        name = json.getString("name"),
        serviceIds = json.getJSONArray("service_ids").ints(),
        sessions = json.getInt("sessions"),
        priceMinor = json.getLong("price_minor"),
        validDays = json.getInt("valid_days"),
        active = json.getBoolean("is_active"),
    )

    fun salesPackages(json: JSONArray) = json.map(::salesPackage)

    fun packageJson(input: PackageInput): JSONObject = JSONObject()
        .put("name", input.name)
        .put("service_ids", JSONArray(input.serviceIds))
        .put("sessions", input.sessions)
        .put("price_minor", input.priceMinor)
        .put("valid_days", input.validDays)

    fun ownedPackage(json: JSONObject) = OwnedPackage(
        id = json.getInt("id"),
        packageId = json.getInt("package_id"),
        name = json.getString("name"),
        sessions = json.getInt("sessions"),
        sessionsLeft = json.getInt("sessions_left"),
        expiresAt = json.instant("expires_at"),
    )

    fun ownedPackages(json: JSONArray) = json.map(::ownedPackage)

    fun giftCard(json: JSONObject) = GiftCard(
        id = json.getInt("id"),
        code = json.getString("code"),
        amountMinor = json.getLong("amount_minor"),
        balanceMinor = json.getLong("balance_minor"),
        recipient = json.optString("recipient"),
        expiresAt = json.dateOrNull("expires_at"),
        active = json.getBoolean("is_active"),
        createdAt = json.instant("created_at"),
    )

    fun giftCards(json: JSONArray) = json.map(::giftCard)

    fun quote(json: JSONObject) = Quote(
        priceMinor = json.getLong("price_minor"),
        discountMinor = json.getLong("discount_minor"),
        depositMinor = json.getLong("deposit_minor"),
        giftCardMinor = json.getLong("gift_card_minor"),
        toPayMinor = json.getLong("to_pay_minor"),
        giftCardBalanceMinor = if (json.isNull("gift_card_balance_minor")) null else json.getLong("gift_card_balance_minor"),
        extrasMinor = json.optLong("extras_minor"),
        adjustmentMinor = json.optLong("adjustment_minor"),
        ruleName = json.optString("rule_name"),
        extraMinutes = json.optInt("extra_minutes"),
    )

    /** Adds the codes the customer typed; blank ones are left out. */
    fun putCodes(body: JSONObject, codes: BookingCodes): JSONObject {
        if (codes.coupon.isNotBlank()) body.put("coupon_code", codes.coupon.trim())
        if (codes.giftCard.isNotBlank()) body.put("gift_card_code", codes.giftCard.trim())
        if (codes.usePackage) body.put("use_package", true)
        if (codes.acceptPolicy) body.put("accept_policy", true)
        if (codes.address.isNotBlank()) body.put("address", codes.address.trim())
        if (codes.attendeeName.isNotBlank()) body.put("attendee_name", codes.attendeeName.trim())
        if (codes.accessCode.isNotBlank()) body.put("access_code", codes.accessCode.trim())
        if (codes.insurance.isNotBlank()) body.put("insurance", codes.insurance.trim())
        if (codes.document.isNotBlank()) body.put("document", codes.document.trim())
        if (codes.invoiceTaxId.isNotBlank()) body.put("invoice_tax_id", codes.invoiceTaxId.trim())
        if (codes.emergencyContact.isNotBlank()) body.put("emergency_contact", codes.emergencyContact.trim())
        codes.variant?.let { body.put("variant", it) }
        if (codes.zone.isNotBlank()) body.put("zone", codes.zone)
        if (codes.acceptConsent) body.put("accept_consent", true)
        if (codes.repeatWeeks > 0) body.put("repeat_weeks", codes.repeatWeeks)
        if (codes.attendeePhone.isNotBlank()) body.put("attendee_phone", codes.attendeePhone.trim())
        if (codes.accessNeed.isNotBlank()) body.put("access_need", codes.accessNeed.trim().take(200))
        if (codes.linkCode.isNotBlank()) body.put("link_code", codes.linkCode.trim().take(16))
        return body
    }

    private fun JSONObject.doubleOrNull(key: String): Double? = if (!has(key) || isNull(key)) null else getDouble(key)

    fun reviews(json: JSONArray): List<Review> = json.map {
        Review(
            id = it.getInt("id"),
            bookingId = it.getInt("booking_id"),
            customerName = it.getString("customer_name"),
            serviceName = it.getString("service_name"),
            rating = it.getInt("rating"),
            comment = it.optString("comment"),
            hidden = it.getBoolean("hidden"),
            createdAt = it.instant("created_at"),
            reply = it.optString("reply"),
            repliedAt = if (it.isNull("replied_at") || !it.has("replied_at")) null else it.instant("replied_at"),
        )
    }

    fun report(json: JSONObject) = Report(
        from = LocalDate.parse(json.getString("from_day")),
        to = LocalDate.parse(json.getString("to_day")),
        currency = json.getString("currency"),
        bookings = json.getInt("bookings"),
        confirmed = json.getInt("confirmed"),
        completed = json.getInt("completed"),
        noShows = json.getInt("no_shows"),
        cancelled = json.getInt("cancelled"),
        expired = json.getInt("expired"),
        revenueMinor = json.getLong("revenue_minor"),
        depositsMinor = json.getLong("deposits_minor"),
        noShowRate = json.doubleOrNull("no_show_rate"),
        occupancy = json.doubleOrNull("occupancy"),
        newCustomers = json.getInt("new_customers"),
        ratingAverage = json.doubleOrNull("rating_average"),
        reviews = json.getInt("reviews"),
        services = json.getJSONArray("services").map {
            ServiceReport(it.getInt("service_id"), it.getString("name"), it.getInt("bookings"), it.getInt("completed"), it.getLong("revenue_minor"))
        },
        resources = json.getJSONArray("resources").map {
            ResourceReport(
                it.getInt("resource_id"),
                it.getString("name"),
                it.getInt("bookings"),
                it.getInt("booked_minutes"),
                it.getInt("working_minutes"),
                it.doubleOrNull("occupancy"),
                it.optLong("revenue_minor"),
                it.optLong("commission_minor"),
            )
        },
        busyHours = (json.optJSONArray("busy_hours") ?: org.json.JSONArray()).map {
            BusyHour(it.getInt("weekday"), it.getInt("hour"), it.getInt("bookings"))
        },
        customersCame = json.optInt("customers_came"),
        returningCustomers = json.optInt("returning_customers"),
        onlineBookings = json.optInt("online_bookings"),
        panelBookings = json.optInt("panel_bookings"),
        averageTicketMinor = if (json.isNull("average_ticket_minor") || !json.has("average_ticket_minor")) null else json.getLong("average_ticket_minor"),
        averageLeadHours = if (json.isNull("average_lead_hours") || !json.has("average_lead_hours")) null else json.getDouble("average_lead_hours"),
        weekdays = json.optJSONArray("weekdays")?.let { a -> (0 until a.length()).map { a.getInt(it) } }.orEmpty(),
        cancelReasons = json.optJSONArray("cancel_reasons")?.map { ReasonCount(it.optString("reason"), it.getInt("count")) }.orEmpty(),
        categories = (json.optJSONArray("categories") ?: org.json.JSONArray()).map {
            com.fodorico.turnos.domain.CategoryReport(it.optString("category"), it.getInt("bookings"), it.getInt("completed"), it.getLong("revenue_minor"))
        },
        monthGoal = json.optJSONObject("month_goal")?.let {
            com.fodorico.turnos.domain.MonthGoal(java.time.LocalDate.parse(it.getString("month")), it.getLong("goal_minor"), it.getLong("revenue_minor"))
        },
        previous = json.optJSONObject("previous")?.let {
            com.fodorico.turnos.domain.PeriodTotals(
                java.time.LocalDate.parse(it.getString("from_day")),
                java.time.LocalDate.parse(it.getString("to_day")),
                it.getInt("bookings"),
                it.getInt("completed"),
                it.getInt("no_shows"),
                it.getInt("cancelled"),
                it.getLong("revenue_minor"),
            )
        },
        topCustomers = (json.optJSONArray("top_customers") ?: org.json.JSONArray()).map {
            com.fodorico.turnos.domain.TopCustomer(it.getInt("customer_id"), it.getString("name"), it.getInt("visits"), it.getLong("spent_minor"))
        },
    )

    fun activity(json: JSONObject) = ActivityEntry(
        id = json.getInt("id"),
        at = Instant.parse(json.getString("at")),
        action = json.getString("action"),
        userName = json.optString("user_name"),
        bookingId = if (json.isNull("booking_id")) null else json.getInt("booking_id"),
        customerName = json.optString("customer_name"),
        serviceName = json.optString("service_name"),
        bookingStartsAt = json.stringOrNull("booking_starts_at")?.let(Instant::parse),
        status = json.optString("status"),
        amountMinor = if (!json.has("amount_minor") || json.isNull("amount_minor")) null else json.getLong("amount_minor"),
        movedTo = json.stringOrNull("moved_to")?.let(Instant::parse),
    )

    fun staffMember(json: JSONObject) = StaffMember(
        id = json.getInt("id"),
        email = json.getString("email"),
        fullName = json.getString("full_name"),
        owner = json.getString("role") == "owner",
        active = json.getBoolean("is_active"),
        resourceId = if (!json.has("resource_id") || json.isNull("resource_id")) null else json.getInt("resource_id"),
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
        paidInFull = json.optBoolean("paid_in_full"),
        rest = json.optBoolean("rest"),
    )

    fun resourcePrices(json: JSONArray): List<ResourcePrice> =
        json.map { ResourcePrice(it.getInt("resource_id"), it.getLong("price_minor")) }
}
