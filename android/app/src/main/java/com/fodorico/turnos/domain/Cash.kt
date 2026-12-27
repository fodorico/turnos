package com.fodorico.turnos.domain

import java.time.Instant
import java.time.LocalDate

/** How money was taken at the business. */
enum class CounterMethod(val api: String) {
    CASH("cash"),
    TRANSFER("transfer"),
    CARD("card"),
    OTHER("other"),
    ;

    companion object {
        fun from(api: String): CounterMethod = entries.firstOrNull { it.api == api } ?: OTHER
    }
}

/** Money taken at the business for a booking, with any tip. */
data class CounterPayment(
    val id: Int,
    val bookingId: Int,
    val resourceId: Int,
    val method: CounterMethod,
    val amountMinor: Long,
    val tipMinor: Long,
    val note: String,
    val createdAt: Instant,
)

data class CashMethodTotal(val method: CounterMethod, val amountMinor: Long, val tipMinor: Long, val count: Int)

data class CashResourceTotal(val resourceId: Int, val name: String, val amountMinor: Long, val tipMinor: Long)

/** What came in on one local day: at the business by method and professional, and online. */
data class CashDay(
    val day: LocalDate,
    val currency: String,
    val counterMinor: Long,
    val tipsMinor: Long,
    val onlineMinor: Long,
    val totalMinor: Long,
    val methods: List<CashMethodTotal>,
    val resources: List<CashResourceTotal>,
    val payments: List<CounterPayment>,
    /** Products sold at the counter; they count in [methods] too, not by professional. */
    val productsMinor: Long = 0,
    val sales: List<ProductSale> = emptyList(),
    val expensesMinor: Long = 0,
    /** Income without tips, minus the day's expenses. */
    val netMinor: Long = 0,
    val expenses: List<Expense> = emptyList(),
)

/** The day's cash: what should be in the drawer (the opening change, plus cash taken with tips
 * and products paid in cash, minus expenses paid in cash) and, once counted, what was there. */
data class CashCount(
    val day: LocalDate,
    val currency: String,
    val openingMinor: Long,
    val cashInMinor: Long,
    val cashOutMinor: Long,
    val countedMinor: Long?,
    val note: String = "",
) {
    val expectedMinor: Long get() = openingMinor + cashInMinor - cashOutMinor

    /** Counted minus expected: above 0 is over, below 0 is short; null until counted. */
    val differenceMinor: Long? get() = countedMinor?.let { it - expectedMinor }
}

/** Money the business spent on a local date. */
/** Something someone in the team did in the panel. [action] is the server's name for it. */
data class ActivityEntry(
    val id: Int,
    val at: Instant,
    val action: String,
    val userName: String,
    val bookingId: Int?,
    val customerName: String,
    val serviceName: String,
    val bookingStartsAt: Instant?,
    /** The new status, for a status change. */
    val status: String = "",
    /** The money for a payment; how many bookings for a series. */
    val amountMinor: Long? = null,
    /** The new start, for a move. */
    val movedTo: Instant? = null,
)

data class Expense(
    val id: Int,
    val day: LocalDate,
    val category: String,
    val description: String,
    val amountMinor: Long,
    val method: CounterMethod,
)

data class CategoryTotal(val category: String, val amountMinor: Long)

data class ResultDay(val day: LocalDate, val incomeMinor: Long, val expensesMinor: Long)

/** What came in and went out between two dates; tips go to the team and stay apart. */
data class Results(
    val from: LocalDate,
    val to: LocalDate,
    val currency: String,
    val incomeMinor: Long,
    val tipsMinor: Long,
    val expensesMinor: Long,
    val netMinor: Long,
    val categories: List<CategoryTotal>,
    val days: List<ResultDay>,
)

/** Something the business sells at the counter; [stock] is null when it doesn't keep count. */
data class Product(val id: Int, val name: String, val priceMinor: Long, val stock: Int?, val active: Boolean = true)

/** Products sold at the counter, alone or with a booking. */
data class ProductSale(
    val id: Int,
    val productId: Int,
    val bookingId: Int?,
    val quantity: Int,
    val unitPriceMinor: Long,
    val method: CounterMethod,
    val createdAt: Instant,
) {
    val totalMinor: Long get() = quantity * unitPriceMinor
}
