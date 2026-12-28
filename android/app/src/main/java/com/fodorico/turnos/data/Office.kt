package com.fodorico.turnos.data

import com.fodorico.turnos.domain.AccountSession
import com.fodorico.turnos.domain.Anniversary
import com.fodorico.turnos.domain.Booking
import com.fodorico.turnos.domain.BulkPriced
import com.fodorico.turnos.domain.Coupon
import com.fodorico.turnos.domain.CouponKind
import com.fodorico.turnos.domain.DayCancelled
import com.fodorico.turnos.domain.DayReassigned
import com.fodorico.turnos.domain.DuplicatePair
import com.fodorico.turnos.domain.ExpiringPackage
import com.fodorico.turnos.domain.FixedCopied
import com.fodorico.turnos.domain.ImportResult
import com.fodorico.turnos.domain.ServicesImported
import com.fodorico.turnos.domain.StaffMessage
import com.fodorico.turnos.domain.TagCount
import com.fodorico.turnos.domain.UnpaidBooking
import java.time.Instant
import java.time.LocalDate
import java.time.YearMonth

/** The panel's back office: customers in bulk, booking fixes, whole days, prices, team, account. */
interface OfficePanel {
    suspend fun customerTags(): List<TagCount>

    /** Adds [tag] to these customers; answers how many changed. */
    suspend fun tagCustomers(customerIds: List<Int>, tag: String): Int

    suspend fun renameTag(tag: String, to: String): Int

    suspend fun duplicates(): List<DuplicatePair>

    /** Moves everything of [otherId] onto [intoId] and removes [otherId]. */
    suspend fun mergeCustomers(otherId: Int, intoId: Int)

    /** Adds credit (negative takes it away); answers the customer's credit after it. */
    suspend fun changeCredit(customerId: Int, amountMinor: Long, reason: String): Long

    suspend fun cancelUpcoming(customerId: Int, reason: String): Int

    /** Removes the customer's personal data for good; their bookings stay without it. */
    suspend fun eraseCustomer(customerId: Int)

    suspend fun eraseInactive(months: Int): Int

    /** A CSV with a header: nombre, telefono, email, etiquetas, notas. */
    suspend fun importCustomers(csv: String): ImportResult

    /** Every customer as contacts (vCard). */
    suspend fun exportContacts(): String

    suspend fun unpaid(): List<UnpaidBooking>

    /** Marks the confirmed bookings already over as attended; answers how many. */
    suspend fun completePast(): Int

    suspend fun resendConfirmation(bookingId: Int)

    suspend fun changePrice(bookingId: Int, priceMinor: Long, reason: String): Booking

    suspend fun changeDuration(bookingId: Int, minutes: Int): Booking

    /** Offers the customer another time; they accept or not on their booking's page. */
    suspend fun proposeTime(bookingId: Int, startsAt: Instant): Booking

    suspend fun setFlag(bookingId: Int, flagged: Boolean): Booking

    suspend fun setLabels(bookingId: Int, labels: List<String>): Booking

    /** Cancels the day's bookings, telling each customer; [close] closes the day too. */
    suspend fun cancelDay(day: LocalDate, reason: String, close: Boolean): DayCancelled

    /** Moves one professional's bookings of the day to another where free. */
    suspend fun reassignDay(day: LocalDate, fromResourceId: Int, toResourceId: Int, notify: Boolean): DayReassigned

    /** Raises (or lowers) the prices by [percent], rounded to [roundTo] in minor units. */
    suspend fun bulkPrices(percent: Double, category: String, roundTo: Int, includeProfessionals: Boolean): BulkPriced

    suspend fun reorderServices(ids: List<Int>)

    /** A CSV with a header: nombre, minutos, precio, categoria. */
    suspend fun importServices(csv: String): ServicesImported

    suspend fun approveTimeOff(resourceId: Int, timeOffId: Int)

    suspend fun staffMessages(): List<StaffMessage>

    suspend fun cancelMessage(id: Int)

    suspend fun anniversaries(): List<Anniversary>

    /** Greets this week's anniversaries who accept promotions (simulated). */
    suspend fun sendAnniversaries(): Int

    suspend fun couponBatch(prefix: String, count: Int, kind: CouponKind, value: Long, validUntil: LocalDate?): List<Coupon>

    suspend fun expiringPackages(days: Int = 14): List<ExpiringPackage>

    suspend fun copyFixedExpenses(month: YearMonth): FixedCopied

    /** Gives a counter payment to another professional. */
    suspend fun reassignPayment(paymentId: Int, resourceId: Int)

    suspend fun changePassword(current: String, new: String)

    suspend fun sessions(): List<AccountSession>

    suspend fun closeOtherSessions(): Int

    suspend fun exportBusiness(): String

    suspend fun exportBookings(from: LocalDate, to: LocalDate): String

    suspend fun exportReviews(): String
}
