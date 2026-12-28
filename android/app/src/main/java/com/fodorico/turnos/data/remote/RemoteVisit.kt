package com.fodorico.turnos.data.remote

import com.fodorico.turnos.data.VisitBooker
import com.fodorico.turnos.domain.BookingStatus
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
import com.fodorico.turnos.domain.QuoteLine
import com.fodorico.turnos.domain.ReviewPageItem
import com.fodorico.turnos.domain.ReviewSort
import com.fodorico.turnos.domain.ReviewsPage
import com.fodorico.turnos.domain.Slot
import org.json.JSONArray
import org.json.JSONObject
import java.net.URLEncoder
import java.time.Instant
import java.time.LocalDate
import java.time.OffsetDateTime

/** The server's side of [VisitBooker]. */
class RemoteVisit(private val api: ApiClient) : VisitBooker {
    private fun encode(value: String): String = URLEncoder.encode(value, Charsets.UTF_8)

    private fun base(slug: String) = "/api/public/businesses/${encode(slug)}"

    private fun JSONObject.at(key: String): Instant = OffsetDateTime.parse(getString(key)).toInstant()

    private fun JSONObject.atOrNull(key: String): Instant? = if (!has(key) || isNull(key)) null else at(key)

    private inline fun <T> JSONArray.map(read: (JSONObject) -> T): List<T> = (0 until length()).map { read(getJSONObject(it)) }

    private fun buyer(input: CustomerInput): JSONObject = JSONObject().put("full_name", input.fullName).put("phone", input.phone)
        .put("email", input.email ?: JSONObject.NULL)

    private suspend fun mine(token: String, path: String, body: JSONObject): MyBooking =
        TurnosJson.myBooking(api.post("/api/public/bookings/${encode(token)}/$path", body) as JSONObject)

    override suspend fun soonestByPro(slug: String, serviceId: Int): List<ProSoonest> =
        (api.get("${base(slug)}/soonest-by-pro?service_id=$serviceId") as JSONArray).map { ProSoonest(it.getInt("resource_id"), it.getString("name"), it.atOrNull("starts_at")) }

    override suspend fun link(code: String): LinkInfo {
        val json = api.get("/api/public/links/${encode(code)}") as JSONObject
        return LinkInfo(json.getString("business_slug"), if (json.isNull("service_id")) null else json.getInt("service_id"), json.optString("label"), json.optBoolean("used"))
    }

    override suspend fun recordView(slug: String) {
        api.post("${base(slug)}/view")
    }

    override suspend fun buyGiftCard(slug: String, amountMinor: Long, buyer: CustomerInput, recipient: String, message: String, recipientPhone: String?, deliverAt: Instant?): GiftCardBought {
        val body = JSONObject().put("amount_minor", amountMinor).put("buyer", buyer(buyer)).put("recipient", recipient).put("message", message)
        recipientPhone?.takeIf { it.isNotBlank() }?.let { body.put("recipient_phone", it) }
        deliverAt?.let { body.put("deliver_at", it.toString()) }
        val json = api.post("${base(slug)}/gift-cards", body) as JSONObject
        return GiftCardBought(json.getString("code"), json.getLong("amount_minor"), json.optString("recipient"), json.atOrNull("expires_at"))
    }

    override suspend fun checkGiftCard(slug: String, code: String): GiftCardBalance {
        val json = api.post("${base(slug)}/gift-cards/check", JSONObject().put("code", code)) as JSONObject
        return GiftCardBalance(
            json.getLong("balance_minor"), json.getLong("amount_minor"), json.getString("currency"), json.atOrNull("expires_at"),
            json.getBoolean("usable"), json.optString("recipient"), json.optString("message"),
        )
    }

    override suspend fun buyPackage(slug: String, packageId: Int, buyer: CustomerInput, giftTo: CustomerInput?, message: String): PackageBought {
        val body = JSONObject().put("buyer", buyer(buyer)).put("message", message)
        giftTo?.let { body.put("gift_to", buyer(it)) }
        val json = api.post("${base(slug)}/packages/$packageId/buy", body) as JSONObject
        return PackageBought(json.getString("name"), json.getInt("sessions_left"), json.at("expires_at"))
    }

    override suspend fun classes(slug: String, days: Int): List<ClassTime> = (api.get("${base(slug)}/classes?days=$days") as JSONArray).map {
        ClassTime(it.getInt("service_id"), it.getString("service_name"), it.getInt("resource_id"), it.getString("resource_name"), it.at("starts_at"), it.getInt("seats_left"), it.getLong("price_minor"))
    }

    override suspend fun openSpots(slug: String): List<OpenSpot> = (api.get("${base(slug)}/open-spots") as JSONArray).map {
        OpenSpot(it.getString("service_name"), it.at("starts_at"), it.getString("resource_name"), it.getInt("spots"), it.optString("note"), it.optString("code"))
    }

    override suspend fun shareSpots(token: String, spots: Int, note: String): MyBooking = mine(token, "open-spots", JSONObject().put("spots", spots).put("note", note))

    override suspend fun publicQuote(code: String): PublicQuote {
        val json = api.get("/api/public/quotes/${encode(code)}") as JSONObject
        return PublicQuote(
            json.getString("business_name"), json.getString("business_slug"), json.getString("customer_name"),
            json.getJSONArray("items").map { QuoteLine(if (it.isNull("service_id")) null else it.getInt("service_id"), it.getString("name"), it.getLong("price_minor")) },
            json.getLong("total_minor"), json.optString("note"),
            if (json.isNull("valid_until")) null else LocalDate.parse(json.getString("valid_until")), json.getString("currency"),
        )
    }

    override suspend fun nextFreeDay(slug: String, serviceId: Int, resourceId: Int?, fromDay: LocalDate?): NextFreeDay {
        val query = "service_id=$serviceId" + (resourceId?.let { "&resource_id=$it" } ?: "") + (fromDay?.let { "&from_day=$it" } ?: "")
        val json = api.get("${base(slug)}/next-free?$query") as JSONObject
        return NextFreeDay(
            if (json.isNull("date")) null else LocalDate.parse(json.getString("date")),
            json.getJSONArray("slots").map { s ->
                Slot(s.at("starts_at"), s.at("ends_at"), (0 until s.getJSONArray("resource_ids").length()).map { s.getJSONArray("resource_ids").getInt(it) })
            },
        )
    }

    override suspend fun setBookingNote(token: String, note: String): MyBooking = mine(token, "note", JSONObject().put("note", note))

    override suspend fun runningLate(token: String, minutes: Int): MyBooking = mine(token, "late", JSONObject().put("minutes", minutes))

    override suspend fun setMessagesOff(token: String, off: Boolean): MyBooking = mine(token, "messages", JSONObject().put("off", off))

    override suspend fun setContactPreference(token: String, preference: String): MyBooking = mine(token, "contact", JSONObject().put("contact_preference", preference))

    override suspend fun otherBookings(token: String): List<OtherBooking> = (api.get("/api/public/bookings/${encode(token)}/others") as JSONArray).map {
        OtherBooking(it.getString("service_name"), it.getString("resource_name"), it.at("starts_at"), BookingStatus.from(it.getString("status")), it.optString("code"))
    }

    override suspend fun checkIn(slug: String, phone: String?, code: String): CheckedIn {
        val json = api.post("${base(slug)}/check-in", JSONObject().put("phone", phone ?: JSONObject.NULL).put("code", code)) as JSONObject
        return CheckedIn(json.getString("first_name"), json.at("starts_at"), json.getString("service_name"), json.getString("resource_name"))
    }

    override suspend fun reviewsPage(slug: String, offset: Int, sort: ReviewSort, stars: Int?): ReviewsPage {
        val json = api.get("${base(slug)}/reviews?offset=$offset&sort=${sort.api}" + (stars?.let { "&stars=$it" } ?: "")) as JSONObject
        return ReviewsPage(
            if (json.isNull("rating_average")) null else json.getDouble("rating_average"),
            json.getInt("rating_count"),
            json.getJSONArray("reviews").map {
                ReviewPageItem(
                    it.getString("first_name"), it.getInt("rating"), it.optString("comment"), it.at("created_at"), it.optString("reply"), it.optBoolean("pinned"),
                    it.optJSONArray("praise")?.let { p -> (0 until p.length()).map(p::getString) }.orEmpty(),
                )
            },
            if (json.isNull("next_offset")) null else json.getInt("next_offset"),
        )
    }

    override suspend fun addBookingPhoto(token: String, contentType: String, data: ByteArray): MyBooking =
        mine(token, "photos", JSONObject().put("kind", "reference").put("content_type", contentType).put("data", java.util.Base64.getEncoder().encodeToString(data)))
}
