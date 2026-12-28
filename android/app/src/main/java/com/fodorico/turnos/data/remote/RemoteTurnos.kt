package com.fodorico.turnos.data.remote

import com.fodorico.turnos.data.MorePanel
import com.fodorico.turnos.data.ToolboxPanel
import com.fodorico.turnos.data.GrowthPanel
import com.fodorico.turnos.data.FlowsPanel
import com.fodorico.turnos.data.VisitBooker
import com.fodorico.turnos.data.OfficePanel
import com.fodorico.turnos.data.ClubPanel
import com.fodorico.turnos.data.Booker
import com.fodorico.turnos.data.Panel
import com.fodorico.turnos.domain.FaqItem
import com.fodorico.turnos.domain.MembershipPlanItem
import com.fodorico.turnos.domain.PopularHour
import com.fodorico.turnos.domain.QueueEntryItem
import com.fodorico.turnos.domain.ClubFlags
import com.fodorico.turnos.domain.ActivityEntry
import com.fodorico.turnos.domain.CounterPayment
import com.fodorico.turnos.domain.ResourcePrice
import com.fodorico.turnos.domain.ReviewItem
import com.fodorico.turnos.domain.ReviewReason
import com.fodorico.turnos.domain.CounterMethod
import com.fodorico.turnos.domain.CashCount
import com.fodorico.turnos.domain.CashDay
import com.fodorico.turnos.domain.Receipt
import com.fodorico.turnos.domain.PriceRuleInput
import com.fodorico.turnos.domain.PriceRule
import com.fodorico.turnos.domain.Extra
import com.fodorico.turnos.domain.Account
import com.fodorico.turnos.domain.Block
import com.fodorico.turnos.domain.Booking
import com.fodorico.turnos.domain.BookingCodes
import com.fodorico.turnos.domain.Campaign
import com.fodorico.turnos.domain.Coupon
import com.fodorico.turnos.domain.CouponInput
import com.fodorico.turnos.domain.GiftCard
import com.fodorico.turnos.domain.OwnedPackage
import com.fodorico.turnos.domain.PackageInput
import com.fodorico.turnos.domain.Quote
import com.fodorico.turnos.domain.SalesPackage
import com.fodorico.turnos.domain.BookingStatus
import com.fodorico.turnos.domain.Business
import com.fodorico.turnos.domain.BusinessSettings
import com.fodorico.turnos.domain.CustomerCard
import com.fodorico.turnos.domain.CustomerInput
import com.fodorico.turnos.domain.CustomerUpdate
import com.fodorico.turnos.domain.HoursRange
import com.fodorico.turnos.domain.Message
import com.fodorico.turnos.domain.Report
import com.fodorico.turnos.domain.Review
import com.fodorico.turnos.domain.UpcomingBirthday
import com.fodorico.turnos.domain.SpecialDay
import com.fodorico.turnos.domain.SpecialRange
import com.fodorico.turnos.domain.StaffMember
import com.fodorico.turnos.domain.WaitlistEntry
import com.fodorico.turnos.domain.WeeklySeries
import com.fodorico.turnos.domain.MockPayment
import com.fodorico.turnos.domain.MyBooking
import com.fodorico.turnos.domain.ExploreBusiness
import com.fodorico.turnos.domain.QueuePlace
import com.fodorico.turnos.domain.Results
import com.fodorico.turnos.domain.Expense
import com.fodorico.turnos.domain.ProductSale
import com.fodorico.turnos.domain.Product
import com.fodorico.turnos.domain.NewBooking
import com.fodorico.turnos.domain.PublicBusiness
import com.fodorico.turnos.domain.Resource
import com.fodorico.turnos.domain.Service
import com.fodorico.turnos.domain.ServiceInput
import com.fodorico.turnos.domain.Slot
import org.json.JSONArray
import org.json.JSONObject
import java.net.URLEncoder
import java.time.Instant
import java.time.LocalDate

private fun encode(value: String): String = URLEncoder.encode(value, Charsets.UTF_8)

/** The customer's side, against a Turnos server; needs no account. */
class RemoteBooker(private val api: ApiClient) : Booker, VisitBooker by RemoteVisit(api) {
    override suspend fun availabilityFor(slug: String, serviceId: Int, day: LocalDate, resourceId: Int?, seats: Int, extraIds: List<Int>, variant: Int?): List<Slot> {
        if (variant == null) return availability(slug, serviceId, day, resourceId, seats, extraIds)
        val resource = resourceId?.let { "&resource_id=$it" }.orEmpty()
        val people = if (seats > 1) "&seats=$seats" else ""
        val extras = extraIds.joinToString("") { "&extra_ids=$it" }
        val path = "/api/public/businesses/${encode(slug)}/availability?service_id=$serviceId&day=$day$resource$people$extras&variant=$variant"
        return TurnosJson.slots(api.get(path) as JSONObject)
    }

    override suspend fun requestTime(slug: String, serviceId: Int, day: LocalDate, part: String, note: String, customer: CustomerInput) {
        val body = JSONObject().put("service_id", serviceId).put("day", day.toString()).put("part_of_day", part).put("note", note)
            .put("customer", TurnosJson.customerJson(customer))
        api.post("/api/public/businesses/${encode(slug)}/requests", body)
    }

    override suspend fun explore(query: String, kind: String, city: String): List<ExploreBusiness> =
        TurnosJson.explore(api.get("/api/public/explore?q=${encode(query)}&kind=${encode(kind)}&city=${encode(city)}") as JSONArray)

    override suspend fun toggleEarlier(token: String): MyBooking =
        TurnosJson.myBooking(api.post("/api/public/bookings/${encode(token)}/earlier") as JSONObject)

    override suspend fun tip(token: String, amountMinor: Long): MyBooking =
        TurnosJson.myBooking(api.post("/api/public/bookings/${encode(token)}/tip", JSONObject().put("amount_minor", amountMinor)) as JSONObject)

    override suspend fun forget(token: String): MyBooking =
        TurnosJson.myBooking(api.post("/api/public/bookings/${encode(token)}/forget") as JSONObject)

    override suspend fun joinQueue(slug: String, name: String, phone: String, preferential: Boolean): String =
        (api.post("/api/public/businesses/${encode(slug)}/queue", JSONObject().put("name", name).put("phone", phone).put("preferential", preferential)) as JSONObject).getString("token")

    override suspend fun plans(slug: String): List<MembershipPlanItem> =
        TurnosJson.plans(api.get("/api/public/businesses/${encode(slug)}/plans") as JSONArray)

    override suspend fun joinPlan(slug: String, planId: Int, customer: CustomerInput): String =
        (api.post("/api/public/businesses/${encode(slug)}/plans/$planId/join", JSONObject().put("customer", TurnosJson.customerJson(customer))) as JSONObject).getString("plan_name")

    override suspend fun popularTimes(slug: String): List<PopularHour> =
        TurnosJson.popularTimes(api.get("/api/public/businesses/${encode(slug)}/popular-times") as JSONArray)

    override suspend fun onTheWay(token: String): MyBooking =
        TurnosJson.myBooking(api.post("/api/public/bookings/${encode(token)}/on-the-way") as JSONObject)

    override suspend fun myData(token: String): String =
        (api.get("/api/public/bookings/${encode(token)}/my-data") as JSONObject).toString(2)

    override suspend fun queuePlace(token: String): QueuePlace =
        TurnosJson.queuePlace(api.get("/api/public/queue/${encode(token)}") as JSONObject)

    override suspend fun leaveQueue(token: String): QueuePlace =
        TurnosJson.queuePlace(api.post("/api/public/queue/${encode(token)}/leave") as JSONObject)

    override suspend fun business(slug: String): PublicBusiness =
        TurnosJson.publicBusiness(api.get("/api/public/businesses/${encode(slug)}") as JSONObject)

    override suspend fun availability(slug: String, serviceId: Int, day: LocalDate, resourceId: Int?, seats: Int, extraIds: List<Int>): List<Slot> {
        val resource = resourceId?.let { "&resource_id=$it" }.orEmpty()
        val people = if (seats > 1) "&seats=$seats" else ""
        val extras = extraIds.joinToString("") { "&extra_ids=$it" }
        val path = "/api/public/businesses/${encode(slug)}/availability?service_id=$serviceId&day=$day$resource$people$extras"
        return TurnosJson.slots(api.get(path) as JSONObject)
    }

    override suspend fun soonest(slug: String): Map<Int, Instant> =
        TurnosJson.soonest(api.get("/api/public/businesses/${encode(slug)}/soonest") as JSONArray)

    override suspend fun freeDays(slug: String, serviceId: Int, from: LocalDate, count: Int, resourceId: Int?, seats: Int, extraIds: List<Int>): Map<LocalDate, Int> {
        val resource = resourceId?.let { "&resource_id=$it" }.orEmpty()
        val people = if (seats > 1) "&seats=$seats" else ""
        val extras = extraIds.joinToString("") { "&extra_ids=$it" }
        val path = "/api/public/businesses/${encode(slug)}/days?service_id=$serviceId&from_day=$from&days=${count.coerceIn(1, 31)}$resource$people$extras"
        return TurnosJson.freeDays(api.get(path) as JSONObject)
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
    ): NewBooking {
        val body = JSONObject()
            .put("service_id", serviceId)
            .put("starts_at", startsAt.toString())
            .put("customer", TurnosJson.customerJson(customer))
            .put("note", note)
            .put("answers", JSONArray(answers))
        resourceId?.let { body.put("resource_id", it) }
        TurnosJson.putCodes(body, codes)
        if (seats > 1) body.put("seats", seats)
        if (extraIds.isNotEmpty()) body.put("extra_ids", JSONArray(extraIds))
        if (payInFull) body.put("pay_in_full", true)
        val json = api.post("/api/public/businesses/${encode(slug)}/bookings", body) as JSONObject
        return NewBooking(json.getString("manage_token"), TurnosJson.myBooking(json))
    }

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
    ): Quote {
        val body = TurnosJson.putCodes(JSONObject().put("service_id", serviceId).put("seats", seats), BookingCodes(coupon, giftCard))
        resourceId?.let { body.put("resource_id", it) }
        if (extraIds.isNotEmpty()) body.put("extra_ids", JSONArray(extraIds))
        startsAt?.let { body.put("starts_at", it.toString()) }
        if (payInFull) body.put("pay_in_full", true)
        return TurnosJson.quote(api.post("/api/public/businesses/${encode(slug)}/quote", body) as JSONObject)
    }

    override suspend fun payRest(token: String): MyBooking =
        TurnosJson.myBooking(api.post("/api/public/bookings/${encode(token)}/pay-rest") as JSONObject)

    override suspend fun receipt(token: String): Receipt =
        TurnosJson.receipt(api.get("/api/public/bookings/${encode(token)}/receipt") as JSONObject)

    override suspend fun myBooking(token: String): MyBooking =
        TurnosJson.myBooking(api.get("/api/public/bookings/${encode(token)}") as JSONObject)

    override suspend fun redeemMyPoints(token: String): MyBooking =
        TurnosJson.myBooking(api.post("/api/public/bookings/${encode(token)}/points", JSONObject()) as JSONObject)

    override suspend fun review(token: String, rating: Int, comment: String, nps: Int?): MyBooking {
        val body = JSONObject().put("rating", rating).put("comment", comment)
        nps?.let { body.put("nps", it) }
        return TurnosJson.myBooking(api.post("/api/public/bookings/${encode(token)}/review", body) as JSONObject)
    }

    override suspend fun answerProposal(token: String, accept: Boolean): MyBooking =
        TurnosJson.myBooking(
            api.post("/api/public/bookings/${encode(token)}/proposal", JSONObject().put("accept", accept)) as JSONObject,
        )

    override suspend fun confirmAttendance(token: String): MyBooking =
        TurnosJson.myBooking(api.post("/api/public/bookings/${encode(token)}/attend") as JSONObject)

    override suspend fun arrive(token: String): MyBooking =
        TurnosJson.myBooking(api.post("/api/public/bookings/${encode(token)}/arrive") as JSONObject)

    override suspend fun joinWaitlist(slug: String, serviceId: Int, day: LocalDate, customer: CustomerInput, resourceId: Int?, fromHour: Int?, untilHour: Int?) {
        val body = JSONObject()
            .put("service_id", serviceId)
            .put("day", day.toString())
            .put("customer", TurnosJson.customerJson(customer))
        resourceId?.let { body.put("resource_id", it) }
        fromHour?.let { body.put("from_hour", it) }
        untilHour?.let { body.put("until_hour", it) }
        api.post("/api/public/businesses/${encode(slug)}/waitlist", body)
    }

    override suspend fun cancel(token: String, reason: String): MyBooking {
        val body = if (reason.isBlank()) null else JSONObject().put("reason", reason.trim())
        return TurnosJson.myBooking(api.post("/api/public/bookings/${encode(token)}/cancel", body) as JSONObject)
    }

    override suspend fun move(token: String, startsAt: Instant, resourceId: Int?): MyBooking {
        val body = JSONObject().put("starts_at", startsAt.toString())
        resourceId?.let { body.put("resource_id", it) }
        return TurnosJson.myBooking(api.post("/api/public/bookings/${encode(token)}/move", body) as JSONObject)
    }

    override suspend fun pay(token: String): MyBooking =
        TurnosJson.myBooking(api.post("/api/public/bookings/${encode(token)}/pay") as JSONObject)

    override suspend fun mockPayment(reference: String): MockPayment =
        TurnosJson.mockPayment(api.get("/api/payments/mock/${encode(reference)}") as JSONObject)

    override suspend fun completeMockPayment(reference: String, approved: Boolean): MockPayment =
        TurnosJson.mockPayment(
            api.post("/api/payments/mock/${encode(reference)}", JSONObject().put("approved", approved)) as JSONObject,
        )
}

/** The business's side, with the owner's session [token]. */
class RemotePanel(private val api: ApiClient, private val token: String) : Panel, ClubPanel by RemoteClub(api, token), OfficePanel by RemoteOffice(api, token), MorePanel by RemoteMore(api, token), ToolboxPanel by RemoteToolbox(api, token), GrowthPanel by RemoteGrowth(api, token), FlowsPanel by RemoteFlows(api, token) {
    override suspend fun startVisit(bookingId: Int): Booking =
        TurnosJson.booking(api.post("/api/bookings/$bookingId/start", null, token) as JSONObject)

    override suspend fun finishVisit(bookingId: Int): Booking =
        TurnosJson.booking(api.post("/api/bookings/$bookingId/finish", null, token) as JSONObject)

    override suspend fun callIn(bookingId: Int) {
        api.post("/api/bookings/$bookingId/call", null, token)
    }

    override suspend fun askConfirm(day: LocalDate): Int =
        (api.post("/api/bookings/ask-confirm", JSONObject().put("day", day.toString()), token) as JSONObject).getInt("sent")

    override suspend fun tomorrowToTeam(): Int = (api.post("/api/team/tomorrow", null, token) as JSONObject).getInt("sent")

    override suspend fun queueToday(): List<QueueEntryItem> = TurnosJson.queueEntries(api.get("/api/queue", token) as JSONArray)

    override suspend fun queueCallNext() {
        api.post("/api/queue-tools/next", null, token)
    }

    override suspend fun clubFlags(): ClubFlags = TurnosJson.clubFlags(api.get("/api/club/flags", token) as JSONObject)

    private var cached: Business? = null

    override suspend fun business(): Business =
        TurnosJson.business(api.get("/api/business", token) as JSONObject).also { cached = it }

    override suspend fun updateBusiness(settings: BusinessSettings): Business =
        TurnosJson.business(api.patch("/api/business", TurnosJson.settingsJson(settings), token) as JSONObject).also { cached = it }

    override suspend fun saveFaq(items: List<FaqItem>): Business =
        TurnosJson.business(api.patch("/api/business", JSONObject().put("faq", TurnosJson.faqJson(items)), token) as JSONObject).also { cached = it }

    override suspend fun setOnlinePaused(paused: Boolean): Business =
        TurnosJson.business(api.patch("/api/business", JSONObject().put("online_paused", paused), token) as JSONObject).also { cached = it }

    override suspend fun closures(): List<Block> = TurnosJson.blocks(api.get("/api/business/closures", token) as JSONArray)

    override suspend fun addClosure(startsAt: Instant, endsAt: Instant, reason: String): Block =
        TurnosJson.block(api.post("/api/business/closures", TurnosJson.blockJson(startsAt, endsAt, reason), token) as JSONObject)

    override suspend fun deleteClosure(id: Int) {
        api.delete("/api/business/closures/$id", token)
    }

    override suspend fun timeOff(resourceId: Int): List<Block> =
        TurnosJson.blocks(api.get("/api/resources/$resourceId/time-off", token) as JSONArray)

    override suspend fun addTimeOff(resourceId: Int, startsAt: Instant, endsAt: Instant, reason: String): Block =
        TurnosJson.block(api.post("/api/resources/$resourceId/time-off", TurnosJson.blockJson(startsAt, endsAt, reason), token) as JSONObject)

    override suspend fun deleteTimeOff(resourceId: Int, id: Int) {
        api.delete("/api/resources/$resourceId/time-off/$id", token)
    }

    override suspend fun specialDays(resourceId: Int): List<SpecialDay> =
        TurnosJson.specialDays(api.get("/api/resources/$resourceId/special-days", token) as JSONArray)

    override suspend fun setSpecialDay(resourceId: Int, day: LocalDate, hours: List<SpecialRange>): List<SpecialDay> =
        TurnosJson.specialDays(api.put("/api/resources/$resourceId/special-days/$day", TurnosJson.specialDayJson(hours), token) as JSONArray)

    override suspend fun reviewBookings(): List<ReviewItem> {
        val json = api.get("/api/bookings/review", token) as JSONArray
        return (0 until json.length()).map { i ->
            val item = json.getJSONObject(i)
            ReviewItem(ReviewReason.of(item.getString("reason")), TurnosJson.booking(item.getJSONObject("booking")))
        }
    }

    override suspend fun searchBookings(text: String): List<Booking> {
        val json = api.get("/api/bookings/search?q=${encode(text.trim())}", token) as JSONArray
        return (0 until json.length()).map { TurnosJson.booking(json.getJSONObject(it)) }
    }

    override suspend fun dayNote(day: LocalDate): String =
        (api.get("/api/days/notes?from=$day&to=$day", token) as JSONArray).let { if (it.length() > 0) it.getJSONObject(0).optString("body") else "" }

    override suspend fun saveDayNote(day: LocalDate, body: String): String =
        (api.put("/api/days/$day/note", JSONObject().put("body", body.trim()), token) as JSONObject).optString("body")

    override suspend fun sendDayNotice(day: LocalDate, body: String): Int =
        (api.post("/api/days/$day/notice", JSONObject().put("body", body.trim()), token) as JSONObject).getInt("recipients")

    override suspend fun completePast(day: LocalDate): Int =
        (api.post("/api/days/$day/complete-past", JSONObject(), token) as JSONObject).getInt("completed")

    override suspend fun bookings(day: LocalDate): List<Booking> {
        val zone = (cached ?: business()).timezone
        val from = day.atStartOfDay(zone).toInstant()
        val to = day.plusDays(1).atStartOfDay(zone).toInstant()
        val json = api.get("/api/bookings?from=${encode(from.toString())}&to=${encode(to.toString())}", token) as JSONArray
        return (0 until json.length()).map { TurnosJson.booking(json.getJSONObject(it)) }
    }

    override suspend fun setStaffNote(id: Int, note: String): Booking =
        TurnosJson.booking(api.put("/api/bookings/$id/staff-note", JSONObject().put("note", note), token) as JSONObject)

    override suspend fun setStatus(id: Int, status: BookingStatus, depositPaid: Boolean?, refundDue: Boolean?, cancelReason: String): Booking {
        val body = JSONObject().put("status", status.api)
        if (cancelReason.isNotBlank()) body.put("cancel_reason", cancelReason.trim())
        depositPaid?.let { body.put("deposit_paid", it) }
        refundDue?.let { body.put("refund_due", it) }
        return TurnosJson.booking(api.post("/api/bookings/$id/status", body, token) as JSONObject)
    }

    override suspend fun book(serviceId: Int, resourceId: Int, startsAt: Instant, customer: CustomerInput, note: String, seats: Int, extraIds: List<Int>): Booking {
        val body = JSONObject()
            .put("service_id", serviceId)
            .put("resource_id", resourceId)
            .put("starts_at", startsAt.toString())
            .put("customer", TurnosJson.customerJson(customer))
            .put("note", note)
            .put("seats", seats)
        if (extraIds.isNotEmpty()) body.put("extra_ids", JSONArray(extraIds))
        return TurnosJson.booking(api.post("/api/bookings", body, token) as JSONObject)
    }

    override suspend fun bookWeekly(
        serviceId: Int,
        resourceId: Int,
        startsAt: Instant,
        customer: CustomerInput,
        note: String,
        count: Int,
        everyWeeks: Int,
    ): WeeklySeries {
        val body = JSONObject()
            .put("service_id", serviceId)
            .put("resource_id", resourceId)
            .put("starts_at", startsAt.toString())
            .put("customer", TurnosJson.customerJson(customer))
            .put("note", note)
            .put("count", count)
            .put("every_weeks", everyWeeks)
        return TurnosJson.weeklySeries(api.post("/api/bookings/recurring", body, token) as JSONObject)
    }

    override suspend fun cancelSeries(bookingId: Int): Int =
        (api.post("/api/bookings/$bookingId/series/cancel", token = token) as JSONObject).getInt("cancelled")

    override suspend fun move(id: Int, startsAt: Instant, resourceId: Int?): Booking {
        val body = JSONObject().put("starts_at", startsAt.toString())
        resourceId?.let { body.put("resource_id", it) }
        return TurnosJson.booking(api.post("/api/bookings/$id/move", body, token) as JSONObject)
    }

    override suspend fun customers(search: String, tag: String?, inactiveDays: Int?): List<CustomerCard> {
        val query = buildList {
            if (search.isNotBlank()) add("search=${encode(search.trim())}")
            tag?.let { add("tag=${encode(it)}") }
            inactiveDays?.let { add("inactive_days=$it") }
        }.joinToString("&")
        val json = api.get("/api/customers" + if (query.isEmpty()) "" else "?$query", token) as JSONArray
        return (0 until json.length()).map { TurnosJson.customerCard(json.getJSONObject(it)) }
    }

    override suspend fun customer(id: Int): CustomerCard =
        TurnosJson.customerCard(api.get("/api/customers/$id", token) as JSONObject)

    override suspend fun updateCustomer(id: Int, update: CustomerUpdate): CustomerCard =
        TurnosJson.customerCard(api.patch("/api/customers/$id", TurnosJson.customerUpdateJson(update), token) as JSONObject)

    override suspend fun reviews(): List<Review> = TurnosJson.reviews(api.get("/api/reviews", token) as JSONArray)

    override suspend fun setReviewHidden(id: Int, hidden: Boolean): List<Review> =
        TurnosJson.reviews(api.patch("/api/reviews/$id", JSONObject().put("hidden", hidden), token) as JSONArray)

    override suspend fun replyToReview(id: Int, reply: String): List<Review> =
        TurnosJson.reviews(api.patch("/api/reviews/$id", JSONObject().put("reply", reply), token) as JSONArray)

    override suspend fun report(from: LocalDate, to: LocalDate): Report =
        TurnosJson.report(api.get("/api/reports?from=$from&to=$to", token) as JSONObject)

    override suspend fun staff(): List<StaffMember> {
        val json = api.get("/api/staff", token) as JSONArray
        return (0 until json.length()).map { TurnosJson.staffMember(json.getJSONObject(it)) }
    }

    override suspend fun addStaff(email: String, fullName: String, password: String): StaffMember {
        val body = JSONObject().put("email", email).put("full_name", fullName).put("password", password)
        return TurnosJson.staffMember(api.post("/api/staff", body, token) as JSONObject)
    }

    override suspend fun setStaffActive(id: Int, active: Boolean): StaffMember =
        TurnosJson.staffMember(api.patch("/api/staff/$id", JSONObject().put("is_active", active), token) as JSONObject)

    override suspend fun resourcePrices(serviceId: Int): List<ResourcePrice> =
        TurnosJson.resourcePrices(api.get("/api/services/$serviceId/resource-prices", token) as JSONArray)

    override suspend fun setResourcePrices(serviceId: Int, prices: List<ResourcePrice>): List<ResourcePrice> {
        val list = JSONArray(prices.map { JSONObject().put("resource_id", it.resourceId).put("price_minor", it.priceMinor) })
        return TurnosJson.resourcePrices(api.put("/api/services/$serviceId/resource-prices", JSONObject().put("prices", list), token) as JSONArray)
    }

    override suspend fun extras(serviceId: Int): List<Extra> =
        TurnosJson.extras(api.get("/api/services/$serviceId/extras", token) as JSONArray)

    override suspend fun createExtra(serviceId: Int, name: String, priceMinor: Long, minutes: Int): Extra {
        val body = JSONObject().put("name", name).put("price_minor", priceMinor).put("minutes", minutes)
        return TurnosJson.extra(api.post("/api/services/$serviceId/extras", body, token) as JSONObject)
    }

    override suspend fun setExtraActive(id: Int, active: Boolean): Extra =
        TurnosJson.extra(api.patch("/api/extras/$id", JSONObject().put("is_active", active), token) as JSONObject)

    override suspend fun counterPayments(bookingId: Int): List<CounterPayment> =
        TurnosJson.counterPayments(api.get("/api/bookings/$bookingId/counter-payments", token) as JSONArray)

    override suspend fun takePayment(bookingId: Int, method: CounterMethod, amountMinor: Long, tipMinor: Long, note: String): CounterPayment {
        val body = JSONObject().put("method", method.api).put("amount_minor", amountMinor).put("tip_minor", tipMinor).put("note", note)
        return TurnosJson.counterPayment(api.post("/api/bookings/$bookingId/counter-payments", body, token) as JSONObject)
    }

    override suspend fun deleteCounterPayment(id: Int) {
        api.delete("/api/counter-payments/$id", token)
    }

    override suspend fun cash(day: LocalDate): CashDay =
        TurnosJson.cashDay(api.get("/api/cash?day=$day", token) as JSONObject)

    override suspend fun cashCount(day: LocalDate): CashCount =
        TurnosJson.cashCount(api.get("/api/cash/count?day=$day", token) as JSONObject)

    override suspend fun saveCashCount(day: LocalDate, openingMinor: Long, countedMinor: Long, note: String): CashCount {
        val body = JSONObject().put("opening_minor", openingMinor).put("counted_minor", countedMinor).put("note", note.trim())
        return TurnosJson.cashCount(api.put("/api/cash/count?day=$day", body, token) as JSONObject)
    }

    override suspend fun products(): List<Product> =
        TurnosJson.products(api.get("/api/products", token) as JSONArray)

    override suspend fun createProduct(name: String, priceMinor: Long, stock: Int?): Product {
        val body = JSONObject().put("name", name).put("price_minor", priceMinor).put("stock", stock ?: JSONObject.NULL)
        return TurnosJson.product(api.post("/api/products", body, token) as JSONObject)
    }

    override suspend fun updateProduct(id: Int, name: String?, priceMinor: Long?, stock: Int?, trackStock: Boolean?, active: Boolean?): Product {
        val body = JSONObject()
        name?.let { body.put("name", it) }
        priceMinor?.let { body.put("price_minor", it) }
        stock?.let { body.put("stock", it) }
        trackStock?.let { body.put("track_stock", it) }
        active?.let { body.put("is_active", it) }
        return TurnosJson.product(api.patch("/api/products/$id", body, token) as JSONObject)
    }

    override suspend fun sellProduct(productId: Int, quantity: Int, method: CounterMethod, bookingId: Int?): ProductSale {
        val body = JSONObject().put("product_id", productId).put("quantity", quantity).put("method", method.api)
        bookingId?.let { body.put("booking_id", it) }
        return TurnosJson.productSale(api.post("/api/product-sales", body, token) as JSONObject)
    }

    override suspend fun undoSale(id: Int) {
        api.delete("/api/product-sales/$id", token)
    }

    override suspend fun birthdays(days: Int): List<UpcomingBirthday> =
        TurnosJson.birthdays(api.get("/api/customers/birthdays?days=$days", token) as JSONArray)

    override suspend fun expenses(from: LocalDate, to: LocalDate): List<Expense> =
        TurnosJson.expenses(api.get("/api/expenses?from=$from&to=$to", token) as JSONArray)

    override suspend fun addExpense(day: LocalDate, category: String, description: String, amountMinor: Long, method: CounterMethod): Expense {
        val body = JSONObject().put("day", day.toString()).put("category", category).put("description", description)
            .put("amount_minor", amountMinor).put("method", method.api)
        return TurnosJson.expense(api.post("/api/expenses", body, token) as JSONObject)
    }

    override suspend fun deleteExpense(id: Int) {
        api.delete("/api/expenses/$id", token)
    }

    override suspend fun results(from: LocalDate, to: LocalDate): Results =
        TurnosJson.results(api.get("/api/results?from=$from&to=$to", token) as JSONObject)

    override suspend fun receipt(bookingId: Int): Receipt =
        TurnosJson.receipt(api.get("/api/bookings/$bookingId/receipt", token) as JSONObject)

    override suspend fun priceRules(): List<PriceRule> =
        TurnosJson.priceRules(api.get("/api/price-rules", token) as JSONArray)

    override suspend fun createPriceRule(input: PriceRuleInput): PriceRule =
        TurnosJson.priceRule(api.post("/api/price-rules", TurnosJson.priceRuleJson(input), token) as JSONObject)

    override suspend fun setPriceRuleActive(id: Int, active: Boolean): PriceRule =
        TurnosJson.priceRule(api.patch("/api/price-rules/$id", JSONObject().put("is_active", active), token) as JSONObject)

    override suspend fun linkStaff(id: Int, resourceId: Int?): StaffMember =
        TurnosJson.staffMember(api.patch("/api/staff/$id", JSONObject().put("resource_id", resourceId ?: JSONObject.NULL), token) as JSONObject)

    override suspend fun myResourceId(): Int? {
        val me = api.get("/api/auth/me", token) as JSONObject
        return if (!me.has("resource_id") || me.isNull("resource_id")) null else me.getInt("resource_id")
    }

    override suspend fun setResourceCommission(id: Int, percent: Int): Resource =
        TurnosJson.resource(api.patch("/api/resources/$id", JSONObject().put("commission_percent", percent), token) as JSONObject)

    override suspend fun setResourceBio(id: Int, bio: String): Resource =
        TurnosJson.resource(api.patch("/api/resources/$id", JSONObject().put("bio", bio.trim()), token) as JSONObject)

    override suspend fun calendarUrl(): String = (api.get("/api/business/calendar", token) as JSONObject).getString("url")

    override suspend fun rotateCalendar(): String = (api.post("/api/business/calendar/rotate", token = token) as JSONObject).getString("url")

    override suspend fun messages(): List<Message> =
        TurnosJson.messages(api.get("/api/notifications", token) as JSONArray)

    override suspend fun waitlist(): List<WaitlistEntry> =
        TurnosJson.waitlist(api.get("/api/waitlist", token) as JSONArray)

    override suspend fun deleteWaitlistEntry(id: Int) {
        api.delete("/api/waitlist/$id", token)
    }

    override suspend fun services(): List<Service> {
        val json = api.get("/api/services", token) as JSONArray
        return (0 until json.length()).map { TurnosJson.service(json.getJSONObject(it)) }
    }

    override suspend fun duplicateService(id: Int): Service =
        TurnosJson.service(api.post("/api/services/$id/duplicate", JSONObject(), token) as JSONObject)

    override suspend fun createService(input: ServiceInput): Service =
        TurnosJson.service(api.post("/api/services", TurnosJson.serviceJson(input), token) as JSONObject)

    override suspend fun updateService(id: Int, input: ServiceInput): Service {
        val body = TurnosJson.serviceJson(input).put("is_active", input.active)
        return TurnosJson.service(api.patch("/api/services/$id", body, token) as JSONObject)
    }

    override suspend fun resources(): List<Resource> {
        val json = api.get("/api/resources", token) as JSONArray
        return (0 until json.length()).map { TurnosJson.resource(json.getJSONObject(it)) }
    }

    override suspend fun createResource(name: String, kind: String): Resource =
        TurnosJson.resource(api.post("/api/resources", JSONObject().put("name", name).put("kind", kind), token) as JSONObject)

    override suspend fun setResourceActive(id: Int, active: Boolean): Resource =
        TurnosJson.resource(api.patch("/api/resources/$id", JSONObject().put("is_active", active), token) as JSONObject)

    override suspend fun replaceHours(id: Int, hours: List<HoursRange>): Resource =
        TurnosJson.resource(api.put("/api/resources/$id/hours", TurnosJson.hoursJson(hours), token) as JSONObject)

    override suspend fun giveReward(customerId: Int): CustomerCard =
        TurnosJson.customerCard(api.post("/api/customers/$customerId/reward", token = token) as JSONObject)

    override suspend fun campaignAudience(tag: String?, inactiveDays: Int?): Int =
        (api.post("/api/campaigns/audience", TurnosJson.audienceJson(tag, inactiveDays), token) as JSONObject).getInt("recipients")

    override suspend fun sendCampaign(body: String, tag: String?, inactiveDays: Int?): Campaign {
        val json = TurnosJson.audienceJson(tag, inactiveDays).put("body", body)
        return TurnosJson.campaign(api.post("/api/campaigns", json, token) as JSONObject)
    }

    override suspend fun campaigns(): List<Campaign> = TurnosJson.campaigns(api.get("/api/campaigns", token) as JSONArray)

    override suspend fun exportCustomers(): String = api.getText("/api/customers/export.csv", token)

    override suspend fun activity(from: LocalDate, to: LocalDate): List<ActivityEntry> {
        val json = api.get("/api/activity?from=$from&to=$to", token) as JSONArray
        return (0 until json.length()).map { TurnosJson.activity(json.getJSONObject(it)) }
    }

    override suspend fun exportCash(from: LocalDate, to: LocalDate): String = api.getText("/api/cash/export.csv?from=$from&to=$to", token)

    override suspend fun coupons(): List<Coupon> = TurnosJson.coupons(api.get("/api/coupons", token) as JSONArray)

    override suspend fun createCoupon(input: CouponInput): Coupon =
        TurnosJson.coupon(api.post("/api/coupons", TurnosJson.couponJson(input), token) as JSONObject)

    override suspend fun setCouponActive(id: Int, active: Boolean): Coupon =
        TurnosJson.coupon(api.patch("/api/coupons/$id", JSONObject().put("is_active", active), token) as JSONObject)

    override suspend fun packages(): List<SalesPackage> =
        TurnosJson.salesPackages(api.get("/api/packages", token) as JSONArray)

    override suspend fun createPackage(input: PackageInput): SalesPackage =
        TurnosJson.salesPackage(api.post("/api/packages", TurnosJson.packageJson(input), token) as JSONObject)

    override suspend fun setPackageActive(id: Int, active: Boolean): SalesPackage =
        TurnosJson.salesPackage(api.patch("/api/packages/$id", JSONObject().put("is_active", active), token) as JSONObject)

    override suspend fun customerPackages(customerId: Int): List<OwnedPackage> =
        TurnosJson.ownedPackages(api.get("/api/customers/$customerId/packages", token) as JSONArray)

    override suspend fun sellPackage(customerId: Int, packageId: Int): OwnedPackage {
        val body = JSONObject().put("package_id", packageId)
        return TurnosJson.ownedPackage(api.post("/api/customers/$customerId/packages", body, token) as JSONObject)
    }

    override suspend fun giftCards(): List<GiftCard> = TurnosJson.giftCards(api.get("/api/gift-cards", token) as JSONArray)

    override suspend fun createGiftCard(amountMinor: Long, recipient: String, expiresAt: LocalDate?): GiftCard {
        val body = JSONObject()
            .put("amount_minor", amountMinor)
            .put("recipient", recipient)
            .put("expires_at", expiresAt?.toString() ?: JSONObject.NULL)
        return TurnosJson.giftCard(api.post("/api/gift-cards", body, token) as JSONObject)
    }

    override suspend fun setGiftCardActive(id: Int, active: Boolean): GiftCard =
        TurnosJson.giftCard(api.patch("/api/gift-cards/$id", JSONObject().put("is_active", active), token) as JSONObject)
}

/** Opening a business and signing in, on a Turnos server. */
class Accounts(private val api: ApiClient) {
    suspend fun signIn(email: String, password: String): Account {
        val json = api.post("/api/auth/token", JSONObject().put("email", email).put("password", password)) as JSONObject
        val user = json.getJSONObject("user")
        return Account(json.getString("access_token"), user.getString("email"), user.getString("full_name"))
    }

    /** Opens a business with its owner, then signs in as them. */
    suspend fun signUp(businessName: String, fullName: String, email: String, password: String): Account {
        val body = JSONObject()
            .put("business_name", businessName)
            .put("full_name", fullName)
            .put("email", email)
            .put("password", password)
        api.post("/api/auth/signup", body)
        return signIn(email, password)
    }

    suspend fun signOut(account: Account) {
        api.post("/api/auth/logout", token = account.token)
    }
}
