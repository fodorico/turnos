package com.fodorico.turnos.data

import com.fodorico.turnos.domain.CheckedIn
import com.fodorico.turnos.domain.ClassTime
import com.fodorico.turnos.domain.CustomerInput
import com.fodorico.turnos.domain.GiftCardBalance
import com.fodorico.turnos.domain.GiftCardBought
import com.fodorico.turnos.domain.LinkInfo
import com.fodorico.turnos.domain.MyBooking
import com.fodorico.turnos.domain.NextFreeDay
import com.fodorico.turnos.domain.OpenSpot
import com.fodorico.turnos.domain.OtherBooking
import com.fodorico.turnos.domain.PackageBought
import com.fodorico.turnos.domain.ProSoonest
import com.fodorico.turnos.domain.PublicQuote
import com.fodorico.turnos.domain.ReviewSort
import com.fodorico.turnos.domain.ReviewsPage
import java.time.LocalDate

/** The customer's side beyond booking: gift cards, packages, classes, shared places, quotes and more. */
interface VisitBooker {
    suspend fun soonestByPro(slug: String, serviceId: Int): List<ProSoonest>

    suspend fun link(code: String): LinkInfo

    /** Counts a visit to the business page, for its report. */
    suspend fun recordView(slug: String)

    /** Pays a gift card (simulated) and answers its code. */
    /** With [recipientPhone] and [deliverAt], the code reaches the recipient then (simulated). */
    suspend fun buyGiftCard(slug: String, amountMinor: Long, buyer: CustomerInput, recipient: String, message: String, recipientPhone: String? = null, deliverAt: java.time.Instant? = null): GiftCardBought

    suspend fun checkGiftCard(slug: String, code: String): GiftCardBalance

    /** Pays a package of sessions (simulated). */
    /** With [giftTo], the sessions are a present for that person. */
    suspend fun buyPackage(slug: String, packageId: Int, buyer: CustomerInput, giftTo: CustomerInput? = null, message: String = ""): PackageBought

    suspend fun classes(slug: String, days: Int = 14): List<ClassTime>

    suspend fun openSpots(slug: String): List<OpenSpot>

    /** Offers places of a group booking to others; 0 takes them back. */
    suspend fun shareSpots(token: String, spots: Int, note: String): MyBooking

    suspend fun publicQuote(code: String): PublicQuote

    suspend fun nextFreeDay(slug: String, serviceId: Int, resourceId: Int?, fromDay: LocalDate?): NextFreeDay

    suspend fun setBookingNote(token: String, note: String): MyBooking

    suspend fun runningLate(token: String, minutes: Int): MyBooking

    suspend fun setMessagesOff(token: String, off: Boolean): MyBooking

    suspend fun setContactPreference(token: String, preference: String): MyBooking

    suspend fun otherBookings(token: String): List<OtherBooking>

    /** At the door: by the phone they booked with or the booking's code. */
    suspend fun checkIn(slug: String, phone: String?, code: String): CheckedIn

    suspend fun reviewsPage(slug: String, offset: Int, sort: ReviewSort, stars: Int?): ReviewsPage

    /** A reference picture for the booking (PNG, JPEG or WEBP, up to 2 MB). */
    suspend fun addBookingPhoto(token: String, contentType: String, data: ByteArray): MyBooking
}
