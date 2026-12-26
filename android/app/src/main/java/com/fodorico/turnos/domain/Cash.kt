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
)
