package com.fodorico.turnos.data

import com.fodorico.turnos.domain.AtRisk
import com.fodorico.turnos.domain.CustomerClub
import com.fodorico.turnos.domain.CustomerFile
import com.fodorico.turnos.domain.FoundSlot
import com.fodorico.turnos.domain.Formula
import com.fodorico.turnos.domain.FreeNow
import com.fodorico.turnos.domain.HourAmount
import com.fodorico.turnos.domain.MonthOutlook
import com.fodorico.turnos.domain.NoShowRate
import com.fodorico.turnos.domain.NoShowsBy
import com.fodorico.turnos.domain.QueueAction
import com.fodorico.turnos.domain.QueueReport
import com.fodorico.turnos.domain.QueueTool
import com.fodorico.turnos.domain.TeamPay
import com.fodorico.turnos.domain.WeekdayHours
import com.fodorico.turnos.domain.YearReport
import com.fodorico.turnos.domain.Charge
import com.fodorico.turnos.domain.ChargeReport
import com.fodorico.turnos.domain.ClockEntry
import com.fodorico.turnos.domain.ClockMonth
import com.fodorico.turnos.domain.CounterMethod
import com.fodorico.turnos.domain.Margin
import com.fodorico.turnos.domain.Membership
import com.fodorico.turnos.domain.MembershipAction
import com.fodorico.turnos.domain.NamedAmount
import com.fodorico.turnos.domain.OneUseLink
import com.fodorico.turnos.domain.OtherIncome
import com.fodorico.turnos.domain.Plan
import com.fodorico.turnos.domain.PlanInput
import com.fodorico.turnos.domain.PriceQuote
import com.fodorico.turnos.domain.PriceQuoteInput
import com.fodorico.turnos.domain.ShoppingItem
import com.fodorico.turnos.domain.Supply
import com.fodorico.turnos.domain.Todo
import java.time.LocalDate
import java.time.YearMonth

/** The panel's plans, fees, one-use links, supplies, quotes, time clock and to-dos. */
interface ClubPanel {
    /** Every plan, active or not. */
    suspend fun plans(): List<Plan>

    suspend fun createPlan(input: PlanInput): Plan

    suspend fun updatePlan(id: Int, input: PlanInput): Plan

    /** The memberships not ended, the next to renew first. */
    suspend fun memberships(): List<Membership>

    /** With [method], the first month is recorded as paid at the counter (simulated). */
    suspend fun sellMembership(customerId: Int, planId: Int, method: CounterMethod?): Membership

    suspend fun changeMembership(id: Int, action: MembershipAction): Membership

    /** The fees, newest first; [pending] keeps those still owed. */
    suspend fun charges(pending: Boolean = true): List<Charge>

    suspend fun payCharge(id: Int, method: CounterMethod): Charge

    suspend fun waiveCharge(id: Int): Charge

    suspend fun chargeReport(month: YearMonth): ChargeReport

    suspend fun otherIncome(day: LocalDate): List<OtherIncome>

    suspend fun links(): List<OneUseLink>

    suspend fun createLink(label: String, serviceId: Int?): OneUseLink

    suspend fun deleteLink(id: Int)

    suspend fun supplies(serviceId: Int): List<Supply>

    /** Replaces what the service uses: product and quantity. */
    suspend fun setSupplies(serviceId: Int, items: List<Pair<Int, Int>>): List<Supply>

    suspend fun margins(): List<Margin>

    suspend fun suppliesUsed(month: YearMonth): List<NamedAmount>

    suspend fun shoppingList(): List<ShoppingItem>

    suspend fun priceQuotes(): List<PriceQuote>

    suspend fun createPriceQuote(input: PriceQuoteInput): PriceQuote

    suspend fun deletePriceQuote(id: Int)

    /** Starts a shift, or ends the one going on. */
    suspend fun clockInOut(): ClockEntry

    suspend fun clockMonth(month: YearMonth): ClockMonth

    suspend fun todos(): List<Todo>

    suspend fun createTodo(text: String, dueOn: LocalDate?, customerId: Int?): Todo

    suspend fun setTodoDone(id: Int, done: Boolean): Todo

    suspend fun deleteTodo(id: Int)
    /** Regulars late for their next visit. */
    suspend fun atRisk(): AtRisk

    suspend fun noShowRates(by: NoShowsBy, days: Int = 90): List<NoShowRate>

    /** Money of completed visits by starting hour. */
    suspend fun revenueByHour(days: Int = 90): List<HourAmount>

    /** Services with the fewest bookings. */
    suspend fun lowDemand(days: Int = 60): List<NamedAmount>

    /** The next four weeks: free and booked hours each weekday. */
    suspend fun freeHours(): List<WeekdayHours>

    suspend fun teamPay(month: YearMonth): List<TeamPay>

    suspend fun outlook(month: YearMonth): MonthOutlook

    suspend fun yearReport(year: Int): YearReport

    /** A day's tips per professional, the shared ones halved. */
    suspend fun tipsSplit(day: LocalDate): List<NamedAmount>

    suspend fun queueReport(days: Int = 30): QueueReport

    suspend fun freeNow(): List<FreeNow>

    suspend fun queueAction(entryId: Int, action: QueueAction)

    suspend fun addToQueue(name: String, phone: String, preferential: Boolean)

    /** Closes or opens today's line, or calls the next; answers how many were told. */
    suspend fun queueTool(tool: QueueTool): Int

    suspend fun findSlots(serviceId: Int, resourceId: Int?, count: Int = 5): List<FoundSlot>

    /** Closes the rest of today and tells those booked (simulated); answers how many. */
    suspend fun closeRestOfDay(reason: String): Int

    /** Sends a message to the customers booked with a professional (simulated). */
    suspend fun notifyResourceCustomers(resourceId: Int, body: String): Int

    suspend fun customerClub(customerId: Int): CustomerClub

    suspend fun addFormula(customerId: Int, text: String): Formula

    suspend fun deleteFormula(id: Int)

    /** A PNG, JPEG, WEBP or PDF of 2 MB at most. */
    suspend fun addCustomerFile(customerId: Int, name: String, contentType: String, data: ByteArray): CustomerFile

    suspend fun deleteCustomerFile(id: Int)
}
