package com.fodorico.turnos.domain

import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

data class ReceiptLine(val label: String, val amountMinor: Long)

data class ReceiptPayment(val paidAt: Instant, val amountMinor: Long, val provider: String)

/** A booking's receipt (comprobante): what it is, what it costs and what was paid. It's not an
 *  invoice; the business issues those itself. */
data class Receipt(
    val number: String,
    val issuedAt: Instant,
    val businessName: String,
    val businessAddress: String,
    val businessPhone: String,
    val customerName: String,
    val customerPhone: String,
    val serviceName: String,
    val resourceName: String,
    val startsAt: Instant,
    val endsAt: Instant,
    val timezone: ZoneId,
    val status: BookingStatus,
    val seats: Int,
    val currency: String,
    /** The service, extras and what a price rule or a coupon changed, adding up to [priceMinor]. */
    val lines: List<ReceiptLine>,
    val priceMinor: Long,
    val paidOnlineMinor: Long,
    val giftCardMinor: Long,
    val paidWithPackage: Boolean,
    /** What's left to pay at the business. */
    val dueMinor: Long,
    val refundDue: Boolean,
    val payments: List<ReceiptPayment> = emptyList(),
    /** Paid at the business (cash, transfer, card), tips aside. */
    val paidHereMinor: Long = 0,
    val tipsMinor: Long = 0,
)

/** The words of a shared receipt, so the app can give them in the phone's language. */
data class ReceiptWords(
    val receipt: String = "Comprobante %s",
    val people: String = "%d personas",
    val with: String = "%s con %s",
    val total: String = "Total",
    val paidOnline: String = "Pagado online",
    val giftCard: String = "Pagado con gift card",
    val paidHere: String = "Pagado en el local",
    val tip: String = "Propina",
    val withPackage: String = "Pagado con una sesión del bono",
    val due: String = "A pagar en el local",
    val refund: String = "El negocio tiene que devolver lo pagado.",
    val notInvoice: String = "No es una factura.",
    val locale: Locale = Locale.forLanguageTag("es-AR"),
)

object Receipts {
    /** The receipt as plain text, to share by WhatsApp or mail. */
    fun text(receipt: Receipt, words: ReceiptWords = ReceiptWords()): String = buildString {
        val day = DateTimeFormatter.ofPattern("EEE d/M HH:mm", words.locale)
        val cur = receipt.currency
        appendLine(receipt.businessName)
        listOf(receipt.businessAddress, receipt.businessPhone).filter { it.isNotBlank() }.takeIf { it.isNotEmpty() }?.let {
            appendLine(it.joinToString(" · "))
        }
        appendLine(words.receipt.format(receipt.number))
        appendLine("${receipt.customerName} · ${receipt.customerPhone}")
        val people = if (receipt.seats > 1) " · " + words.people.format(receipt.seats) else ""
        appendLine("${words.with.format(receipt.serviceName, receipt.resourceName)}, ${day.format(receipt.startsAt.atZone(receipt.timezone))}$people")
        appendLine()
        receipt.lines.forEach { appendLine("${it.label}: ${Money.format(it.amountMinor, cur)}") }
        appendLine("${words.total}: ${Money.format(receipt.priceMinor, cur)}")
        if (receipt.paidOnlineMinor > 0) appendLine("${words.paidOnline}: ${Money.format(receipt.paidOnlineMinor, cur)}")
        if (receipt.giftCardMinor > 0) appendLine("${words.giftCard}: ${Money.format(receipt.giftCardMinor, cur)}")
        if (receipt.paidHereMinor > 0) appendLine("${words.paidHere}: ${Money.format(receipt.paidHereMinor, cur)}")
        if (receipt.tipsMinor > 0) appendLine("${words.tip}: ${Money.format(receipt.tipsMinor, cur)}")
        if (receipt.paidWithPackage) appendLine(words.withPackage) else appendLine("${words.due}: ${Money.format(receipt.dueMinor, cur)}")
        if (receipt.refundDue) appendLine(words.refund)
        append(words.notInvoice)
    }
}
