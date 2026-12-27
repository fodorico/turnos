package com.fodorico.turnos.domain

import java.math.BigDecimal
import java.text.NumberFormat
import java.util.Currency
import java.util.Locale

object Money {
    private val argentina: Locale = Locale.forLanguageTag("es-AR")

    /** [minor] units of [currency] as people read it, like "$ 10.000" or "$ 1.234,50": cents only
     *  when there are some. */
    fun format(minor: Long, currency: String, locale: Locale = argentina): String {
        val unit = Currency.getInstance(currency)
        val digits = unit.defaultFractionDigits.coerceAtLeast(0)
        val amount = BigDecimal.valueOf(minor, digits)
        val format = NumberFormat.getCurrencyInstance(locale).apply {
            this.currency = unit
            val whole = amount.stripTrailingZeros().scale() <= 0
            minimumFractionDigits = if (whole) 0 else digits
            maximumFractionDigits = if (whole) 0 else digits
        }
        // Some JDKs put a no-break space after the symbol; a plain one wraps the same on screen.
        return format.format(amount).replace('\u00a0', ' ')
    }

    /** What someone typed as an amount ("10000", "10.000", "1234,5") in minor units of
     *  [currency]; null when it isn't one. */
    fun parse(text: String, currency: String): Long? {
        val digits = Currency.getInstance(currency).defaultFractionDigits.coerceAtLeast(0)
        val clean = text.trim().replace("$", "").replace(" ", "")
        if (clean.isEmpty()) return null
        // Dots group thousands and a comma marks the cents, as in Argentina.
        val normalized = clean.replace(".", "").replace(',', '.')
        val value = normalized.toBigDecimalOrNull() ?: return null
        if (value.signum() < 0 || value.scale() > digits) return null
        return value.movePointRight(digits).longValueExact()
    }

    /** [minor] units as someone would type them back: "10000" or "1234,5", without symbol or
     *  grouping, so [parse] reads it again. */
    fun input(minor: Long, currency: String): String {
        val digits = Currency.getInstance(currency).defaultFractionDigits.coerceAtLeast(0)
        return BigDecimal.valueOf(minor, digits).stripTrailingZeros().toPlainString().replace('.', ',')
    }
}
