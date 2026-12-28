package com.fodorico.turnos.data.remote

import com.fodorico.turnos.data.ToolboxPanel
import com.fodorico.turnos.domain.Booking
import com.fodorico.turnos.domain.BudgetLine
import com.fodorico.turnos.domain.ChecklistDay
import com.fodorico.turnos.domain.ChecklistItem
import com.fodorico.turnos.domain.CustomerExtras
import com.fodorico.turnos.domain.CustomerInput
import com.fodorico.turnos.domain.FamilyMember
import com.fodorico.turnos.domain.HistoryEntry
import com.fodorico.turnos.domain.MoreReports
import com.fodorico.turnos.domain.NpsSummary
import com.fodorico.turnos.domain.OrderLine
import com.fodorico.turnos.domain.OrderLineInput
import com.fodorico.turnos.domain.PayLink
import com.fodorico.turnos.domain.Poll
import com.fodorico.turnos.domain.PollClosed
import com.fodorico.turnos.domain.PollOption
import com.fodorico.turnos.domain.PollOptionInput
import com.fodorico.turnos.domain.PublicPayLink
import com.fodorico.turnos.domain.PublicPoll
import com.fodorico.turnos.domain.PurchaseOrder
import com.fodorico.turnos.domain.SearchHit
import com.fodorico.turnos.domain.ServicePref
import com.fodorico.turnos.domain.StockMove
import com.fodorico.turnos.domain.StockReason
import com.fodorico.turnos.domain.StockReport
import com.fodorico.turnos.domain.TeamRank
import org.json.JSONArray
import org.json.JSONObject
import java.net.URLEncoder
import java.time.Instant
import java.time.LocalDate
import java.time.OffsetDateTime
import java.time.YearMonth

/** Reads the JSON of tanda 121 into the app's models. */
object ToolboxJson {
    private fun JSONObject.at(key: String): Instant = OffsetDateTime.parse(getString(key)).toInstant()

    private fun JSONObject.atOrNull(key: String): Instant? = if (!has(key) || isNull(key)) null else at(key)

    private fun JSONObject.intOrNull(key: String): Int? = if (!has(key) || isNull(key)) null else getInt(key)

    private fun JSONObject.longOrNull(key: String): Long? = if (!has(key) || isNull(key)) null else getLong(key)

    inline fun <T> JSONArray?.mapAll(read: (JSONObject) -> T): List<T> = if (this == null) emptyList() else (0 until length()).map { read(getJSONObject(it)) }

    private fun JSONArray?.strings(): List<String> = if (this == null) emptyList() else (0 until length()).map { getString(it) }

    fun member(json: JSONObject) = FamilyMember(json.getInt("id"), json.getString("full_name"), json.optString("phone"))

    fun pref(json: JSONObject) = ServicePref(
        json.getInt("service_id"), json.getString("service_name"), json.getInt("customer_id"), json.getString("customer_name"),
        json.intOrNull("duration_minutes"), json.longOrNull("price_minor"), json.getInt("list_duration_minutes"), json.getLong("list_price_minor"),
        json.optString("note"),
    )

    fun payLink(json: JSONObject) = PayLink(
        json.getInt("id"), json.getString("code"), json.getString("concept"), json.getLong("amount_minor"), json.getString("currency"),
        json.intOrNull("customer_id"), json.optString("customer_name"), json.atOrNull("expires_at"), json.atOrNull("paid_at"),
        json.optString("paid_by"), json.getString("status"), json.optString("url"), json.optString("share_text"), json.at("created_at"),
    )

    fun extras(json: JSONObject) = CustomerExtras(
        if (json.isNull("family_of") || !json.has("family_of")) null else member(json.getJSONObject("family_of")),
        json.optJSONArray("family").mapAll(::member),
        json.optString("tier"),
        json.optInt("tier_percent"),
        json.optLong("year_spent_minor"),
        json.optJSONArray("prefs").mapAll(::pref),
        json.optJSONArray("pay_links").mapAll(::payLink),
    )

    fun option(json: JSONObject) = PollOption(
        json.at("starts_at"), json.getInt("minutes"), json.optInt("cap"), json.optInt("yes"), json.optInt("maybe"),
        json.optJSONArray("names").strings(), json.optBoolean("full"),
    )

    fun poll(json: JSONObject) = Poll(
        json.getInt("id"), json.getString("code"), json.getString("title"), json.optString("note"),
        json.getJSONArray("options").mapAll(::option), json.atOrNull("closes_at"), json.optBoolean("closed"), json.intOrNull("chosen"),
        json.optInt("votes"), json.optInt("none_fit"), json.optString("url"), json.optString("share_text"),
    )

    fun publicPoll(json: JSONObject) = PublicPoll(
        json.getString("business_name"), json.getString("title"), json.optString("note"), json.getJSONArray("options").mapAll(::option),
        json.optBoolean("closed"), json.intOrNull("chosen"), json.atOrNull("closes_at"), json.optString("timezone"),
    )

    fun order(json: JSONObject) = PurchaseOrder(
        json.getInt("id"), json.optString("supplier"), json.optString("supplier_phone"), json.optString("note"),
        json.getJSONArray("lines").mapAll { OrderLine(it.getInt("product_id"), it.getString("product_name"), it.getInt("quantity"), it.longOrNull("cost_minor")) },
        json.optLong("total_minor"), json.atOrNull("sent_at"), json.atOrNull("received_at"), json.at("created_at"), json.optString("message"),
        json.optBoolean("late"),
    )

    fun move(json: JSONObject) = StockMove(
        json.getInt("id"), json.getInt("product_id"), json.getString("product_name"), json.getInt("change"), json.getString("reason"),
        json.optString("note"), json.optLong("cost_minor"), json.optString("by"), json.at("created_at"),
    )

    fun stockReport(json: JSONObject) = StockReport(
        json.getString("currency"), json.optInt("units"), json.optLong("value_cost_minor"), json.optLong("value_sale_minor"),
        json.optLong("losses_minor"), json.optJSONArray("losses").mapAll(::move), json.optJSONArray("idle").strings(), json.optInt("late_orders"),
    )

    fun checklistItem(json: JSONObject) = ChecklistItem(
        json.getInt("id"), json.getString("text"), json.getString("part"), json.optBoolean("done"), json.optString("by"), json.atOrNull("done_at"),
    )

    fun hit(json: JSONObject) = SearchHit(json.getString("kind"), json.getInt("id"), json.getString("title"), json.optString("detail"), json.atOrNull("at"))

    fun moreReports(json: JSONObject): MoreReports {
        val nps = json.getJSONObject("nps")
        return MoreReports(
            json.getString("currency"), json.optLong("gift_card_balance_minor"), json.optInt("gift_cards_open"),
            json.longOrNull("ticket_new_minor"), json.longOrNull("ticket_returning_minor"),
            json.optJSONArray("team").mapAll {
                TeamRank(
                    it.getInt("resource_id"), it.getString("name"), it.optLong("revenue_minor"), it.optInt("bookings"),
                    if (it.isNull("rating")) null else it.getDouble("rating"), it.intOrNull("rebook_percent"),
                )
            },
            json.optInt("incomplete_customers"),
            json.optJSONArray("cancel_reasons").mapAll { it.getString("reason") to it.getInt("count") },
            NpsSummary(nps.optInt("answers"), nps.optInt("promoters"), nps.optInt("passives"), nps.optInt("detractors"), nps.intOrNull("score")),
        )
    }

    fun publicPayLink(json: JSONObject) = PublicPayLink(
        json.getString("business_name"), json.getString("concept"), json.getLong("amount_minor"), json.getString("currency"),
        json.getString("status"), json.atOrNull("paid_at"),
    )
}

/** The server's side of [ToolboxPanel]. */
class RemoteToolbox(private val api: ApiClient, private val token: String) : ToolboxPanel {
    private suspend fun post(path: String, body: JSONObject? = null): JSONObject = api.post(path, body, token) as JSONObject

    private suspend fun list(path: String): JSONArray = api.get(path, token) as JSONArray

    override suspend fun customerExtras(customerId: Int): CustomerExtras =
        ToolboxJson.extras(api.get("/api/customers/$customerId/extras", token) as JSONObject)

    override suspend fun setServicePref(customerId: Int, serviceId: Int, durationMinutes: Int?, priceMinor: Long?, note: String): ServicePref? {
        val body = JSONObject().put("duration_minutes", durationMinutes ?: JSONObject.NULL).put("price_minor", priceMinor ?: JSONObject.NULL).put("note", note)
        return (api.put("/api/customers/$customerId/service-prefs/$serviceId", body, token) as? JSONObject)?.let(ToolboxJson::pref)
    }

    override suspend fun setFamily(customerId: Int, familyOfId: Int?): FamilyMember =
        ToolboxJson.member(api.put("/api/customers/$customerId/family", JSONObject().put("family_of_id", familyOfId ?: JSONObject.NULL), token) as JSONObject)

    override suspend fun polls(): List<Poll> = list("/api/polls").let { a -> (0 until a.length()).map { ToolboxJson.poll(a.getJSONObject(it)) } }

    override suspend fun createPoll(title: String, note: String, options: List<PollOptionInput>, closesAt: Instant?, resourceId: Int?): Poll {
        val opts = JSONArray()
        options.forEach { opts.put(JSONObject().put("starts_at", it.startsAt.toString()).put("minutes", it.minutes).put("cap", it.cap)) }
        val body = JSONObject().put("title", title).put("note", note).put("options", opts)
        closesAt?.let { body.put("closes_at", it.toString()) }
        resourceId?.let { body.put("resource_id", it) }
        return ToolboxJson.poll(post("/api/polls", body))
    }

    override suspend fun closePoll(id: Int, chosen: Int, block: Boolean, tell: Boolean): PollClosed {
        val json = post("/api/polls/$id/close", JSONObject().put("chosen", chosen).put("block", block).put("tell_voters", tell))
        return PollClosed(ToolboxJson.poll(json.getJSONObject("poll")), json.optInt("told"), json.optBoolean("blocked"))
    }

    override suspend fun deletePoll(id: Int) {
        api.delete("/api/polls/$id", token)
    }

    override suspend fun purchaseOrders(): List<PurchaseOrder> = list("/api/purchase-orders").let { a -> (0 until a.length()).map { ToolboxJson.order(a.getJSONObject(it)) } }

    override suspend fun createOrder(supplier: String, supplierPhone: String, note: String, lines: List<OrderLineInput>): PurchaseOrder {
        val items = JSONArray()
        lines.forEach { l -> items.put(JSONObject().put("product_id", l.productId).put("quantity", l.quantity).apply { l.costMinor?.let { put("cost_minor", it) } }) }
        return ToolboxJson.order(post("/api/purchase-orders", JSONObject().put("supplier", supplier).put("supplier_phone", supplierPhone).put("note", note).put("lines", items)))
    }

    override suspend fun ordersFromShoppingList(): List<PurchaseOrder> =
        (api.post("/api/purchase-orders/from-shopping-list", null, token) as JSONArray).let { a -> (0 until a.length()).map { ToolboxJson.order(a.getJSONObject(it)) } }

    override suspend fun sendOrder(id: Int): PurchaseOrder = ToolboxJson.order(post("/api/purchase-orders/$id/send"))

    override suspend fun receiveOrder(id: Int): PurchaseOrder = ToolboxJson.order(post("/api/purchase-orders/$id/receive"))

    override suspend fun deleteOrder(id: Int) {
        api.delete("/api/purchase-orders/$id", token)
    }

    override suspend fun adjustStock(productId: Int, change: Int?, counted: Int?, reason: StockReason, note: String): StockMove {
        val body = JSONObject().put("reason", reason.wire).put("note", note)
        change?.let { body.put("change", it) }
        counted?.let { body.put("counted", it) }
        return ToolboxJson.move(post("/api/products/$productId/adjust", body))
    }

    override suspend fun stockMoves(productId: Int): List<StockMove> =
        list("/api/products/$productId/moves").let { a -> (0 until a.length()).map { ToolboxJson.move(a.getJSONObject(it)) } }

    override suspend fun stockReport(): StockReport = ToolboxJson.stockReport(api.get("/api/reports/stock", token) as JSONObject)

    override suspend fun payLinks(): List<PayLink> = list("/api/pay-links").let { a -> (0 until a.length()).map { ToolboxJson.payLink(a.getJSONObject(it)) } }

    override suspend fun createPayLink(concept: String, amountMinor: Long, customerId: Int?, expiresOn: LocalDate?): PayLink {
        val body = JSONObject().put("concept", concept).put("amount_minor", amountMinor)
        customerId?.let { body.put("customer_id", it) }
        expiresOn?.let { body.put("expires_on", it.toString()) }
        return ToolboxJson.payLink(post("/api/pay-links", body))
    }

    override suspend fun deletePayLink(id: Int) {
        api.delete("/api/pay-links/$id", token)
    }

    override suspend fun checklist(day: LocalDate): List<ChecklistItem> =
        list("/api/checklist?day=$day").let { a -> (0 until a.length()).map { ToolboxJson.checklistItem(a.getJSONObject(it)) } }

    override suspend fun addChecklistItem(text: String, part: String): ChecklistItem =
        ToolboxJson.checklistItem(post("/api/checklist", JSONObject().put("text", text).put("part", part)))

    override suspend fun deleteChecklistItem(id: Int) {
        api.delete("/api/checklist/$id", token)
    }

    override suspend fun tickChecklist(id: Int, day: LocalDate, done: Boolean): ChecklistItem =
        ToolboxJson.checklistItem(post("/api/checklist/$id/tick", JSONObject().put("day", day.toString()).put("done", done)))

    override suspend fun checklistHistory(days: Int): List<ChecklistDay> =
        list("/api/checklist/history?days=$days").let { a ->
            (0 until a.length()).map { a.getJSONObject(it).let { d -> ChecklistDay(LocalDate.parse(d.getString("day")), d.getInt("done"), d.getInt("total")) } }
        }

    override suspend fun search(query: String): List<SearchHit> =
        list("/api/search?q=${URLEncoder.encode(query, "UTF-8")}").let { a -> (0 until a.length()).map { ToolboxJson.hit(a.getJSONObject(it)) } }

    override suspend fun refundPart(bookingId: Int, amountMinor: Long): Booking =
        TurnosJson.booking(post("/api/bookings/$bookingId/refund-part", JSONObject().put("amount_minor", amountMinor)))

    override suspend fun confirmPencil(bookingId: Int): Booking = TurnosJson.booking(post("/api/bookings/$bookingId/confirm-pencil"))

    override suspend fun restoreBooking(bookingId: Int): Booking = TurnosJson.booking(post("/api/bookings/$bookingId/restore"))

    override suspend fun bookingHistory(bookingId: Int): List<HistoryEntry> =
        list("/api/bookings/$bookingId/history").let { a ->
            (0 until a.length()).map { a.getJSONObject(it).let { h -> HistoryEntry(OffsetDateTime.parse(h.getString("at")).toInstant(), h.getString("what"), h.optString("who")) } }
        }

    override suspend fun bookSpecial(serviceId: Int, resourceId: Int, startsAt: Instant, customer: CustomerInput, note: String, tentative: Boolean, overbook: Boolean, seats: Int, extraIds: List<Int>): Booking {
        val body = JSONObject()
            .put("service_id", serviceId)
            .put("resource_id", resourceId)
            .put("starts_at", startsAt.toString())
            .put("customer", TurnosJson.customerJson(customer))
            .put("note", note)
            .put("tentative", tentative)
            .put("overbook", overbook)
            .put("seats", seats)
        if (extraIds.isNotEmpty()) body.put("extra_ids", JSONArray(extraIds))
        return TurnosJson.booking(post("/api/bookings", body))
    }

    override suspend fun moreReports(from: LocalDate, to: LocalDate): MoreReports =
        ToolboxJson.moreReports(api.get("/api/reports/more?from=$from&to=$to", token) as JSONObject)

    override suspend fun budget(month: YearMonth): List<BudgetLine> =
        (api.get("/api/expenses/budget?month=$month", token) as JSONObject).getJSONArray("lines").let { a ->
            (0 until a.length()).map { a.getJSONObject(it).let { l -> BudgetLine(l.getString("category"), l.getLong("budget_minor"), l.getLong("spent_minor"), l.getBoolean("over")) } }
        }

    override suspend fun setBudget(category: String, amountMinor: Long): List<BudgetLine> {
        val budgets = JSONObject()
        budget(YearMonth.now()).forEach { if (it.category != category) budgets.put(it.category, it.budgetMinor) }
        if (amountMinor > 0) budgets.put(category.trim(), amountMinor)
        api.patch("/api/business", JSONObject().put("expense_budgets", budgets), token)
        return budget(YearMonth.now())
    }
}
