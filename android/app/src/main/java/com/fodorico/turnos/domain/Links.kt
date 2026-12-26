package com.fodorico.turnos.domain

/** Reads what a customer pastes to find a business or open their booking. */
object Links {
    private val slug = Regex("^[a-z0-9](?:[a-z0-9-]{1,38}[a-z0-9])$")

    /** The business's slug from a link like https://host/peluqueria-dona-rosa or the slug
     *  itself; null when it can't be one. */
    fun slug(text: String): String? {
        val last = text.trim().trimEnd('/').substringAfterLast('/').substringBefore('?').lowercase()
        return last.takeIf { slug.matches(it) }
    }

    /** The private token from a booking's link (…/turno/TOKEN). */
    fun bookingToken(text: String): String? {
        val trimmed = text.trim()
        val token = if ("/turno/" in trimmed) trimmed.substringAfter("/turno/").substringBefore('?').trimEnd('/') else trimmed
        return token.takeIf { it.length >= 16 && it.all { c -> c.isLetterOrDigit() || c == '-' || c == '_' } }
    }

    /** The payment reference when [checkoutUrl] is the simulated checkout (…/pagar/REF), which
     *  the app shows itself; null for a real provider's page, which opens in the browser. */
    fun mockPaymentReference(checkoutUrl: String): String? =
        checkoutUrl.substringAfter("/pagar/", "").substringBefore('?').takeIf { it.isNotEmpty() }
}
