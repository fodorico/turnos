package com.fodorico.turnos.domain

import java.time.Instant
import java.time.LocalDate

/** A service's own length or price for one customer. */
data class ServicePref(
    val serviceId: Int,
    val serviceName: String,
    val customerId: Int,
    val customerName: String,
    val durationMinutes: Int?,
    val priceMinor: Long?,
    val listDurationMinutes: Int,
    val listPriceMinor: Long,
    val note: String,
)

data class FamilyMember(val id: Int, val fullName: String, val phone: String)

/** What the customer card shows beyond the basics: family, level, own prices and pay links. */
data class CustomerExtras(
    val familyOf: FamilyMember?,
    val family: List<FamilyMember>,
    /** "", "silver" or "gold". */
    val tier: String,
    val tierPercent: Int,
    val yearSpentMinor: Long,
    val prefs: List<ServicePref>,
    val payLinks: List<PayLink>,
)

/** One time offered in a poll, with how many said yes or maybe. */
data class PollOption(
    val startsAt: Instant,
    val minutes: Int,
    /** 0 is no limit. */
    val cap: Int,
    val yes: Int,
    val maybe: Int,
    val names: List<String>,
    val full: Boolean,
)

data class PollOptionInput(val startsAt: Instant, val minutes: Int, val cap: Int = 0)

data class Poll(
    val id: Int,
    val code: String,
    val title: String,
    val note: String,
    val options: List<PollOption>,
    val closesAt: Instant?,
    val closed: Boolean,
    val chosen: Int?,
    val votes: Int,
    val noneFit: Int,
    val url: String,
    val shareText: String,
) {
    /** The option with the most yes answers, ties to the earliest. */
    val leader: Int? get() = options.indices.maxWithOrNull(compareBy<Int> { options[it].yes }.thenByDescending { it })?.takeIf { options[it].yes > 0 }
}

data class PollClosed(val poll: Poll, val told: Int, val blocked: Boolean)

/** What a customer sees of a poll by its link. */
data class PublicPoll(
    val businessName: String,
    val title: String,
    val note: String,
    val options: List<PollOption>,
    val closed: Boolean,
    val chosen: Int?,
    val closesAt: Instant?,
    val timezone: String,
)

data class PollPick(val index: Int, val maybe: Boolean = false)

data class OrderLine(val productId: Int, val productName: String, val quantity: Int, val costMinor: Long?)

data class OrderLineInput(val productId: Int, val quantity: Int, val costMinor: Long? = null)

/** An order to a supplier; receiving it adds its lines to the stock. */
data class PurchaseOrder(
    val id: Int,
    val supplier: String,
    val supplierPhone: String,
    val note: String,
    val lines: List<OrderLine>,
    val totalMinor: Long,
    val sentAt: Instant?,
    val receivedAt: Instant?,
    val createdAt: Instant,
    val message: String,
    val late: Boolean,
)

enum class StockReason(val wire: String) {
    LOSS("loss"), BREAKAGE("breakage"), INTERNAL("internal"), COUNT("count"), OTHER("other");

    companion object {
        fun from(wire: String): StockReason = entries.firstOrNull { it.wire == wire } ?: OTHER
    }
}

/** One change to a product's stock and why. */
data class StockMove(
    val id: Int,
    val productId: Int,
    val productName: String,
    val change: Int,
    /** Also "sale", "undo", "use", "order" and "import" for the ones the app makes itself. */
    val reason: String,
    val note: String,
    val costMinor: Long,
    val by: String,
    val createdAt: Instant,
)

data class StockReport(
    val currency: String,
    val units: Int,
    val valueCostMinor: Long,
    val valueSaleMinor: Long,
    val lossesMinor: Long,
    val losses: List<StockMove>,
    val idle: List<String>,
    val lateOrders: Int,
)

/** A link to charge something that isn't a booking. */
data class PayLink(
    val id: Int,
    val code: String,
    val concept: String,
    val amountMinor: Long,
    val currency: String,
    val customerId: Int?,
    val customerName: String,
    val expiresAt: Instant?,
    val paidAt: Instant?,
    val paidBy: String,
    /** "open", "paid" or "expired". */
    val status: String,
    val url: String,
    val shareText: String,
    val createdAt: Instant,
)

data class PublicPayLink(val businessName: String, val concept: String, val amountMinor: Long, val currency: String, val status: String, val paidAt: Instant?)

data class ChecklistItem(val id: Int, val text: String, val part: String, val done: Boolean, val by: String, val doneAt: Instant?)

data class ChecklistDay(val day: LocalDate, val done: Int, val total: Int)

data class HistoryEntry(val at: Instant, val what: String, val who: String)

/** One answer of the panel search. */
data class SearchHit(val kind: String, val id: Int, val title: String, val detail: String, val at: Instant?)

data class NpsSummary(val answers: Int, val promoters: Int, val passives: Int, val detractors: Int, val score: Int?)

data class TeamRank(val resourceId: Int, val name: String, val revenueMinor: Long, val bookings: Int, val rating: Double?, val rebookPercent: Int?)

/** The reports added in tanda 121, the ones the app shows. */
data class MoreReports(
    val currency: String,
    val giftCardBalanceMinor: Long,
    val giftCardsOpen: Int,
    val ticketNewMinor: Long?,
    val ticketReturningMinor: Long?,
    val team: List<TeamRank>,
    val incompleteCustomers: Int,
    val cancelReasons: List<Pair<String, Int>>,
    val nps: NpsSummary,
)

data class BudgetLine(val category: String, val budgetMinor: Long, val spentMinor: Long, val over: Boolean)

/** The net-promoter score from 0..10 answers: promoters minus detractors, in percent. */
object Nps {
    fun score(answers: List<Int>): Int? {
        if (answers.isEmpty()) return null
        val promoters = answers.count { it >= 9 }
        val detractors = answers.count { it <= 6 }
        return Math.round((promoters - detractors) * 100.0 / answers.size).toInt()
    }
}
