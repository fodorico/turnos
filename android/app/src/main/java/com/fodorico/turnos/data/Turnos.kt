package com.fodorico.turnos.data

import com.fodorico.turnos.domain.Block
import com.fodorico.turnos.domain.Booking
import com.fodorico.turnos.domain.BookingStatus
import com.fodorico.turnos.domain.Business
import com.fodorico.turnos.domain.BusinessSettings
import com.fodorico.turnos.domain.CustomerCard
import com.fodorico.turnos.domain.CustomerInput
import com.fodorico.turnos.domain.CustomerUpdate
import com.fodorico.turnos.domain.HoursRange
import com.fodorico.turnos.domain.Message
import com.fodorico.turnos.domain.Report
import com.fodorico.turnos.domain.Review
import com.fodorico.turnos.domain.StaffMember
import com.fodorico.turnos.domain.WaitlistEntry
import com.fodorico.turnos.domain.WeeklySeries
import com.fodorico.turnos.domain.MockPayment
import com.fodorico.turnos.domain.MyBooking
import com.fodorico.turnos.domain.NewBooking
import com.fodorico.turnos.domain.PublicBusiness
import com.fodorico.turnos.domain.Resource
import com.fodorico.turnos.domain.Service
import com.fodorico.turnos.domain.ServiceInput
import com.fodorico.turnos.domain.Slot
import java.time.Instant
import java.time.LocalDate

/** A business's side: its agenda, services and resources. */
interface Panel {
    suspend fun business(): Business

    suspend fun updateBusiness(settings: BusinessSettings): Business

    /** Stretches the whole business is closed, earliest first. */
    suspend fun closures(): List<Block>

    suspend fun addClosure(startsAt: Instant, endsAt: Instant, reason: String): Block

    suspend fun deleteClosure(id: Int)

    /** A resource's time off, earliest first. */
    suspend fun timeOff(resourceId: Int): List<Block>

    suspend fun addTimeOff(resourceId: Int, startsAt: Instant, endsAt: Instant, reason: String): Block

    suspend fun deleteTimeOff(resourceId: Int, id: Int)

    /** Bookings starting on [day] in the business's local time, earliest first. */
    suspend fun bookings(day: LocalDate): List<Booking>

    suspend fun setStatus(id: Int, status: BookingStatus, depositPaid: Boolean? = null, refundDue: Boolean? = null): Booking

    /** Booked by the business itself: confirmed and without a deposit. */
    suspend fun book(serviceId: Int, resourceId: Int, startsAt: Instant, customer: CustomerInput, note: String): Booking

    suspend fun move(id: Int, startsAt: Instant, resourceId: Int?): Booking

    /** The same booking every [everyWeeks] weeks, [count] times, skipping times already taken. */
    suspend fun bookWeekly(
        serviceId: Int,
        resourceId: Int,
        startsAt: Instant,
        customer: CustomerInput,
        note: String,
        count: Int,
        everyWeeks: Int = 1,
    ): WeeklySeries

    /** Cancels this booking and its series' later active ones; how many. */
    suspend fun cancelSeries(bookingId: Int): Int

    /** By name; [search] matches name, phone or email, [tag] one tag. */
    suspend fun customers(search: String = "", tag: String? = null): List<CustomerCard>

    /** With their history. */
    suspend fun customer(id: Int): CustomerCard

    suspend fun updateCustomer(id: Int, update: CustomerUpdate): CustomerCard

    /** The outbox, newest first. */
    suspend fun messages(): List<Message>

    /** Who waits for a time, from today on. */
    suspend fun waitlist(): List<WaitlistEntry>

    suspend fun deleteWaitlistEntry(id: Int)

    suspend fun reviews(): List<Review>

    suspend fun setReviewHidden(id: Int, hidden: Boolean): List<Review>

    /** Owner only. */
    suspend fun report(from: LocalDate, to: LocalDate): Report

    suspend fun staff(): List<StaffMember>

    /** Owner only: an account for someone on the team, with the password they'll sign in with. */
    suspend fun addStaff(email: String, fullName: String, password: String): StaffMember

    suspend fun setStaffActive(id: Int, active: Boolean): StaffMember

    /** Owner only: the agenda as a calendar feed to subscribe to. */
    suspend fun calendarUrl(): String

    /** A new address; the old one stops working. */
    suspend fun rotateCalendar(): String

    suspend fun services(): List<Service>

    suspend fun createService(input: ServiceInput): Service

    suspend fun updateService(id: Int, input: ServiceInput): Service

    suspend fun resources(): List<Resource>

    suspend fun createResource(name: String, kind: String): Resource

    suspend fun setResourceActive(id: Int, active: Boolean): Resource

    /** Replaces the resource's weekly hours. */
    suspend fun replaceHours(id: Int, hours: List<HoursRange>): Resource
}

/** A customer's side: a business's page, its free times and their own bookings. */
interface Booker {
    suspend fun business(slug: String): PublicBusiness

    suspend fun availability(slug: String, serviceId: Int, day: LocalDate, resourceId: Int?): List<Slot>

    /** [answers] go one per question of the service, in order. */
    suspend fun book(
        slug: String,
        serviceId: Int,
        resourceId: Int?,
        startsAt: Instant,
        customer: CustomerInput,
        note: String,
        answers: List<String> = emptyList(),
    ): NewBooking

    suspend fun myBooking(token: String): MyBooking

    /** Rate a booking they came to, once. */
    suspend fun review(token: String, rating: Int, comment: String): MyBooking

    /** The customer says they're coming. */
    suspend fun confirmAttendance(token: String): MyBooking

    /** Hear when a time frees up on [day] for the service. */
    suspend fun joinWaitlist(slug: String, serviceId: Int, day: LocalDate, customer: CustomerInput)

    suspend fun cancel(token: String): MyBooking

    suspend fun move(token: String, startsAt: Instant, resourceId: Int?): MyBooking

    /** A new checkout for a pending deposit, e.g. after a rejected card. */
    suspend fun pay(token: String): MyBooking

    suspend fun mockPayment(reference: String): MockPayment

    suspend fun completeMockPayment(reference: String, approved: Boolean): MockPayment
}

/** The server said no; [code] is its reason (e.g. `slot_taken`). */
class TurnosException(val status: Int, val code: String?) : Exception("HTTP $status ${code.orEmpty()}".trim())
