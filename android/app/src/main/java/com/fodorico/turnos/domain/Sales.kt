package com.fodorico.turnos.domain

import java.time.Instant
import java.time.LocalDate

/** What the business sells besides bookings: promo codes, packages of sessions and gift cards.
 *  Packages and gift cards are paid to the business directly; the app records and uses them. */

enum class CouponKind(val api: String) {
    /** [Coupon.value] is a percentage off the price, 1 to 100. */
    PERCENT("percent"),

    /** [Coupon.value] is an amount off, in minor units. */
    FIXED("fixed"),
    ;

    companion object {
        fun from(api: String): CouponKind = entries.first { it.api == api }
    }
}

data class Coupon(
    val id: Int,
    val code: String,
    val kind: CouponKind,
    val value: Long,
    /** Empty means every service. */
    val serviceIds: List<Int>,
    val maxUses: Int?,
    val uses: Int,
    val validUntil: LocalDate?,
    val active: Boolean,
)

data class CouponInput(
    val code: String,
    val kind: CouponKind,
    val value: Long,
    val serviceIds: List<Int> = emptyList(),
    val maxUses: Int? = null,
    val validUntil: LocalDate? = null,
)

/** A bundle to sell, e.g. 8 classes to use within 30 days. */
data class SalesPackage(
    val id: Int,
    val name: String,
    /** Empty means every service. */
    val serviceIds: List<Int>,
    val sessions: Int,
    val priceMinor: Long,
    val validDays: Int,
    val active: Boolean,
)

data class PackageInput(
    val name: String,
    val serviceIds: List<Int>,
    val sessions: Int,
    val priceMinor: Long,
    val validDays: Int = 30,
)

/** A package a customer bought, with the sessions they have left. */
data class OwnedPackage(
    val id: Int,
    val packageId: Int,
    val name: String,
    val sessions: Int,
    val sessionsLeft: Int,
    val expiresAt: Instant,
)

data class GiftCard(
    val id: Int,
    val code: String,
    val amountMinor: Long,
    val balanceMinor: Long,
    val recipient: String,
    val expiresAt: LocalDate?,
    val active: Boolean,
    val createdAt: Instant,
)

/** What the customer brings to an online booking. Blank codes are left out. */
data class BookingCodes(
    val coupon: String = "",
    val giftCard: String = "",
    val usePackage: Boolean = false,
    /** The customer accepted the business's booking policy. */
    val acceptPolicy: Boolean = false,
    /** Where to go, for a service given at the customer's place. */
    val address: String = "",
    /** Who it's for, when the service asks. */
    val attendeeName: String = "",
    /** The code of a private booking page. */
    val accessCode: String = "",
    /** Their health insurance and member number, when the business asks. */
    val insurance: String = "",
    /** Their ID number, when the business needs it. */
    val document: String = "",
    /** The tax ID to invoice to, when they ask for an invoice. */
    val invoiceTaxId: String = "",
    /** Who to call in an emergency, when the business asks. */
    val emergencyContact: String = "",
    /** The version of the service they picked, by its place in the list. */
    val variant: Int? = null,
    /** Their zone, for a service at their place. */
    val zone: String = "",
    /** They agreed to the service's consent. */
    val acceptConsent: Boolean = false,
    /** Book the same time on this many weeks after, too (no deposit only). */
    val repeatWeeks: Int = 0,
    /** The phone of the person it's for, who gets the reminder too. */
    val attendeePhone: String = "",
    /** Something they need to come (a ramp, a quiet room). */
    val accessNeed: String = "",
    /** A link that works once, from the business. */
    val linkCode: String = "",
)

/** What a booking would cost with the codes given, before booking. */
data class Quote(
    val priceMinor: Long,
    val discountMinor: Long,
    val depositMinor: Long,
    val giftCardMinor: Long,
    /** What's left to pay online now. */
    val toPayMinor: Long,
    val giftCardBalanceMinor: Long?,
    /** Of the price, for everyone booked: what the extras add and what a price rule changes. */
    val extrasMinor: Long = 0,
    val adjustmentMinor: Long = 0,
    val ruleName: String = "",
    /** How much longer the extras make it. */
    val extraMinutes: Int = 0,
)

object Sales {
    /** Codes are kept in capitals, without spaces, as the server does. */
    fun normalize(code: String): String = code.filterNot { it.isWhitespace() }.uppercase()

    /** The discount on [priceMinor], never more than the price; a percentage rounds half up. */
    fun discount(priceMinor: Long, kind: CouponKind, value: Long): Long = when (kind) {
        CouponKind.PERCENT -> minOf(priceMinor, (priceMinor * value + 50) / 100)
        CouponKind.FIXED -> minOf(priceMinor, value)
    }

    /** [deposit] split between the gift card's [balance] and what's left to pay. */
    fun fromGiftCard(deposit: Long, balance: Long): Long = minOf(deposit, balance)
}
