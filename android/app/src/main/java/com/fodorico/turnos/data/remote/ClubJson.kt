package com.fodorico.turnos.data.remote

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
import com.fodorico.turnos.domain.QueueReport
import com.fodorico.turnos.domain.TeamPay
import com.fodorico.turnos.domain.WeekdayHours
import com.fodorico.turnos.domain.YearReport
import com.fodorico.turnos.domain.Charge
import com.fodorico.turnos.domain.ChargeKind
import com.fodorico.turnos.domain.ChargeReport
import com.fodorico.turnos.domain.ClockEntry
import com.fodorico.turnos.domain.ClockMonth
import com.fodorico.turnos.domain.ClockPerson
import com.fodorico.turnos.domain.CounterMethod
import com.fodorico.turnos.domain.Margin
import com.fodorico.turnos.domain.Membership
import com.fodorico.turnos.domain.NamedAmount
import com.fodorico.turnos.domain.OneUseLink
import com.fodorico.turnos.domain.OtherIncome
import com.fodorico.turnos.domain.Plan
import com.fodorico.turnos.domain.PlanInput
import com.fodorico.turnos.domain.PriceQuote
import com.fodorico.turnos.domain.PriceQuoteInput
import com.fodorico.turnos.domain.QuoteLine
import com.fodorico.turnos.domain.ShoppingItem
import com.fodorico.turnos.domain.Supply
import com.fodorico.turnos.domain.Todo
import org.json.JSONArray
import org.json.JSONObject
import java.time.Instant
import java.time.LocalDate
import java.time.OffsetDateTime

/** Reads and writes the JSON of plans, fees, links, supplies, quotes, the time clock and to-dos. */
object ClubJson {
    private fun JSONObject.instant(key: String): Instant = OffsetDateTime.parse(getString(key)).toInstant()

    private fun JSONObject.instantOrNull(key: String): Instant? = if (!has(key) || isNull(key)) null else instant(key)

    private fun JSONObject.dateOrNull(key: String): LocalDate? = if (!has(key) || isNull(key)) null else LocalDate.parse(getString(key))

    private fun JSONObject.intOrNull(key: String): Int? = if (!has(key) || isNull(key)) null else getInt(key)

    private fun JSONObject.text(key: String): String = if (!has(key) || isNull(key)) "" else getString(key)

    private inline fun <T> JSONArray.map(read: (JSONObject) -> T): List<T> = (0 until length()).map { read(getJSONObject(it)) }

    fun plan(json: JSONObject) = Plan(
        id = json.getInt("id"),
        name = json.getString("name"),
        description = json.text("description"),
        priceMinor = json.getLong("price_minor"),
        discountPercent = json.optInt("discount_percent"),
        includedPerMonth = json.optInt("included_per_month"),
        online = json.optBoolean("online"),
        active = json.optBoolean("is_active", true),
    )

    fun plans(json: JSONArray): List<Plan> = json.map(::plan)

    fun planBody(input: PlanInput): JSONObject = JSONObject()
        .put("name", input.name)
        .put("description", input.description)
        .put("price_minor", input.priceMinor)
        .put("discount_percent", input.discountPercent)
        .put("included_per_month", input.includedPerMonth)
        .put("online", input.online)

    fun membership(json: JSONObject) = Membership(
        id = json.getInt("id"),
        customerId = json.getInt("customer_id"),
        customerName = json.getString("customer_name"),
        planId = json.getInt("plan_id"),
        planName = json.getString("plan_name"),
        priceMinor = json.getLong("price_minor"),
        startedOn = LocalDate.parse(json.getString("started_on")),
        renewsOn = LocalDate.parse(json.getString("renews_on")),
        paused = json.optBoolean("paused"),
        ended = json.optBoolean("ended"),
        includedLeft = json.optInt("included_left"),
    )

    fun memberships(json: JSONArray): List<Membership> = json.map(::membership)

    fun charge(json: JSONObject) = Charge(
        id = json.getInt("id"),
        customerId = json.getInt("customer_id"),
        customerName = json.getString("customer_name"),
        bookingId = json.intOrNull("booking_id"),
        kind = ChargeKind.of(json.getString("kind")),
        amountMinor = json.getLong("amount_minor"),
        staffMinor = json.optLong("staff_minor"),
        paidAt = json.instantOrNull("paid_at"),
        waivedAt = json.instantOrNull("waived_at"),
        createdAt = json.instant("created_at"),
    )

    fun charges(json: JSONArray): List<Charge> = json.map(::charge)

    fun named(json: JSONArray): List<NamedAmount> = json.map { NamedAmount(it.getString("name"), it.getLong("amount_minor"), it.optInt("count")) }

    fun chargeReport(json: JSONObject) = ChargeReport(
        generatedMinor = json.getLong("generated_minor"),
        paidMinor = json.getLong("paid_minor"),
        pendingMinor = json.getLong("pending_minor"),
        waivedMinor = json.getLong("waived_minor"),
        count = json.getInt("count"),
        staff = named(json.getJSONArray("staff")),
    )

    fun otherIncome(json: JSONArray): List<OtherIncome> = json.map {
        OtherIncome(
            id = it.getInt("id"),
            customerId = it.intOrNull("customer_id"),
            kind = it.getString("kind"),
            amountMinor = it.getLong("amount_minor"),
            method = CounterMethod.from(it.getString("method")),
            note = it.text("note"),
            createdAt = it.instant("created_at"),
        )
    }

    fun link(json: JSONObject) = OneUseLink(
        id = json.getInt("id"),
        code = json.getString("code"),
        label = json.text("label"),
        serviceId = json.intOrNull("service_id"),
        usedAt = json.instantOrNull("used_at"),
        bookingId = json.intOrNull("booking_id"),
        createdAt = json.instant("created_at"),
    )

    fun links(json: JSONArray): List<OneUseLink> = json.map(::link)

    fun supplies(json: JSONArray): List<Supply> = json.map {
        Supply(it.getInt("product_id"), it.getString("name"), it.getInt("quantity"), it.optLong("cost_minor"))
    }

    fun suppliesBody(items: List<Pair<Int, Int>>): JSONObject = JSONObject().put(
        "items",
        JSONArray(items.map { (product, quantity) -> JSONObject().put("product_id", product).put("quantity", quantity) }),
    )

    fun margins(json: JSONArray): List<Margin> = json.map {
        Margin(it.getInt("service_id"), it.getString("name"), it.getLong("price_minor"), it.getLong("supplies_minor"), it.getLong("margin_minor"))
    }

    fun shopping(json: JSONArray): List<ShoppingItem> = json.map {
        ShoppingItem(
            it.getInt("product_id"), it.getString("name"), it.getInt("stock"), it.getInt("low_stock_at"),
            it.getInt("suggested"), it.text("supplier"), it.text("supplier_phone"),
        )
    }

    private fun line(json: JSONObject) = QuoteLine(json.intOrNull("service_id"), json.getString("name"), json.getLong("price_minor"))

    fun quote(json: JSONObject) = PriceQuote(
        id = json.getInt("id"),
        code = json.getString("code"),
        customerName = json.getString("customer_name"),
        phone = json.text("phone"),
        items = json.getJSONArray("items").map(::line),
        note = json.text("note"),
        validUntil = json.dateOrNull("valid_until"),
        createdAt = json.instant("created_at"),
        totalMinor = json.getLong("total_minor"),
    )

    fun quotes(json: JSONArray): List<PriceQuote> = json.map(::quote)

    fun quoteBody(input: PriceQuoteInput): JSONObject = JSONObject()
        .put("customer_name", input.customerName)
        .put("phone", input.phone)
        .put("items", JSONArray(input.items.map { JSONObject().put("service_id", it.serviceId ?: JSONObject.NULL).put("name", it.name).put("price_minor", it.priceMinor) }))
        .put("note", input.note)
        .put("valid_until", input.validUntil?.toString() ?: JSONObject.NULL)

    fun clockEntry(json: JSONObject) = ClockEntry(json.getInt("id"), json.getInt("user_id"), json.instant("in_at"), json.instantOrNull("out_at"))

    fun clockMonth(json: JSONObject) = ClockMonth(
        people = json.getJSONArray("people").map { ClockPerson(it.getInt("user_id"), it.getString("full_name"), it.getInt("minutes"), it.optBoolean("working")) },
        entries = json.getJSONArray("entries").map(::clockEntry),
    )

    fun todo(json: JSONObject) = Todo(
        id = json.getInt("id"),
        text = json.getString("text"),
        resourceId = json.intOrNull("resource_id"),
        dueOn = json.dateOrNull("due_on"),
        doneAt = json.instantOrNull("done_at"),
        createdAt = json.instant("created_at"),
        customerId = json.intOrNull("customer_id"),
    )

    fun todos(json: JSONArray): List<Todo> = json.map(::todo)
}

/** Reads the reports, the line's tools and the customer's club card. */
object ClubReportsJson {
    private fun JSONObject.instantOrNull(key: String): Instant? = if (!has(key) || isNull(key)) null else OffsetDateTime.parse(getString(key)).toInstant()

    private fun JSONObject.instant(key: String): Instant = OffsetDateTime.parse(getString(key)).toInstant()

    private fun JSONObject.longOrNull(key: String): Long? = if (!has(key) || isNull(key)) null else getLong(key)

    private inline fun <T> JSONArray.map(read: (JSONObject) -> T): List<T> = (0 until length()).map { read(getJSONObject(it)) }

    fun atRisk(json: JSONObject) = AtRisk(
        customers = json.getJSONArray("customers").map {
            AtRiskCustomer(
                it.getInt("customer_id"), it.getString("name"), it.optString("phone"), LocalDate.parse(it.getString("last_visit")),
                it.getInt("days_since"), it.getInt("usual_days"), it.getInt("visits"), it.getLong("average_minor"),
            )
        },
        revenueAtRiskMinor = json.getLong("revenue_at_risk_minor"),
    )

    fun rates(json: JSONArray): List<NoShowRate> = json.map { NoShowRate(it.getString("label"), it.getInt("total"), it.getInt("missed"), it.getDouble("rate")) }

    fun hours(json: JSONArray): List<HourAmount> = json.map { HourAmount(it.getInt("hour"), it.getLong("amount_minor"), it.getInt("count")) }

    fun weekdays(json: JSONArray): List<WeekdayHours> = json.map { WeekdayHours(it.getInt("weekday"), it.getDouble("free_hours"), it.getDouble("booked_hours")) }

    fun teamPay(json: JSONArray): List<TeamPay> = json.map {
        TeamPay(
            it.getInt("resource_id"), it.getString("name"), it.getDouble("hours_worked"), it.getLong("hourly_pay_minor"),
            it.getLong("chair_rent_minor"), it.getLong("revenue_minor"), it.longOrNull("revenue_per_hour_minor"), it.getLong("fees_minor"),
        )
    }

    fun outlook(json: JSONObject) = MonthOutlook(
        json.getString("month"), json.getLong("earned_minor"), json.getLong("booked_ahead_minor"), json.getLong("expenses_minor"),
        json.getLong("fixed_expenses_minor"), json.getLong("to_break_even_minor"), json.getLong("projected_minor"),
        json.getInt("members"), json.getLong("members_monthly_minor"),
    )

    fun year(json: JSONObject) = YearReport(
        json.getInt("year"),
        json.getString("currency"),
        json.getJSONArray("months").map {
            MonthTotals(it.getString("month"), it.getInt("bookings"), it.getInt("completed"), it.getLong("revenue_minor"), it.getLong("expenses_minor"), it.getInt("new_customers"))
        },
    )

    fun queueReport(json: JSONObject) = QueueReport(
        json.getInt("joined"), json.getInt("attended"), json.getInt("left"), json.getInt("preferential"),
        if (json.isNull("average_wait_minutes")) null else json.getDouble("average_wait_minutes"),
    )

    fun freeNow(json: JSONArray): List<FreeNow> = json.map { FreeNow(it.getInt("resource_id"), it.getString("name"), it.instantOrNull("next_at")) }

    fun slots(json: JSONArray): List<FoundSlot> = json.map { FoundSlot(it.instant("starts_at"), it.getInt("resource_id"), it.getString("resource_name")) }

    fun formula(json: JSONObject) = Formula(json.getInt("id"), json.getString("text"), json.instant("created_at"))

    fun file(json: JSONObject) = CustomerFile(json.getInt("id"), json.getString("name"), json.getString("content_type"), json.instant("created_at"))

    fun club(json: JSONObject) = CustomerClub(
        membership = if (json.isNull("membership")) null else ClubJson.membership(json.getJSONObject("membership")),
        debtMinor = json.getLong("debt_minor"),
        charges = ClubJson.charges(json.getJSONArray("charges")),
        formulas = json.getJSONArray("formulas").map(::formula),
        files = json.getJSONArray("files").map(::file),
    )
}
