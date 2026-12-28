package com.fodorico.turnos.data.remote

import com.fodorico.turnos.data.FlowsPanel
import com.fodorico.turnos.domain.Answer
import com.fodorico.turnos.domain.Automation
import com.fodorico.turnos.domain.PriceSchedule
import com.fodorico.turnos.domain.Service
import com.fodorico.turnos.domain.FinderStep
import com.fodorico.turnos.domain.FormRequest
import com.fodorico.turnos.domain.IntakeForm
import org.json.JSONArray
import org.json.JSONObject
import java.time.OffsetDateTime

/** The server's side of [FlowsPanel]. */
class RemoteFlows(private val api: ApiClient, private val token: String) : FlowsPanel {
    private fun JSONObject.time(key: String) = if (!has(key) || isNull(key)) null else OffsetDateTime.parse(getString(key)).toInstant()

    private fun JSONArray.objects(): List<JSONObject> = (0 until length()).map { getJSONObject(it) }

    private fun automation(json: JSONObject) = Automation(
        json.getInt("id"), json.getString("name"), json.getString("trigger"),
        if (json.isNull("service_id")) null else json.getInt("service_id"), json.optInt("delay_hours"), json.optString("message"),
        json.optString("add_tag"), json.optInt("give_points"), json.optBoolean("is_active", true), json.optInt("runs"), json.time("last_run_at"),
    )

    private fun form(json: JSONObject) = IntakeForm(
        json.getInt("id"), json.getString("name"), json.optString("intro"), TurnosJson.questions(json.optJSONArray("fields")),
        json.optJSONArray("service_ids")?.let { a -> (0 until a.length()).map(a::getInt) }.orEmpty(), json.optInt("every_days"),
        json.optBoolean("ask_name"), json.optBoolean("is_active", true), json.optInt("sent"), json.optInt("filled"),
    )

    private fun request(json: JSONObject) = FormRequest(
        json.getInt("id"), json.getInt("form_id"), json.getString("form_name"), json.getInt("customer_id"), json.getString("customer_name"),
        if (json.isNull("booking_id")) null else json.getInt("booking_id"), json.getString("url"),
        json.getJSONArray("answers").objects().map { Answer(it.getString("question"), it.optString("answer")) },
        json.optString("signed_name"), json.time("done_at"),
    )

    private fun automationJson(a: Automation) = JSONObject().put("name", a.name).put("trigger", a.trigger)
        .put("service_id", a.serviceId ?: JSONObject.NULL).put("delay_hours", a.delayHours).put("message", a.message)
        .put("add_tag", a.addTag).put("give_points", a.givePoints).put("is_active", a.active)

    override suspend fun automations(): List<Automation> = (api.get("/api/automations", token) as JSONArray).objects().map(::automation)

    override suspend fun saveAutomation(automation: Automation): Automation = automation(
        if (automation.id == 0) {
            api.post("/api/automations", automationJson(automation), token)
        } else {
            api.put("/api/automations/${automation.id}", automationJson(automation), token)
        } as JSONObject,
    )

    override suspend fun deleteAutomation(id: Int) {
        api.delete("/api/automations/$id", token)
    }

    override suspend fun intakeForms(): List<IntakeForm> = (api.get("/api/forms", token) as JSONArray).objects().map(::form)

    override suspend fun saveIntakeForm(form: IntakeForm): IntakeForm {
        val body = JSONObject().put("name", form.name).put("intro", form.intro).put("fields", TurnosJson.questionsJson(form.fields))
            .put("service_ids", JSONArray(form.serviceIds)).put("every_days", form.everyDays).put("ask_name", form.askName).put("is_active", form.active)
        return form(if (form.id == 0) api.post("/api/forms", body, token) as JSONObject else api.put("/api/forms/${form.id}", body, token) as JSONObject)
    }

    override suspend fun deleteIntakeForm(id: Int) {
        api.delete("/api/forms/$id", token)
    }

    override suspend fun sendIntakeForm(formId: Int, customerId: Int): FormRequest =
        request(api.post("/api/forms/$formId/send", JSONObject().put("customer_id", customerId), token) as JSONObject)

    override suspend fun finder(): List<FinderStep> = TurnosJson.finder((api.get("/api/business", token) as JSONObject).optJSONArray("finder"))

    override suspend fun saveFinder(steps: List<FinderStep>): List<FinderStep> =
        TurnosJson.finder((api.patch("/api/business", JSONObject().put("finder", TurnosJson.finderJson(steps)), token) as JSONObject).optJSONArray("finder"))

    private fun schedule(json: JSONObject) = PriceSchedule(
        json.getInt("id"), json.getDouble("percent"), json.optString("category"), json.optInt("round_to", 1),
        json.optBoolean("include_professionals", true), java.time.LocalDate.parse(json.getString("apply_on")), json.time("applied_at"),
    )

    override suspend fun schedulePrices(percent: Double, category: String, roundTo: Int, includeProfessionals: Boolean, applyOn: java.time.LocalDate): PriceSchedule =
        schedule(
            api.post(
                "/api/price-schedules",
                JSONObject().put("percent", percent).put("category", category).put("round_to", roundTo)
                    .put("include_professionals", includeProfessionals).put("apply_on", applyOn.toString()),
                token,
            ) as JSONObject,
        )

    override suspend fun priceSchedules(): List<PriceSchedule> = (api.get("/api/price-schedules", token) as JSONArray).objects().map(::schedule)

    override suspend fun deletePriceSchedule(id: Int) {
        api.delete("/api/price-schedules/$id", token)
    }

    override suspend fun makeCombo(name: String, serviceIds: List<Int>, discountPercent: Int): Service = TurnosJson.service(
        api.post("/api/services/combo", JSONObject().put("name", name).put("service_ids", JSONArray(serviceIds)).put("discount_percent", discountPercent), token) as JSONObject,
    )

    override suspend fun formRequests(customerId: Int?, formId: Int?): List<FormRequest> {
        val query = listOfNotNull(customerId?.let { "customer_id=$it" }, formId?.let { "form_id=$it" }).joinToString("&")
        return (api.get("/api/form-requests" + if (query.isEmpty()) "" else "?$query", token) as JSONArray).objects().map(::request)
    }

    override suspend fun delayToday(): Int = (api.get("/api/business/delay", token) as JSONObject).getInt("minutes")

    override suspend fun setDelayToday(minutes: Int, tell: Boolean): Int =
        (api.put("/api/business/delay", JSONObject().put("minutes", minutes).put("tell", tell), token) as JSONObject).getInt("told")
}
