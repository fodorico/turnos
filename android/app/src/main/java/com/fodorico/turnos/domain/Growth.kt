package com.fodorico.turnos.domain

import java.time.Instant

/** A branch of the business with its own address. */
data class Location(
    val id: Int,
    val name: String,
    val address: String = "",
    val phone: String = "",
    val note: String = "",
    val sortOrder: Int = 0,
    val active: Boolean = true,
    /** How many of the team work there. */
    val resources: Int = 0,
)

data class LocationInput(val name: String, val address: String = "", val phone: String = "", val note: String = "")

/** A change to a customer's points and why: visit, online, birthday, referral, redeem, adjust, expire or undo. */
data class PointEntry(val id: Int, val change: Int, val reason: String, val note: String, val by: String, val bookingId: Int?, val createdAt: Instant)

data class PointsInfo(val points: Int, val valueMinor: Long, val canRedeem: Boolean, val entries: List<PointEntry>)

data class PointsHolder(val customerId: Int, val name: String, val points: Int)

data class PointsReport(
    val currency: String,
    val outstanding: Int,
    val outstandingMinor: Long,
    val earned: Int,
    val redeemed: Int,
    val expired: Int,
    val top: List<PointsHolder>,
)

data class Referrer(val customerId: Int, val name: String, val friends: Int, val firstVisits: Int, val rewardsMinor: Long)

/** A key another program uses to read the agenda; [key] comes only when it's made. */
data class ApiKeyItem(val id: Int, val name: String, val prefix: String, val lastUsedAt: Instant?, val revokedAt: Instant?, val createdAt: Instant, val key: String = "")

/** An address told about bookings (simulated: the deliveries are kept, not sent). */
data class WebhookItem(val id: Int, val url: String, val events: List<String>, val secret: String, val active: Boolean, val deliveries: Int)

data class WebhookDelivery(val id: Int, val event: String, val signature: String, val createdAt: Instant)

data class EmbedCode(val url: String, val iframe: String, val button: String)

data class AnswerCount(val serviceName: String, val question: String, val answer: String, val count: Int)

/** Points of a customer as money, and the number that buys a given amount. */
object Points {
    fun worth(points: Int, pointValueMinor: Long): Long = points * pointValueMinor

    /** What an attended booking earns at [perThousand] points per 1000 of the currency. */
    fun earned(priceMinor: Long, perThousand: Int): Int = if (perThousand <= 0) 0 else ((priceMinor / 100) * perThousand / 1000).toInt()

    val WEBHOOK_EVENTS = listOf("booking.created", "booking.cancelled", "booking.completed", "booking.no_show", "booking.moved", "deposit.paid")
}
