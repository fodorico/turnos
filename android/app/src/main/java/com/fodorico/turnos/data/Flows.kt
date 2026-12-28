package com.fodorico.turnos.data

import com.fodorico.turnos.domain.Automation
import com.fodorico.turnos.domain.PriceSchedule
import com.fodorico.turnos.domain.Service
import com.fodorico.turnos.domain.FinderStep
import com.fodorico.turnos.domain.FormRequest
import com.fodorico.turnos.domain.IntakeForm

/** The panel's tools of tanda 123: automations and consultation forms. */
interface FlowsPanel {
    suspend fun automations(): List<Automation>

    /** 422 `does_nothing` when it sends, tags and gives nothing. */
    suspend fun saveAutomation(automation: Automation): Automation

    suspend fun deleteAutomation(id: Int)

    suspend fun intakeForms(): List<IntakeForm>

    /** 422 `invalid_options` when a choice question has fewer than 2 options. */
    suspend fun saveIntakeForm(form: IntakeForm): IntakeForm

    suspend fun deleteIntakeForm(id: Int)

    /** Sends the form's link to the customer now (simulated). */
    suspend fun sendIntakeForm(formId: Int, customerId: Int): FormRequest

    suspend fun formRequests(customerId: Int? = null, formId: Int? = null): List<FormRequest>

    /** The "help me choose" guide of the booking page. */
    suspend fun finder(): List<FinderStep>

    suspend fun saveFinder(steps: List<FinderStep>): List<FinderStep>

    /** A raise for a day after today; 422 `past_date` otherwise. [roundTo] is in whole units. */
    suspend fun schedulePrices(percent: Double, category: String, roundTo: Int, includeProfessionals: Boolean, applyOn: java.time.LocalDate): PriceSchedule

    suspend fun priceSchedules(): List<PriceSchedule>

    suspend fun deletePriceSchedule(id: Int)

    /** A service made of 2 to 5 others, one after the other, with a discount. */
    suspend fun makeCombo(name: String, serviceIds: List<Int>, discountPercent: Int): Service

    /** How late the team is running today, in minutes; 0 is on time. */
    suspend fun delayToday(): Int

    /** Sets today's delay (0 to 240); with [tell], messages today's customers still to come
     * (simulated) and returns how many. */
    suspend fun setDelayToday(minutes: Int, tell: Boolean): Int
}
