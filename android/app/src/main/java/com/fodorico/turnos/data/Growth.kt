package com.fodorico.turnos.data

import com.fodorico.turnos.domain.AnswerCount
import com.fodorico.turnos.domain.ApiKeyItem
import com.fodorico.turnos.domain.EmbedCode
import com.fodorico.turnos.domain.Location
import com.fodorico.turnos.domain.LocationInput
import com.fodorico.turnos.domain.PointsInfo
import com.fodorico.turnos.domain.PointsReport
import com.fodorico.turnos.domain.Referrer
import com.fodorico.turnos.domain.WebhookDelivery
import com.fodorico.turnos.domain.WebhookItem

/** The panel's tools of tanda 122: points, referrals, branches and integrations. */
interface GrowthPanel {
    suspend fun customerPoints(customerId: Int): PointsInfo

    /** Gives (or takes, negative) points by hand. */
    suspend fun adjustPoints(customerId: Int, change: Int, note: String): PointsInfo

    /** Turns the customer's points (all when null) into credit. */
    suspend fun redeemPoints(customerId: Int, points: Int?): PointsInfo

    suspend fun pointsReport(): PointsReport

    suspend fun referrers(): List<Referrer>

    suspend fun locations(): List<Location>

    suspend fun createLocation(input: LocationInput): Location

    suspend fun deleteLocation(id: Int)

    /** Where a professional works; null takes them out of every branch. */
    suspend fun setResourceLocation(resourceId: Int, locationId: Int?)

    suspend fun apiKeys(): List<ApiKeyItem>

    /** The answer has the whole key, shown only now. */
    suspend fun createApiKey(name: String): ApiKeyItem

    suspend fun revokeApiKey(id: Int)

    suspend fun webhooks(): List<WebhookItem>

    suspend fun createWebhook(url: String, events: List<String>): WebhookItem

    suspend fun setWebhookActive(item: WebhookItem, active: Boolean): WebhookItem

    suspend fun deleteWebhook(id: Int)

    suspend fun testWebhook(id: Int): WebhookDelivery

    suspend fun webhookDeliveries(id: Int): List<WebhookDelivery>

    suspend fun embedCode(): EmbedCode

    suspend fun answersReport(): List<AnswerCount>
}
