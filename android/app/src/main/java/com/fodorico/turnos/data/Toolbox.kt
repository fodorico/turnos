package com.fodorico.turnos.data

import com.fodorico.turnos.domain.Booking
import com.fodorico.turnos.domain.BudgetLine
import com.fodorico.turnos.domain.ChecklistDay
import com.fodorico.turnos.domain.ChecklistItem
import com.fodorico.turnos.domain.CustomerExtras
import com.fodorico.turnos.domain.CustomerInput
import com.fodorico.turnos.domain.FamilyMember
import com.fodorico.turnos.domain.HistoryEntry
import com.fodorico.turnos.domain.MoreReports
import com.fodorico.turnos.domain.OrderLineInput
import com.fodorico.turnos.domain.PayLink
import com.fodorico.turnos.domain.Poll
import com.fodorico.turnos.domain.PollClosed
import com.fodorico.turnos.domain.PollOptionInput
import com.fodorico.turnos.domain.PurchaseOrder
import com.fodorico.turnos.domain.SearchHit
import com.fodorico.turnos.domain.ServicePref
import com.fodorico.turnos.domain.StockMove
import com.fodorico.turnos.domain.StockReason
import com.fodorico.turnos.domain.StockReport
import java.time.Instant
import java.time.LocalDate
import java.time.YearMonth

/** The panel's tools of tanda 121: polls, stock, pay links, checklist, search and customer extras. */
interface ToolboxPanel {
    suspend fun customerExtras(customerId: Int): CustomerExtras

    /** A service's own length or price for one customer; both null takes it off. */
    suspend fun setServicePref(customerId: Int, serviceId: Int, durationMinutes: Int?, priceMinor: Long?, note: String): ServicePref?

    /** Puts the customer under [familyOfId]'s care; null unlinks. */
    suspend fun setFamily(customerId: Int, familyOfId: Int?): FamilyMember

    suspend fun polls(): List<Poll>

    suspend fun createPoll(title: String, note: String, options: List<PollOptionInput>, closesAt: Instant?, resourceId: Int?): Poll

    /** Picks [chosen]; [block] keeps the time taken in the agenda, [tell] messages the voters. */
    suspend fun closePoll(id: Int, chosen: Int, block: Boolean, tell: Boolean): PollClosed

    suspend fun deletePoll(id: Int)

    suspend fun purchaseOrders(): List<PurchaseOrder>

    suspend fun createOrder(supplier: String, supplierPhone: String, note: String, lines: List<OrderLineInput>): PurchaseOrder

    /** One order per supplier for what is at or under its minimum. */
    suspend fun ordersFromShoppingList(): List<PurchaseOrder>

    suspend fun sendOrder(id: Int): PurchaseOrder

    /** Adds its lines to the stock. */
    suspend fun receiveOrder(id: Int): PurchaseOrder

    suspend fun deleteOrder(id: Int)

    /** Either [change] (+/-) or what was [counted] on the shelf. */
    suspend fun adjustStock(productId: Int, change: Int?, counted: Int?, reason: StockReason, note: String): StockMove

    suspend fun stockMoves(productId: Int): List<StockMove>

    suspend fun stockReport(): StockReport

    suspend fun payLinks(): List<PayLink>

    suspend fun createPayLink(concept: String, amountMinor: Long, customerId: Int?, expiresOn: LocalDate?): PayLink

    suspend fun deletePayLink(id: Int)

    suspend fun checklist(day: LocalDate): List<ChecklistItem>

    /** [part] is "open" or "close". */
    suspend fun addChecklistItem(text: String, part: String): ChecklistItem

    suspend fun deleteChecklistItem(id: Int)

    suspend fun tickChecklist(id: Int, day: LocalDate, done: Boolean): ChecklistItem

    suspend fun checklistHistory(days: Int): List<ChecklistDay>

    suspend fun search(query: String): List<SearchHit>

    /** Gives back part of what was paid online. */
    suspend fun refundPart(bookingId: Int, amountMinor: Long): Booking

    /** A pencilled booking becomes a firm one. */
    suspend fun confirmPencil(bookingId: Int): Booking

    /** A cancelled booking comes back, when its time is still free. */
    suspend fun restoreBooking(bookingId: Int): Booking

    suspend fun bookingHistory(bookingId: Int): List<HistoryEntry>

    /** Booked by the business in pencil (expires unless confirmed) or over a taken time. */
    suspend fun bookSpecial(
        serviceId: Int,
        resourceId: Int,
        startsAt: Instant,
        customer: CustomerInput,
        note: String,
        tentative: Boolean,
        overbook: Boolean,
        seats: Int = 1,
        extraIds: List<Int> = emptyList(),
    ): Booking

    suspend fun moreReports(from: LocalDate, to: LocalDate): MoreReports

    suspend fun budget(month: YearMonth): List<BudgetLine>

    /** A month's budget for an expense category; 0 takes it off. */
    suspend fun setBudget(category: String, amountMinor: Long): List<BudgetLine>
}
