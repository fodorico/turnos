package com.fodorico.turnos.domain

import java.time.Instant
import java.time.LocalDate

/** A monthly plan the business sells: a price, a discount and bookings included each month. */
data class Plan(
    val id: Int,
    val name: String,
    val description: String,
    val priceMinor: Long,
    val discountPercent: Int,
    val includedPerMonth: Int,
    /** Sold on the booking page too. */
    val online: Boolean,
    val active: Boolean,
)

data class PlanInput(
    val name: String,
    val description: String,
    val priceMinor: Long,
    val discountPercent: Int,
    val includedPerMonth: Int,
    val online: Boolean,
    val active: Boolean = true,
)

/** A customer's plan while it isn't ended. */
data class Membership(
    val id: Int,
    val customerId: Int,
    val customerName: String,
    val planId: Int,
    val planName: String,
    val priceMinor: Long,
    val startedOn: LocalDate,
    val renewsOn: LocalDate,
    val paused: Boolean,
    val ended: Boolean,
    val includedLeft: Int,
)

enum class MembershipAction(val api: String) { PAUSE("pause"), RESUME("resume"), END("end") }

enum class ChargeKind(val api: String) {
    LATE_CANCEL("late_cancel"),
    NO_SHOW("no_show"),
    ;

    companion object {
        fun of(api: String): ChargeKind = entries.firstOrNull { it.api == api } ?: NO_SHOW
    }
}

/** A fee for cancelling late or not coming, owed until it's paid or forgiven. */
data class Charge(
    val id: Int,
    val customerId: Int,
    val customerName: String,
    val bookingId: Int?,
    val kind: ChargeKind,
    val amountMinor: Long,
    /** The professional's part of it. */
    val staffMinor: Long,
    val paidAt: Instant?,
    val waivedAt: Instant?,
    val createdAt: Instant,
) {
    val open: Boolean get() = paidAt == null && waivedAt == null
}

/** A month of fees: made, paid, owed and forgiven, and each professional's part. */
data class ChargeReport(
    val generatedMinor: Long,
    val paidMinor: Long,
    val pendingMinor: Long,
    val waivedMinor: Long,
    val count: Int,
    val staff: List<NamedAmount>,
)

data class NamedAmount(val name: String, val amountMinor: Long, val count: Int = 0)

/** Money in that isn't a booking or a product, like a plan sold at the counter. */
data class OtherIncome(
    val id: Int,
    val customerId: Int?,
    val kind: String,
    val amountMinor: Long,
    val method: CounterMethod,
    val note: String,
    val createdAt: Instant,
)

/** A booking link that works once, for one person. */
data class OneUseLink(
    val id: Int,
    val code: String,
    val label: String,
    val serviceId: Int?,
    val usedAt: Instant?,
    val bookingId: Int?,
    val createdAt: Instant,
)

/** A product a service uses up each time it's done. */
data class Supply(val productId: Int, val name: String, val quantity: Int, val costMinor: Long)

/** A service's price, what its supplies cost and what's left. */
data class Margin(val serviceId: Int, val name: String, val priceMinor: Long, val suppliesMinor: Long, val marginMinor: Long)

/** A product at or under its warning level, and how many to buy. */
data class ShoppingItem(
    val productId: Int,
    val name: String,
    val stock: Int,
    val lowStockAt: Int,
    val suggested: Int,
    val supplier: String,
    val supplierPhone: String,
)

data class QuoteLine(val serviceId: Int?, val name: String, val priceMinor: Long)

/** A written quote with its own link for the customer. */
data class PriceQuote(
    val id: Int,
    val code: String,
    val customerName: String,
    val phone: String,
    val items: List<QuoteLine>,
    val note: String,
    val validUntil: LocalDate?,
    val createdAt: Instant,
    val totalMinor: Long,
)

data class PriceQuoteInput(
    val customerName: String,
    val phone: String,
    val items: List<QuoteLine>,
    val note: String,
    val validUntil: LocalDate?,
)

/** One shift on the time clock; [outAt] is null while it goes on. */
data class ClockEntry(val id: Int, val userId: Int, val inAt: Instant, val outAt: Instant?)

data class ClockPerson(val userId: Int, val fullName: String, val minutes: Int, val working: Boolean)

data class ClockMonth(val people: List<ClockPerson>, val entries: List<ClockEntry>)

/** Something for the team to do, maybe for a day or a customer. */
data class Todo(
    val id: Int,
    val text: String,
    val resourceId: Int?,
    val dueOn: LocalDate?,
    val doneAt: Instant?,
    val createdAt: Instant,
    val customerId: Int?,
)

/** A regular who is late for their next visit. */
data class AtRiskCustomer(
    val customerId: Int,
    val name: String,
    val phone: String,
    val lastVisit: LocalDate,
    val daysSince: Int,
    val usualDays: Int,
    val visits: Int,
    val averageMinor: Long,
)

/** Regulars late for their next visit and what they usually spend in one. */
data class AtRisk(val customers: List<AtRiskCustomer>, val revenueAtRiskMinor: Long)

/** How often bookings of one service or hour ended with the customer not coming. */
data class NoShowRate(val label: String, val total: Int, val missed: Int, val rate: Double)

enum class NoShowsBy(val api: String) { SERVICE("service"), HOUR("hour") }

data class HourAmount(val hour: Int, val amountMinor: Long, val count: Int)

/** Monday is 0. */
data class WeekdayHours(val weekday: Int, val freeHours: Double, val bookedHours: Double)

/** A professional's month: hours, what they cost and what they brought in. */
data class TeamPay(
    val resourceId: Int,
    val name: String,
    val hoursWorked: Double,
    val hourlyPayMinor: Long,
    val chairRentMinor: Long,
    val revenueMinor: Long,
    val revenuePerHourMinor: Long?,
    val feesMinor: Long,
)

/** The month so far and where it's heading: break-even and projection. */
data class MonthOutlook(
    val month: String,
    val earnedMinor: Long,
    val bookedAheadMinor: Long,
    val expensesMinor: Long,
    val fixedExpensesMinor: Long,
    val toBreakEvenMinor: Long,
    val projectedMinor: Long,
    val members: Int,
    val membersMonthlyMinor: Long,
)

data class MonthTotals(val month: String, val bookings: Int, val completed: Int, val revenueMinor: Long, val expensesMinor: Long, val newCustomers: Int)

data class YearReport(val year: Int, val currency: String, val months: List<MonthTotals>)

/** The walk-in line over some days. */
data class QueueReport(val joined: Int, val attended: Int, val left: Int, val preferential: Int, val averageWaitMinutes: Double?)

/** A professional and when they're next busy; null [nextAt] means free the rest of the day. */
data class FreeNow(val resourceId: Int, val name: String, val nextAt: Instant?)

enum class QueueAction(val api: String) { CALL("call"), DONE("done"), LEFT("left"), UP("up"), DOWN("down") }

enum class QueueTool(val api: String) { CLOSE("close"), OPEN("open"), NEXT("next") }

data class FoundSlot(val startsAt: Instant, val resourceId: Int, val resourceName: String)

data class Formula(val id: Int, val text: String, val createdAt: Instant)

data class CustomerFile(val id: Int, val name: String, val contentType: String, val createdAt: Instant)

/** A customer's plan, debts, formulas and files. */
data class CustomerClub(
    val membership: Membership?,
    val debtMinor: Long,
    val charges: List<Charge>,
    val formulas: List<Formula>,
    val files: List<CustomerFile>,
)
