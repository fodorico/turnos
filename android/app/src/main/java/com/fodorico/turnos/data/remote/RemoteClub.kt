package com.fodorico.turnos.data.remote

import com.fodorico.turnos.data.ClubPanel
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
import org.json.JSONArray
import org.json.JSONObject
import java.time.LocalDate
import java.time.YearMonth

/** The server's side of [ClubPanel]. */
class RemoteClub(private val api: ApiClient, private val token: String) : ClubPanel {
    private fun firstDay(month: YearMonth) = month.atDay(1).toString()

    override suspend fun plans(): List<Plan> = ClubJson.plans(api.get("/api/plans", token) as JSONArray)

    override suspend fun createPlan(input: PlanInput): Plan = ClubJson.plan(api.post("/api/plans", ClubJson.planBody(input), token) as JSONObject)

    override suspend fun updatePlan(id: Int, input: PlanInput): Plan =
        ClubJson.plan(api.patch("/api/plans/$id", ClubJson.planBody(input).put("is_active", input.active), token) as JSONObject)

    override suspend fun memberships(): List<Membership> = ClubJson.memberships(api.get("/api/memberships", token) as JSONArray)

    override suspend fun sellMembership(customerId: Int, planId: Int, method: CounterMethod?): Membership {
        val body = JSONObject().put("customer_id", customerId).put("plan_id", planId).put("method", method?.api ?: JSONObject.NULL)
        return ClubJson.membership(api.post("/api/memberships", body, token) as JSONObject)
    }

    override suspend fun changeMembership(id: Int, action: MembershipAction): Membership =
        ClubJson.membership(api.post("/api/memberships/$id/${action.api}", null, token) as JSONObject)

    override suspend fun charges(pending: Boolean): List<Charge> = ClubJson.charges(api.get("/api/charges?pending=$pending", token) as JSONArray)

    override suspend fun payCharge(id: Int, method: CounterMethod): Charge =
        ClubJson.charge(api.post("/api/charges/$id/pay", JSONObject().put("method", method.api), token) as JSONObject)

    override suspend fun waiveCharge(id: Int): Charge = ClubJson.charge(api.post("/api/charges/$id/waive", null, token) as JSONObject)

    override suspend fun chargeReport(month: YearMonth): ChargeReport =
        ClubJson.chargeReport(api.get("/api/charges/report?month=${firstDay(month)}", token) as JSONObject)

    override suspend fun otherIncome(day: LocalDate): List<OtherIncome> = ClubJson.otherIncome(api.get("/api/other-income?day=$day", token) as JSONArray)

    override suspend fun links(): List<OneUseLink> = ClubJson.links(api.get("/api/links", token) as JSONArray)

    override suspend fun createLink(label: String, serviceId: Int?): OneUseLink =
        ClubJson.link(api.post("/api/links", JSONObject().put("label", label).put("service_id", serviceId ?: JSONObject.NULL), token) as JSONObject)

    override suspend fun deleteLink(id: Int) {
        api.delete("/api/links/$id", token)
    }

    override suspend fun supplies(serviceId: Int): List<Supply> = ClubJson.supplies(api.get("/api/services/$serviceId/supplies", token) as JSONArray)

    override suspend fun setSupplies(serviceId: Int, items: List<Pair<Int, Int>>): List<Supply> =
        ClubJson.supplies(api.put("/api/services/$serviceId/supplies", ClubJson.suppliesBody(items), token) as JSONArray)

    override suspend fun margins(): List<Margin> = ClubJson.margins(api.get("/api/reports/margins", token) as JSONArray)

    override suspend fun suppliesUsed(month: YearMonth): List<NamedAmount> =
        ClubJson.named(api.get("/api/reports/supplies-used?month=${firstDay(month)}", token) as JSONArray)

    override suspend fun shoppingList(): List<ShoppingItem> = ClubJson.shopping(api.get("/api/products/shopping-list", token) as JSONArray)

    override suspend fun priceQuotes(): List<PriceQuote> = ClubJson.quotes(api.get("/api/quotes", token) as JSONArray)

    override suspend fun createPriceQuote(input: PriceQuoteInput): PriceQuote =
        ClubJson.quote(api.post("/api/quotes", ClubJson.quoteBody(input), token) as JSONObject)

    override suspend fun deletePriceQuote(id: Int) {
        api.delete("/api/quotes/$id", token)
    }

    override suspend fun clockInOut(): ClockEntry = ClubJson.clockEntry(api.post("/api/team/clock", null, token) as JSONObject)

    override suspend fun clockMonth(month: YearMonth): ClockMonth = ClubJson.clockMonth(api.get("/api/team/clock?month=$month", token) as JSONObject)

    override suspend fun todos(): List<Todo> = ClubJson.todos(api.get("/api/todos", token) as JSONArray)

    override suspend fun createTodo(text: String, dueOn: LocalDate?, customerId: Int?): Todo {
        val body = JSONObject().put("text", text).put("due_on", dueOn?.toString() ?: JSONObject.NULL).put("customer_id", customerId ?: JSONObject.NULL)
        return ClubJson.todo(api.post("/api/todos", body, token) as JSONObject)
    }

    override suspend fun setTodoDone(id: Int, done: Boolean): Todo = ClubJson.todo(api.patch("/api/todos/$id", JSONObject().put("done", done), token) as JSONObject)

    override suspend fun deleteTodo(id: Int) {
        api.delete("/api/todos/$id", token)
    }
    override suspend fun atRisk(): AtRisk = ClubReportsJson.atRisk(api.get("/api/reports/at-risk", token) as JSONObject)

    override suspend fun noShowRates(by: NoShowsBy, days: Int): List<NoShowRate> =
        ClubReportsJson.rates(api.get("/api/reports/no-shows?by=${by.api}&days=$days", token) as JSONArray)

    override suspend fun revenueByHour(days: Int): List<HourAmount> = ClubReportsJson.hours(api.get("/api/reports/by-hour?days=$days", token) as JSONArray)

    override suspend fun lowDemand(days: Int): List<NamedAmount> = ClubJson.named(api.get("/api/reports/low-demand?days=$days", token) as JSONArray)

    override suspend fun freeHours(): List<WeekdayHours> = ClubReportsJson.weekdays(api.get("/api/reports/free-hours", token) as JSONArray)

    override suspend fun teamPay(month: YearMonth): List<TeamPay> = ClubReportsJson.teamPay(api.get("/api/reports/team-pay?month=${firstDay(month)}", token) as JSONArray)

    override suspend fun outlook(month: YearMonth): MonthOutlook = ClubReportsJson.outlook(api.get("/api/reports/outlook?month=${firstDay(month)}", token) as JSONObject)

    override suspend fun yearReport(year: Int): YearReport = ClubReportsJson.year(api.get("/api/reports/year?year=$year", token) as JSONObject)

    override suspend fun tipsSplit(day: LocalDate): List<NamedAmount> = ClubJson.named(api.get("/api/cash/tips-split?day=$day", token) as JSONArray)

    override suspend fun queueReport(days: Int): QueueReport = ClubReportsJson.queueReport(api.get("/api/queue/report?days=$days", token) as JSONObject)

    override suspend fun freeNow(): List<FreeNow> = ClubReportsJson.freeNow(api.get("/api/queue/free-now", token) as JSONArray)

    override suspend fun queueAction(entryId: Int, action: QueueAction) {
        api.post("/api/queue/$entryId/${action.api}", null, token)
    }

    override suspend fun addToQueue(name: String, phone: String, preferential: Boolean) {
        api.post("/api/queue", JSONObject().put("name", name).put("phone", phone).put("preferential", preferential), token)
    }

    override suspend fun queueTool(tool: QueueTool): Int = (api.post("/api/queue-tools/${tool.api}", null, token) as JSONObject).getInt("sent")

    override suspend fun findSlots(serviceId: Int, resourceId: Int?, count: Int): List<FoundSlot> {
        val resource = resourceId?.let { "&resource_id=$it" }.orEmpty()
        return ClubReportsJson.slots(api.get("/api/club/find-slots?service_id=$serviceId$resource&count=$count", token) as JSONArray)
    }

    override suspend fun closeRestOfDay(reason: String): Int =
        (api.post("/api/club/close-rest", JSONObject().put("reason", reason), token) as JSONObject).getInt("sent")

    override suspend fun notifyResourceCustomers(resourceId: Int, body: String): Int =
        (api.post("/api/club/notify-resource", JSONObject().put("resource_id", resourceId).put("body", body), token) as JSONObject).getInt("sent")

    override suspend fun customerClub(customerId: Int): CustomerClub = ClubReportsJson.club(api.get("/api/customers/$customerId/club", token) as JSONObject)

    override suspend fun addFormula(customerId: Int, text: String): Formula =
        ClubReportsJson.formula(api.post("/api/customers/$customerId/formulas", JSONObject().put("text", text), token) as JSONObject)

    override suspend fun deleteFormula(id: Int) {
        api.delete("/api/formulas/$id", token)
    }

    override suspend fun addCustomerFile(customerId: Int, name: String, contentType: String, data: ByteArray): CustomerFile {
        val body = JSONObject().put("name", name).put("content_type", contentType).put("data", java.util.Base64.getEncoder().encodeToString(data))
        return ClubReportsJson.file(api.post("/api/customers/$customerId/files", body, token) as JSONObject)
    }

    override suspend fun deleteCustomerFile(id: Int) {
        api.delete("/api/customer-files/$id", token)
    }
}
