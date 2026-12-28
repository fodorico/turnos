package com.fodorico.turnos.data

import android.content.Context
import com.fodorico.turnos.domain.Account
import com.fodorico.turnos.domain.CustomerInput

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

    /** The professional the customer chose last at a business, to start with them next time. */
    fun resourceFor(slug: String): Int? = prefs.getInt("pro_$slug", -1).takeIf { it >= 0 }

    fun rememberResource(slug: String, id: Int?) {
        prefs.edit().apply { if (id == null) remove("pro_$slug") else putInt("pro_$slug", id) }.apply()
    }

    /** Simple mode: fewer options on screen and quicker ways to load the business. */
    var simpleMode: Boolean
        get() = prefs.getBoolean("simple_mode", false)
        set(value) = prefs.edit().putBoolean("simple_mode", value).apply()

    /** Whether the app already asked to show notifications, so it asks once. */
    var notificationsAsked: Boolean
        get() = prefs.getBoolean("notifications_asked", false)
        set(value) = prefs.edit().putBoolean("notifications_asked", value).apply()

    /** The app's language: "" follows the phone. */
    var language: String
        get() = prefs.getString(LANGUAGE, "") ?: ""
        set(value) = prefs.edit().putString(LANGUAGE, value).apply()

    /** The customer's details for booking, when they asked the app to remember them. */
    var customer: CustomerInput?
        get() {
            val name = prefs.getString(CUSTOMER_NAME, null) ?: return null
            return CustomerInput(name, prefs.getString(CUSTOMER_PHONE, "").orEmpty(), prefs.getString(CUSTOMER_EMAIL, null))
        }
        set(value) {
            prefs.edit().putString(CUSTOMER_NAME, value?.fullName).putString(CUSTOMER_PHONE, value?.phone).putString(CUSTOMER_EMAIL, value?.email).apply()
        }

    /** Businesses the customer saved to find them again, newest first: slug and name. */
    var savedBusinesses: List<Pair<String, String>>
        get() = prefs.getString("saved_businesses", "").orEmpty().split('\n').filter { it.contains('\t') }
            .map { it.substringBefore('\t') to it.substringAfter('\t') }
        set(value) = prefs.edit().putString("saved_businesses", value.distinctBy { it.first }.joinToString("\n") { "${it.first}\t${it.second.replace('\n', ' ').replace('\t', ' ')}" }).apply()

    fun toggleSavedBusiness(slug: String, name: String): Boolean {
        val now = savedBusinesses
        val saved = now.none { it.first == slug }
        savedBusinesses = if (saved) listOf(slug to name) + now else now.filter { it.first != slug }
        return saved
    }

    /** How many hours before a booking the phone reminds the customer. */
    var reminderHours: Int
        get() = prefs.getInt("reminder_hours", 2)
        set(value) = prefs.edit().putInt("reminder_hours", value).apply()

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
        const val CUSTOMER_NAME = "customer_name"
        const val CUSTOMER_PHONE = "customer_phone"
        const val CUSTOMER_EMAIL = "customer_email"
    }
}
