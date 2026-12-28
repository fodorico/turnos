package com.fodorico.turnos.data.remote

import com.fodorico.turnos.data.GrowthPanel
import com.fodorico.turnos.domain.AnswerCount
import com.fodorico.turnos.domain.ApiKeyItem
import com.fodorico.turnos.domain.EmbedCode
import com.fodorico.turnos.domain.Location
import com.fodorico.turnos.domain.LocationInput
import com.fodorico.turnos.domain.PointEntry
import com.fodorico.turnos.domain.PointsHolder
import com.fodorico.turnos.domain.PointsInfo
import com.fodorico.turnos.domain.PointsReport
import com.fodorico.turnos.domain.Referrer
import com.fodorico.turnos.domain.WebhookDelivery
import com.fodorico.turnos.domain.WebhookItem
import org.json.JSONArray
import org.json.JSONObject
import java.time.Instant
import java.time.OffsetDateTime

/** Reads the JSON of tanda 122. */
object GrowthJson {
    private fun JSONObject.at(key: String): Instant = OffsetDateTime.parse(getString(key)).toInstant()

    private fun JSONObject.atOrNull(key: String): Instant? = if (!has(key) || isNull(key)) null else at(key)

    private fun JSONArray?.objects(): List<JSONObject> = if (this == null) emptyList() else (0 until length()).map { getJSONObject(it) }

    fun location(json: JSONObject) = Location(
        json.getInt("id"), json.getString("name"), json.optString("address"), json.optString("phone"), json.optString("note"),
        json.optInt("sort_order"), json.optBoolean("is_active", true), json.optInt("resources"),
    )

    fun points(json: JSONObject) = PointsInfo(
        json.getInt("points"), json.optLong("value_minor"), json.optBoolean("can_redeem"),
        json.optJSONArray("entries").objects().map {
            PointEntry(
                it.getInt("id"), it.getInt("change"), it.getString("reason"), it.optString("note"), it.optString("by"),
                if (it.isNull("booking_id")) null else it.getInt("booking_id"), it.at("created_at"),
            )
        },
    )

    fun apiKey(json: JSONObject) = ApiKeyItem(
        json.getInt("id"), json.getString("name"), json.getString("prefix"), json.atOrNull("last_used_at"), json.atOrNull("revoked_at"),
        json.at("created_at"), json.optString("key"),
    )

    fun webhook(json: JSONObject) = WebhookItem(
        json.getInt("id"), json.getString("url"), json.getJSONArray("events").let { a -> (0 until a.length()).map(a::getString) },
        json.getString("secret"), json.optBoolean("is_active", true), json.optInt("deliveries"),
    )

    fun delivery(json: JSONObject) = WebhookDelivery(json.getInt("id"), json.getString("event"), json.getString("signature"), json.at("created_at"))
}

/** The server's side of [GrowthPanel]. */
class RemoteGrowth(private val api: ApiClient, private val token: String) : GrowthPanel {
    private suspend fun post(path: String, body: JSONObject = JSONObject()): JSONObject = api.post(path, body, token) as JSONObject

    private suspend fun list(path: String): List<JSONObject> = (api.get(path, token) as JSONArray).let { a -> (0 until a.length()).map { a.getJSONObject(it) } }

    override suspend fun customerPoints(customerId: Int): PointsInfo = GrowthJson.points(api.get("/api/customers/$customerId/points", token) as JSONObject)

    override suspend fun adjustPoints(customerId: Int, change: Int, note: String): PointsInfo =
        GrowthJson.points(post("/api/customers/$customerId/points", JSONObject().put("change", change).put("note", note)))

    override suspend fun redeemPoints(customerId: Int, points: Int?): PointsInfo =
        GrowthJson.points(post("/api/customers/$customerId/points/redeem", JSONObject().apply { points?.let { put("points", it) } }))

    override suspend fun pointsReport(): PointsReport {
        val json = api.get("/api/reports/points", token) as JSONObject
        val top = json.getJSONArray("top")
        return PointsReport(
            json.getString("currency"), json.getInt("outstanding"), json.getLong("outstanding_minor"), json.getInt("earned"),
            json.getInt("redeemed"), json.getInt("expired"),
            (0 until top.length()).map { top.getJSONObject(it).let { h -> PointsHolder(h.getInt("customer_id"), h.getString("name"), h.getInt("points")) } },
        )
    }

    override suspend fun referrers(): List<Referrer> = list("/api/reports/referrers").map {
        Referrer(it.getInt("customer_id"), it.getString("name"), it.getInt("friends"), it.getInt("first_visits"), it.getLong("rewards_minor"))
    }

    override suspend fun locations(): List<Location> = list("/api/locations").map(GrowthJson::location)

    override suspend fun createLocation(input: LocationInput): Location = GrowthJson.location(
        post("/api/locations", JSONObject().put("name", input.name).put("address", input.address).put("phone", input.phone).put("note", input.note)),
    )

    override suspend fun deleteLocation(id: Int) {
        api.delete("/api/locations/$id", token)
    }

    override suspend fun setResourceLocation(resourceId: Int, locationId: Int?) {
        api.put("/api/resources/$resourceId/location", JSONObject().put("location_id", locationId ?: JSONObject.NULL), token)
    }

    override suspend fun apiKeys(): List<ApiKeyItem> = list("/api/api-keys").map(GrowthJson::apiKey)

    override suspend fun createApiKey(name: String): ApiKeyItem = GrowthJson.apiKey(post("/api/api-keys", JSONObject().put("name", name)))

    override suspend fun revokeApiKey(id: Int) {
        post("/api/api-keys/$id/revoke")
    }

    override suspend fun webhooks(): List<WebhookItem> = list("/api/webhooks").map(GrowthJson::webhook)

    override suspend fun createWebhook(url: String, events: List<String>): WebhookItem =
        GrowthJson.webhook(post("/api/webhooks", JSONObject().put("url", url).put("events", JSONArray(events))))

    override suspend fun setWebhookActive(item: WebhookItem, active: Boolean): WebhookItem = GrowthJson.webhook(
        api.put("/api/webhooks/${item.id}", JSONObject().put("url", item.url).put("events", JSONArray(item.events)).put("is_active", active), token) as JSONObject,
    )

    override suspend fun deleteWebhook(id: Int) {
        api.delete("/api/webhooks/$id", token)
    }

    override suspend fun testWebhook(id: Int): WebhookDelivery = GrowthJson.delivery(post("/api/webhooks/$id/test"))

    override suspend fun webhookDeliveries(id: Int): List<WebhookDelivery> = list("/api/webhooks/$id/deliveries").map(GrowthJson::delivery)

    override suspend fun embedCode(): EmbedCode = (api.get("/api/embed", token) as JSONObject).let { EmbedCode(it.getString("url"), it.getString("iframe"), it.getString("button")) }

    override suspend fun answersReport(): List<AnswerCount> = list("/api/reports/answers").map {
        AnswerCount(it.getString("service_name"), it.getString("question"), it.getString("answer"), it.getInt("count"))
    }
}
