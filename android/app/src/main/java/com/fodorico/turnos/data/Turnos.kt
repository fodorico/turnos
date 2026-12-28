package com.fodorico.turnos.data

import com.fodorico.turnos.domain.FaqItem
import com.fodorico.turnos.domain.ActivityEntry
import com.fodorico.turnos.domain.CounterPayment
import com.fodorico.turnos.domain.CounterMethod
import com.fodorico.turnos.domain.CashCount
import com.fodorico.turnos.domain.CashDay
import com.fodorico.turnos.domain.Block
import com.fodorico.turnos.domain.Booking
import com.fodorico.turnos.domain.BookingCodes
import com.fodorico.turnos.domain.BookingStatus
import com.fodorico.turnos.domain.Business
import com.fodorico.turnos.domain.BusinessSettings
import com.fodorico.turnos.domain.Campaign
import com.fodorico.turnos.domain.Coupon
import com.fodorico.turnos.domain.CouponInput
import com.fodorico.turnos.domain.CustomerCard
import com.fodorico.turnos.domain.CustomerInput
import com.fodorico.turnos.domain.CustomerUpdate
import com.fodorico.turnos.domain.Extra
import com.fodorico.turnos.domain.GiftCard
import com.fodorico.turnos.domain.PriceRule
import com.fodorico.turnos.domain.PriceRuleInput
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
import com.fodorico.turnos.domain.QueueEntryItem
import com.fodorico.turnos.domain.ClubFlags
import com.fodorico.turnos.domain.MembershipPlanItem
import com.fodorico.turnos.domain.PopularHour
import com.fodorico.turnos.domain.Results
import com.fodorico.turnos.domain.Expense
import com.fodorico.turnos.domain.ProductSale
import com.fodorico.turnos.domain.Product
import com.fodorico.turnos.domain.NewBooking
import com.fodorico.turnos.domain.OwnedPackage
import com.fodorico.turnos.domain.PackageInput
import com.fodorico.turnos.domain.PublicBusiness
import com.fodorico.turnos.domain.Quote
import com.fodorico.turnos.domain.Receipt
import com.fodorico.turnos.domain.Resource
import com.fodorico.turnos.domain.ResourcePrice
import com.fodorico.turnos.domain.ReviewItem
import com.fodorico.turnos.domain.SalesPackage
import com.fodorico.turnos.domain.Service
import com.fodorico.turnos.domain.ServiceInput
import com.fodorico.turnos.domain.Slot
import java.time.Instant
import java.time.LocalDate

/** A business's side: its agenda, services and resources. */
interface Panel : ClubPanel, OfficePanel, MorePanel, ToolboxPanel, GrowthPanel, FlowsPanel {
    /** The team marks when the visit really started and finished. */
    suspend fun startVisit(bookingId: Int): Booking

    suspend fun finishVisit(bookingId: Int): Booking

    /** Tells the customer it's their turn (simulated WhatsApp). */
    suspend fun callIn(bookingId: Int)

    /** Asks the confirmed bookings of [day] that haven't said so to confirm; answers how many. */
    suspend fun askConfirm(day: LocalDate): Int

    /** Sends each professional their agenda of tomorrow; answers to how many. */
    suspend fun tomorrowToTeam(): Int

    /** Today's walk-in line in its order, those waiting and called. */
    suspend fun queueToday(): List<QueueEntryItem>

    /** Calls whoever is first in the line (simulated message). */
    suspend fun queueCallNext()

    /** Who has a membership and what each customer owes in fees, for the agenda's marks. */
    suspend fun clubFlags(): ClubFlags

    suspend fun business(): Business

    suspend fun updateBusiness(settings: BusinessSettings): Business

    /** The questions and answers on the business's page, in order (at most 15). */
    suspend fun saveFaq(items: List<FaqItem>): Business

    /** Stops online bookings for a while, or opens them again. */
    suspend fun setOnlinePaused(paused: Boolean): Business

    /** Stretches the whole business is closed, earliest first. */
    suspend fun closures(): List<Block>

    suspend fun addClosure(startsAt: Instant, endsAt: Instant, reason: String): Block

    suspend fun deleteClosure(id: Int)

    /** A resource's time off, earliest first. */
    suspend fun timeOff(resourceId: Int): List<Block>

    suspend fun addTimeOff(resourceId: Int, startsAt: Instant, endsAt: Instant, reason: String): Block

    suspend fun deleteTimeOff(resourceId: Int, id: Int)

    /** The dates from today on with their own hours. */
    suspend fun specialDays(resourceId: Int): List<SpecialDay>

    /** Give a date its own hours; an empty list goes back to the weekly hours. Owner only. */
    suspend fun setSpecialDay(resourceId: Int, day: LocalDate, hours: List<SpecialRange>): List<SpecialDay>

    /** Bookings starting on [day] in the business's local time, earliest first. */
    suspend fun bookings(day: LocalDate): List<Booking>

    /** The team's note for the day; empty when there's none. */
    suspend fun dayNote(day: LocalDate): String

    /** Saves the day's note; an empty one takes it down. */
    suspend fun saveDayNote(day: LocalDate, body: String): String

    /** A message now to each customer booked that day (simulated); how many it reached. */
    suspend fun sendDayNotice(day: LocalDate, body: String): Int

    /** Marks every confirmed booking of the day that already ended as attended; how many. */
    suspend fun completePast(day: LocalDate): Int

    /** Bookings of customers whose name, phone or email holds the text: upcoming first, then past. */
    suspend fun searchBookings(text: String): List<Booking>

    /** What needs a look: approvals, deposits to give back and ended bookings left open. */
    suspend fun reviewBookings(): List<ReviewItem>

    suspend fun setStatus(id: Int, status: BookingStatus, depositPaid: Boolean? = null, refundDue: Boolean? = null, cancelReason: String = ""): Booking

    /** The team's own note on a booking; an empty one takes it off. */
    suspend fun setStaffNote(id: Int, note: String): Booking

    /** Booked by the business itself: confirmed and without a deposit. */
    /** For a group class, [seats] people; 409 `class_full` when it has no room. */
    suspend fun book(
        serviceId: Int,
        resourceId: Int,
        startsAt: Instant,
        customer: CustomerInput,
        note: String,
        seats: Int = 1,
        extraIds: List<Int> = emptyList(),
    ): Booking

    suspend fun move(id: Int, startsAt: Instant, resourceId: Int?): Booking

    /** The same booking every [everyWeeks] weeks, [count] times, skipping times already taken. */
    suspend fun bookWeekly(
        serviceId: Int,
        resourceId: Int,
        startsAt: Instant,
        customer: CustomerInput,
        note: String,
        count: Int,
        everyWeeks: Int = 1,
    ): WeeklySeries

    /** Cancels this booking and its series' later active ones; how many. */
    suspend fun cancelSeries(bookingId: Int): Int

    /** By name; [search] matches name, phone or email, [tag] one tag. */
    /** [inactiveDays] keeps those whose last visit was at least that long ago, with nothing booked. */
    suspend fun customers(search: String = "", tag: String? = null, inactiveDays: Int? = null): List<CustomerCard>

    /** Mark the loyalty reward given; 409 `no_reward` when none waits. */
    suspend fun giveReward(customerId: Int): CustomerCard

    /** How many customers a campaign would reach. */
    suspend fun campaignAudience(tag: String?, inactiveDays: Int?): Int

    /** Send a promotion to the customers who accept them (to the outbox; simulated). {nombre}
     *  becomes each one's first name. 422 `no_recipients` when it reaches nobody. */
    suspend fun sendCampaign(body: String, tag: String?, inactiveDays: Int?): Campaign

    suspend fun campaigns(): List<Campaign>

    /** All the customers as CSV text, to share or open in a spreadsheet. */
    suspend fun exportCustomers(): String

    /** What the team did in the panel between two local dates, both included, newest first. */
    suspend fun activity(from: LocalDate, to: LocalDate): List<ActivityEntry>

    /** Every money movement between two local dates, both included, as a CSV. */
    suspend fun exportCash(from: LocalDate, to: LocalDate): String

    /** With their history. */
    suspend fun customer(id: Int): CustomerCard

    suspend fun updateCustomer(id: Int, update: CustomerUpdate): CustomerCard

    /** The outbox, newest first. */
    suspend fun messages(): List<Message>

    /** Customers whose birthday comes in the next [days] days, today included, soonest first. */
    suspend fun birthdays(days: Int = 7): List<UpcomingBirthday>

    /** Who waits for a time, from today on. */
    suspend fun waitlist(): List<WaitlistEntry>

    suspend fun deleteWaitlistEntry(id: Int)

    suspend fun reviews(): List<Review>

    suspend fun setReviewHidden(id: Int, hidden: Boolean): List<Review>

    /** Answer a review on the business page; an empty reply takes the answer down. Owner only. */
    suspend fun replyToReview(id: Int, reply: String): List<Review>

    /** Owner only. */
    suspend fun report(from: LocalDate, to: LocalDate): Report

    suspend fun staff(): List<StaffMember>

    /** Owner only: an account for someone on the team, with the password they'll sign in with. */
    suspend fun addStaff(email: String, fullName: String, password: String): StaffMember

    suspend fun setStaffActive(id: Int, active: Boolean): StaffMember

    /** Link a team account (the owner's too) to its resource, or unlink it with null. */
    suspend fun linkStaff(id: Int, resourceId: Int?): StaffMember

    /** The resource linked to the signed-in account, so its agenda can open on their own. */
    suspend fun myResourceId(): Int?

    suspend fun setResourceCommission(id: Int, percent: Int): Resource

    /** Owner only: a few words about the professional for the booking page; empty shows none. */
    suspend fun setResourceBio(id: Int, bio: String): Resource

    /** Owner only: the agenda as a calendar feed to subscribe to. */
    suspend fun calendarUrl(): String

    /** A new address; the old one stops working. */
    suspend fun rotateCalendar(): String

    suspend fun services(): List<Service>

    suspend fun createService(input: ServiceInput): Service

    /** A copy with its resources, questions and extras, turned off until it's ready. */
    suspend fun duplicateService(id: Int): Service

    suspend fun updateService(id: Int, input: ServiceInput): Service

    suspend fun resources(): List<Resource>

    suspend fun createResource(name: String, kind: String): Resource

    suspend fun setResourceActive(id: Int, active: Boolean): Resource

    /** Replaces the resource's weekly hours. */
    suspend fun replaceHours(id: Int, hours: List<HoursRange>): Resource

    // Sales. Creating coupons, packages and gift cards, or turning them off, is the owner's.

    suspend fun coupons(): List<Coupon>

    /** 409 `code_taken` when the code exists. */
    suspend fun createCoupon(input: CouponInput): Coupon

    suspend fun setCouponActive(id: Int, active: Boolean): Coupon

    suspend fun packages(): List<SalesPackage>

    suspend fun createPackage(input: PackageInput): SalesPackage

    suspend fun setPackageActive(id: Int, active: Boolean): SalesPackage

    /** The customer's packages, newest first. */
    suspend fun customerPackages(customerId: Int): List<OwnedPackage>

    /** Record that the customer bought [packageId], paid to the business. */
    suspend fun sellPackage(customerId: Int, packageId: Int): OwnedPackage

    suspend fun giftCards(): List<GiftCard>

    /** A gift card with a new code to hand over. */
    suspend fun createGiftCard(amountMinor: Long, recipient: String, expiresAt: LocalDate?): GiftCard

    suspend fun setGiftCardActive(id: Int, active: Boolean): GiftCard

    /** A service's extras, the turned-off ones too. */
    suspend fun extras(serviceId: Int): List<Extra>

    /** The professionals with their own price for the service. */
    suspend fun resourcePrices(serviceId: Int): List<ResourcePrice>

    /** Replaces the professionals' own prices for the service. */
    suspend fun setResourcePrices(serviceId: Int, prices: List<ResourcePrice>): List<ResourcePrice>

    /** 422 `extra_time_class` for minutes on a group class. */
    suspend fun createExtra(serviceId: Int, name: String, priceMinor: Long, minutes: Int): Extra

    suspend fun setExtraActive(id: Int, active: Boolean): Extra

    /** A booking's receipt, to send the customer. */
    suspend fun receipt(bookingId: Int): Receipt

    suspend fun counterPayments(bookingId: Int): List<CounterPayment>

    /** Money taken at the business for the booking; 409 `cancelled` for a cancelled one. */
    suspend fun takePayment(bookingId: Int, method: CounterMethod, amountMinor: Long, tipMinor: Long, note: String = ""): CounterPayment

    /** Only the owner can undo one. */
    suspend fun deleteCounterPayment(id: Int)

    /** What came in on [day], the business's local date. */
    suspend fun cash(day: LocalDate): CashDay

    /** The day's cash count: what should be in the drawer and, once counted, what was there. */
    suspend fun cashCount(day: LocalDate): CashCount

    /** Closes the day's cash; counting again replaces it. */
    suspend fun saveCashCount(day: LocalDate, openingMinor: Long, countedMinor: Long, note: String): CashCount

    /** Products sold at the counter, active ones first. */
    suspend fun products(): List<Product>

    /** Owner only; a null [stock] doesn't keep count. */
    suspend fun createProduct(name: String, priceMinor: Long, stock: Int?): Product

    /** Owner only. Null leaves a field as it is; [trackStock] false stops counting stock. */
    suspend fun updateProduct(id: Int, name: String? = null, priceMinor: Long? = null, stock: Int? = null, trackStock: Boolean? = null, active: Boolean? = null): Product

    /** Record a sale; 409 `out_of_stock` when there aren't enough, `product_inactive` when it's off. */
    suspend fun sellProduct(productId: Int, quantity: Int, method: CounterMethod, bookingId: Int? = null): ProductSale

    /** Owner only: undo a sale recorded by mistake; the units go back to the stock. */
    suspend fun undoSale(id: Int)

    /** Owner only: the expenses between two dates, both included, newest first. */
    suspend fun expenses(from: LocalDate, to: LocalDate): List<Expense>

    suspend fun addExpense(day: LocalDate, category: String, description: String, amountMinor: Long, method: CounterMethod): Expense

    suspend fun deleteExpense(id: Int)

    /** Owner only: income, tips, expenses and the net between two dates, both included. */
    suspend fun results(from: LocalDate, to: LocalDate): Results

    suspend fun priceRules(): List<PriceRule>

    suspend fun createPriceRule(input: PriceRuleInput): PriceRule

    suspend fun setPriceRuleActive(id: Int, active: Boolean): PriceRule
}

/** A customer's side: a business's page, its free times and their own bookings. */
interface Booker : VisitBooker {
    suspend fun business(slug: String): PublicBusiness

    /** For a group class, the times with [seats] left. Extras with minutes need longer times. */
    suspend fun availability(
        slug: String,
        serviceId: Int,
        day: LocalDate,
        resourceId: Int?,
        seats: Int = 1,
        extraIds: List<Int> = emptyList(),
    ): List<Slot>

    /** How many free times each of [count] days from [from] has, so the calendar can mark the
     *  full ones. The server answers in one request; here it asks day by day. */
    suspend fun freeDays(
        slug: String,
        serviceId: Int,
        from: LocalDate,
        count: Int,
        resourceId: Int?,
        seats: Int = 1,
        extraIds: List<Int> = emptyList(),
    ): Map<LocalDate, Int> = (0 until count).map { from.plusDays(it.toLong()) }
        .associateWith { availability(slug, serviceId, it, resourceId, seats, extraIds).size }

    /** Each service's first free time soon, by service id; a service with none is left out. */
    suspend fun soonest(slug: String): Map<Int, Instant> = emptyMap()

    /** [answers] go one per question of the service, in order. */
    suspend fun book(
        slug: String,
        serviceId: Int,
        resourceId: Int?,
        startsAt: Instant,
        customer: CustomerInput,
        note: String,
        answers: List<String> = emptyList(),
        codes: BookingCodes = BookingCodes(),
        seats: Int = 1,
        extraIds: List<Int> = emptyList(),
        payInFull: Boolean = false,
    ): NewBooking

    /** The price and what's left to pay with a coupon and a gift card; uses nothing up.
     *  422 `invalid_coupon` or `invalid_gift_card` when a code can't be used. */
    suspend fun quote(
        slug: String,
        serviceId: Int,
        coupon: String,
        giftCard: String,
        seats: Int = 1,
        extraIds: List<Int> = emptyList(),
        startsAt: Instant? = null,
        payInFull: Boolean = false,
        resourceId: Int? = null,
    ): Quote

    /** The booking's receipt: the price line by line, what was paid and what's left. */
    suspend fun receipt(token: String): Receipt

    /** A checkout for what's left after the deposit; 409 `nothing_due` when it can't be paid. */
    suspend fun payRest(token: String): MyBooking

    suspend fun myBooking(token: String): MyBooking

    /** Rate a booking they came to, once. */
    /** [nps] is how likely they are to recommend the business, 0..10, when it asks. */
    suspend fun review(token: String, rating: Int, comment: String, nps: Int? = null): MyBooking

    /** Turns the customer's points into credit for their bookings. */
    suspend fun redeemMyPoints(token: String): MyBooking

    /** The customer says they're coming. */
    suspend fun confirmAttendance(token: String): MyBooking

    /** The customer accepts or declines the time the business proposed. */
    suspend fun answerProposal(token: String, accept: Boolean): MyBooking

    /** The customer says they're already there, from half an hour before until it ends. */
    suspend fun arrive(token: String): MyBooking

    /** Hear when a time frees up on [day] for the service. */
    /** Optionally only with [resourceId] and between [fromHour] and [untilHour]. */
    suspend fun joinWaitlist(slug: String, serviceId: Int, day: LocalDate, customer: CustomerInput, resourceId: Int? = null, fromHour: Int? = null, untilHour: Int? = null)

    suspend fun cancel(token: String, reason: String = ""): MyBooking

    suspend fun move(token: String, startsAt: Instant, resourceId: Int?): MyBooking

    /** A new checkout for a pending deposit, e.g. after a rejected card. */
    suspend fun pay(token: String): MyBooking

    suspend fun mockPayment(reference: String): MockPayment

    suspend fun completeMockPayment(reference: String, approved: Boolean): MockPayment

    /** The free times for a version of the service ([variant], by its place); null is the service as is. */
    suspend fun availabilityFor(slug: String, serviceId: Int, day: LocalDate, resourceId: Int?, seats: Int, extraIds: List<Int>, variant: Int?): List<Slot> =
        availability(slug, serviceId, day, resourceId, seats, extraIds)

    /** Asks for a time on [day] without choosing it ([part] is "", "morning", "afternoon" or
     *  "evening"); the business writes back with the time. */
    suspend fun requestTime(slug: String, serviceId: Int, day: LocalDate, part: String, note: String, customer: CustomerInput)

    /** Businesses on Turnos's finder that match; each chose to be listed. */
    suspend fun explore(query: String, kind: String = "", city: String = ""): List<ExploreBusiness>

    /** Turns on or off hearing when an earlier time frees up for the same service. */
    suspend fun toggleEarlier(token: String): MyBooking

    /** A tip paid online after the visit (simulated). */
    suspend fun tip(token: String, amountMinor: Long): MyBooking

    /** The customer asks the business to erase their data. */
    suspend fun forget(token: String): MyBooking

    /** Joins the business's walk-in line; answers the private key to the place in it.
     *  [preferential] goes first: older people, pregnant women, people with a disability. */
    suspend fun joinQueue(slug: String, name: String, phone: String, preferential: Boolean = false): String

    suspend fun queuePlace(token: String): QueuePlace

    suspend fun leaveQueue(token: String): QueuePlace

    /** The monthly plans the business sells on its page. */
    suspend fun plans(slug: String): List<MembershipPlanItem>

    /** Joins a plan (simulated payment: nothing is charged); answers the plan's name. */
    suspend fun joinPlan(slug: String, planId: Int, customer: CustomerInput): String

    /** For each weekday, the hours most booked lately. */
    suspend fun popularTimes(slug: String): List<PopularHour>

    /** The customer says they're on their way. */
    suspend fun onTheWay(token: String): MyBooking

    /** Everything the business keeps of the customer, as JSON text to share or save. */
    suspend fun myData(token: String): String
}

/** The server said no; [code] is its reason (e.g. `slot_taken`). */
class TurnosException(val status: Int, val code: String?) : Exception("HTTP $status ${code.orEmpty()}".trim())
