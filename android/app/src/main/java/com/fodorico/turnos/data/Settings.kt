package com.fodorico.turnos.data

import android.content.Context
import com.fodorico.turnos.domain.Account

/** What the app remembers on the phone. */
class Settings(context: Context) {
    private val prefs = context.getSharedPreferences("turnos", Context.MODE_PRIVATE)

    /** The Turnos server; null runs the demo on this phone. */
    var serverUrl: String?
        get() = prefs.getString(SERVER_URL, null)
        set(value) = prefs.edit().putString(SERVER_URL, value?.trim()?.trimEnd('/')?.ifBlank { null }).apply()

    /** The business owner's session on [serverUrl]. */
    var account: Account?
        get() {
            val token = prefs.getString(TOKEN, null) ?: return null
            return Account(token, prefs.getString(EMAIL, "").orEmpty(), prefs.getString(NAME, "").orEmpty())
        }
        set(value) {
            prefs.edit().putString(TOKEN, value?.token).putString(EMAIL, value?.email).putString(NAME, value?.fullName).apply()
        }

    /** The private tokens of the bookings made from this phone, newest first. */
    var myBookings: List<String>
        get() = prefs.getString(MY_BOOKINGS, "").orEmpty().split(',').filter { it.isNotBlank() }
        set(value) = prefs.edit().putString(MY_BOOKINGS, value.distinct().joinToString(",")).apply()

    fun rememberBooking(token: String) {
        myBookings = listOf(token) + myBookings
    }

    /** Light, dark, or the phone's own setting ("auto"). */
    var theme: String
        get() = prefs.getString(THEME, "auto") ?: "auto"
        set(value) = prefs.edit().putString(THEME, value).apply()

    /** The app's language: "" follows the phone. */
    var language: String
        get() = prefs.getString(LANGUAGE, "") ?: ""
        set(value) = prefs.edit().putString(LANGUAGE, value).apply()

    /** The business the customer side opened last. */
    var lastSlug: String?
        get() = prefs.getString(LAST_SLUG, null)
        set(value) = prefs.edit().putString(LAST_SLUG, value).apply()

    private companion object {
        const val SERVER_URL = "server_url"
        const val TOKEN = "token"
        const val EMAIL = "email"
        const val NAME = "name"
        const val MY_BOOKINGS = "my_bookings"
        const val LAST_SLUG = "last_slug"
        const val THEME = "theme"
        const val LANGUAGE = "language"
    }
}
