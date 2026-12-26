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

object Receipts {
    private val day = DateTimeFormatter.ofPattern("EEE d/M HH:mm", Locale.forLanguageTag("es-AR"))

    /** The receipt as plain text, to share by WhatsApp or mail. */
    fun text(receipt: Receipt): String = buildString {
        val cur = receipt.currency
        appendLine(receipt.businessName)
        listOf(receipt.businessAddress, receipt.businessPhone).filter { it.isNotBlank() }.takeIf { it.isNotEmpty() }?.let {
            appendLine(it.joinToString(" · "))
        }
        appendLine("Comprobante ${receipt.number}")
        appendLine("${receipt.customerName} · ${receipt.customerPhone}")
        val people = if (receipt.seats > 1) " · ${receipt.seats} personas" else ""
        appendLine("${receipt.serviceName} con ${receipt.resourceName}, ${day.format(receipt.startsAt.atZone(receipt.timezone))}$people")
        appendLine()
        receipt.lines.forEach { appendLine("${it.label}: ${Money.format(it.amountMinor, cur)}") }
        appendLine("Total: ${Money.format(receipt.priceMinor, cur)}")
        if (receipt.paidOnlineMinor > 0) appendLine("Pagado online: ${Money.format(receipt.paidOnlineMinor, cur)}")
        if (receipt.giftCardMinor > 0) appendLine("Pagado con gift card: ${Money.format(receipt.giftCardMinor, cur)}")
        if (receipt.paidHereMinor > 0) appendLine("Pagado en el local: ${Money.format(receipt.paidHereMinor, cur)}")
        if (receipt.tipsMinor > 0) appendLine("Propina: ${Money.format(receipt.tipsMinor, cur)}")
        if (receipt.paidWithPackage) appendLine("Pagado con una sesión del bono") else appendLine("A pagar en el local: ${Money.format(receipt.dueMinor, cur)}")
        if (receipt.refundDue) appendLine("El negocio tiene que devolver lo pagado.")
        append("No es una factura.")
    }
}
