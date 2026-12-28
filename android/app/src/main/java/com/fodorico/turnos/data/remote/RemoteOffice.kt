package com.fodorico.turnos.data.remote

import com.fodorico.turnos.data.OfficePanel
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
import com.fodorico.turnos.domain.ImportSkip
import com.fodorico.turnos.domain.ServicesImported
import com.fodorico.turnos.domain.StaffMessage
import com.fodorico.turnos.domain.TagCount
import com.fodorico.turnos.domain.UnpaidBooking
import org.json.JSONArray
import org.json.JSONObject
import java.time.Instant
import java.time.LocalDate
import java.time.OffsetDateTime
import java.time.YearMonth

/** The server's side of [OfficePanel]. */
class RemoteOffice(private val api: ApiClient, private val token: String) : OfficePanel {
    private fun JSONObject.at(key: String): Instant = OffsetDateTime.parse(getString(key)).toInstant()

    private inline fun <T> JSONArray.map(read: (JSONObject) -> T): List<T> = (0 until length()).map { read(getJSONObject(it)) }

    private suspend fun post(path: String, body: JSONObject? = null): JSONObject = api.post(path, body, token) as JSONObject

    override suspend fun customerTags(): List<TagCount> =
        (api.get("/api/customers/tags", token) as JSONArray).map { TagCount(it.getString("reason"), it.getInt("count")) }

    override suspend fun tagCustomers(customerIds: List<Int>, tag: String): Int =
        post("/api/customers/tags/add", JSONObject().put("customer_ids", JSONArray(customerIds)).put("tag", tag)).getInt("customers")

    override suspend fun renameTag(tag: String, to: String): Int =
        post("/api/customers/tags/rename", JSONObject().put("tag", tag).put("to", to)).getInt("customers")

    override suspend fun duplicates(): List<DuplicatePair> = (api.get("/api/customers/duplicates", token) as JSONArray).map {
        DuplicatePair(it.getInt("keep_id"), it.getString("keep_name"), it.getInt("other_id"), it.getString("other_name"), it.optString("reason"))
    }

    override suspend fun mergeCustomers(otherId: Int, intoId: Int) {
        post("/api/customers/$otherId/merge", JSONObject().put("into_id", intoId))
    }

    override suspend fun changeCredit(customerId: Int, amountMinor: Long, reason: String): Long =
        post("/api/customers/$customerId/credit", JSONObject().put("amount_minor", amountMinor).put("reason", reason)).optLong("credit_minor")

    override suspend fun cancelUpcoming(customerId: Int, reason: String): Int =
        post("/api/customers/$customerId/cancel-upcoming", JSONObject().put("reason", reason)).getInt("cancelled")

    override suspend fun eraseCustomer(customerId: Int) {
        post("/api/customers/$customerId/erase")
    }

    override suspend fun eraseInactive(months: Int): Int = post("/api/customers/erase-inactive", JSONObject().put("months", months)).getInt("sent")

    override suspend fun importCustomers(csv: String): ImportResult {
        val json = post("/api/customers/import", JSONObject().put("csv", csv))
        return ImportResult(json.getInt("created"), json.getInt("updated"), json.getJSONArray("skipped").map { ImportSkip(it.getInt("line"), it.getString("reason")) })
    }

    override suspend fun exportContacts(): String = api.getText("/api/customers/export.vcf", token)

    override suspend fun unpaid(): List<UnpaidBooking> = (api.get("/api/bookings/unpaid", token) as JSONArray).map {
        UnpaidBooking(
            it.getInt("booking_id"), it.at("starts_at"), it.getInt("customer_id"), it.getString("customer_name"), it.optString("customer_phone"),
            it.getString("service_name"), it.getLong("price_minor"), it.getLong("due_minor"),
        )
    }

    override suspend fun completePast(): Int = post("/api/bookings/complete-past").getInt("completed")

    override suspend fun resendConfirmation(bookingId: Int) {
        post("/api/bookings/$bookingId/resend")
    }

    override suspend fun changePrice(bookingId: Int, priceMinor: Long, reason: String): Booking =
        TurnosJson.booking(api.put("/api/bookings/$bookingId/price", JSONObject().put("price_minor", priceMinor).put("reason", reason), token) as JSONObject)

    override suspend fun changeDuration(bookingId: Int, minutes: Int): Booking =
        TurnosJson.booking(api.put("/api/bookings/$bookingId/duration", JSONObject().put("minutes", minutes), token) as JSONObject)

    override suspend fun proposeTime(bookingId: Int, startsAt: Instant): Booking =
        TurnosJson.booking(post("/api/bookings/$bookingId/propose", JSONObject().put("starts_at", startsAt.toString())))

    override suspend fun setFlag(bookingId: Int, flagged: Boolean): Booking =
        TurnosJson.booking(api.put("/api/bookings/$bookingId/flag", JSONObject().put("flagged", flagged), token) as JSONObject)

    override suspend fun setLabels(bookingId: Int, labels: List<String>): Booking =
        TurnosJson.booking(api.put("/api/bookings/$bookingId/labels", JSONObject().put("labels", JSONArray(labels)), token) as JSONObject)

    override suspend fun cancelDay(day: LocalDate, reason: String, close: Boolean): DayCancelled {
        val json = post("/api/days/$day/cancel", JSONObject().put("reason", reason).put("close", close))
        return DayCancelled(json.getInt("cancelled"), json.getBoolean("closed"))
    }

    override suspend fun reassignDay(day: LocalDate, fromResourceId: Int, toResourceId: Int, notify: Boolean): DayReassigned {
        val body = JSONObject().put("from_resource_id", fromResourceId).put("to_resource_id", toResourceId).put("notify", notify)
        val json = post("/api/days/$day/reassign", body)
        return DayReassigned(json.getInt("moved"), json.getInt("kept"))
    }

    override suspend fun bulkPrices(percent: Double, category: String, roundTo: Int, includeProfessionals: Boolean): BulkPriced {
        val body = JSONObject().put("percent", percent).put("category", category).put("round_to", roundTo).put("include_professionals", includeProfessionals)
        val json = post("/api/services/prices", body)
        return BulkPriced(json.getInt("services"), json.getInt("professional_prices"))
    }

    override suspend fun reorderServices(ids: List<Int>) {
        api.put("/api/services/order", JSONObject().put("ids", JSONArray(ids)), token)
    }

    override suspend fun importServices(csv: String): ServicesImported {
        val json = post("/api/services/import", JSONObject().put("csv", csv))
        return ServicesImported(json.getInt("created"), json.getInt("skipped"))
    }

    override suspend fun approveTimeOff(resourceId: Int, timeOffId: Int) {
        post("/api/resources/$resourceId/time-off/$timeOffId/approve")
    }

    override suspend fun staffMessages(): List<StaffMessage> = (api.get("/api/staff-messages", token) as JSONArray).map {
        StaffMessage(it.getInt("id"), it.getString("kind"), it.optString("to"), it.getString("body"), it.at("created_at"))
    }

    override suspend fun cancelMessage(id: Int) {
        post("/api/notifications/$id/cancel")
    }

    override suspend fun anniversaries(): List<Anniversary> = (api.get("/api/anniversaries", token) as JSONArray).map {
        Anniversary(it.getInt("customer_id"), it.getString("full_name"), it.optString("phone"), LocalDate.parse(it.getString("first_visit")), it.optBoolean("accepts_marketing"))
    }

    override suspend fun sendAnniversaries(): Int = post("/api/anniversaries/send").getInt("sent")

    override suspend fun couponBatch(prefix: String, count: Int, kind: CouponKind, value: Long, validUntil: LocalDate?): List<Coupon> {
        val body = JSONObject().put("prefix", prefix).put("count", count).put("kind", kind.api).put("value", value)
            .put("valid_until", validUntil?.toString() ?: JSONObject.NULL)
        return (api.post("/api/coupons/batch", body, token) as JSONArray).map(TurnosJson::coupon)
    }

    override suspend fun expiringPackages(days: Int): List<ExpiringPackage> = (api.get("/api/packages/expiring?days=$days", token) as JSONArray).map {
        ExpiringPackage(
            it.getInt("id"), it.getInt("customer_id"), it.getString("customer_name"), it.optString("customer_phone"),
            it.getString("package_name"), it.getInt("sessions_left"), it.at("expires_at"),
        )
    }

    override suspend fun copyFixedExpenses(month: YearMonth): FixedCopied {
        val json = post("/api/expenses/copy-fixed", JSONObject().put("month", month.atDay(1).toString()))
        return FixedCopied(json.getInt("copied"), json.getInt("skipped"))
    }

    override suspend fun reassignPayment(paymentId: Int, resourceId: Int) {
        api.patch("/api/cash/payments/$paymentId", JSONObject().put("resource_id", resourceId), token)
    }

    override suspend fun changePassword(current: String, new: String) {
        post("/api/auth/password", JSONObject().put("current_password", current).put("new_password", new))
    }

    override suspend fun sessions(): List<AccountSession> = (api.get("/api/auth/sessions", token) as JSONArray).map {
        AccountSession(it.getInt("id"), it.at("created_at"), it.at("expires_at"), it.optString("device"), it.optBoolean("current"))
    }

    override suspend fun closeOtherSessions(): Int = post("/api/auth/sessions/close-others").getInt("closed")

    override suspend fun exportBusiness(): String = api.getText("/api/business/export.json", token)

    override suspend fun exportBookings(from: LocalDate, to: LocalDate): String = api.getText("/api/bookings/export.csv?from=$from&to=$to", token)

    override suspend fun exportReviews(): String = api.getText("/api/reviews/export.csv", token)
}
