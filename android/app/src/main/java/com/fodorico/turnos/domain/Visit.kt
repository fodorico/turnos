package com.fodorico.turnos.domain

import java.time.Instant
import java.time.LocalDate

/** A professional's soonest free time for a service; null when they have none soon. */
data class ProSoonest(val resourceId: Int, val name: String, val startsAt: Instant?)

/** What a one-use link opens. */
data class LinkInfo(val businessSlug: String, val serviceId: Int?, val label: String, val used: Boolean)

data class GiftCardBought(val code: String, val amountMinor: Long, val recipient: String, val expiresAt: Instant?)

data class GiftCardBalance(
    val balanceMinor: Long,
    val amountMinor: Long,
    val currency: String,
    val expiresAt: Instant?,
    val usable: Boolean,
    val recipient: String,
    val message: String,
)

data class PackageBought(val name: String, val sessionsLeft: Int, val expiresAt: Instant)

/** A group class time with places left. */
data class ClassTime(
    val serviceId: Int,
    val serviceName: String,
    val resourceId: Int,
    val resourceName: String,
    val startsAt: Instant,
    val seatsLeft: Int,
    val priceMinor: Long,
)

/** Places someone offered from their group booking. */
data class OpenSpot(val serviceName: String, val startsAt: Instant, val resourceName: String, val spots: Int, val note: String, val code: String)

data class PublicQuote(
    val businessName: String,
    val businessSlug: String,
    val customerName: String,
    val items: List<QuoteLine>,
    val totalMinor: Long,
    val note: String,
    val validUntil: LocalDate?,
    val currency: String,
)

/** The first day with free times from a date on, and its times. */
data class NextFreeDay(val date: LocalDate?, val slots: List<Slot>)

/** Another booking of the same person at the business. */
data class OtherBooking(val serviceName: String, val resourceName: String, val startsAt: Instant, val status: BookingStatus, val code: String)

data class CheckedIn(val firstName: String, val startsAt: Instant, val serviceName: String, val resourceName: String)

data class ReviewPageItem(
    val firstName: String,
    val rating: Int,
    val comment: String,
    val createdAt: Instant,
    val reply: String,
    val pinned: Boolean,
    val praise: List<String>,
)

data class ReviewsPage(val ratingAverage: Double?, val ratingCount: Int, val reviews: List<ReviewPageItem>, val nextOffset: Int?)

enum class ReviewSort(val api: String) { NEWEST("newest"), BEST("best"), WORST("worst") }

enum class ContactPreference(val api: String) { WHATSAPP("whatsapp"), SMS("sms"), EMAIL("email"), CALL("llamada") }
