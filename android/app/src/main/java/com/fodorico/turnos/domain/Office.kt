package com.fodorico.turnos.domain

import java.time.Instant
import java.time.LocalDate

data class TagCount(val tag: String, val count: Int)

/** Two customers that look like the same person. */
data class DuplicatePair(val keepId: Int, val keepName: String, val otherId: Int, val otherName: String, val reason: String)

data class ImportSkip(val line: Int, val reason: String)

data class ImportResult(val created: Int, val updated: Int, val skipped: List<ImportSkip>)

/** A past booking with money still to take. */
data class UnpaidBooking(
    val bookingId: Int,
    val startsAt: Instant,
    val customerId: Int,
    val customerName: String,
    val customerPhone: String,
    val serviceName: String,
    val priceMinor: Long,
    val dueMinor: Long,
)

data class DayCancelled(val cancelled: Int, val closed: Boolean)

data class DayReassigned(val moved: Int, val kept: Int)

data class BulkPriced(val services: Int, val professionalPrices: Int)

data class ServicesImported(val created: Int, val skipped: Int)

/** A message the server sent to the team (simulated). */
data class StaffMessage(val id: Int, val kind: String, val to: String, val body: String, val createdAt: Instant)

/** A customer whose first visit was this week of the year, some years ago. */
data class Anniversary(val customerId: Int, val fullName: String, val phone: String, val firstVisit: LocalDate, val acceptsMarketing: Boolean)

data class ExpiringPackage(
    val id: Int,
    val customerId: Int,
    val customerName: String,
    val customerPhone: String,
    val packageName: String,
    val sessionsLeft: Int,
    val expiresAt: Instant,
)

data class FixedCopied(val copied: Int, val skipped: Int)

/** A device signed in to the account. */
data class AccountSession(val id: Int, val createdAt: Instant, val expiresAt: Instant, val device: String, val current: Boolean)
