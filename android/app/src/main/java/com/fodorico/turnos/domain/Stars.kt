package com.fodorico.turnos.domain

/** Stars as text: 4.4 → "★★★★☆". */
object Stars {
    fun text(rating: Double): String {
        val full = Math.round(rating).toInt().coerceIn(0, 5)
        return "★".repeat(full) + "☆".repeat(5 - full)
    }
}
