package com.fodorico.turnos.domain

/** A customer's labels as the owner types them. */
object Tags {
    const val MAX = 10
    const val MAX_LENGTH = 30

    /** "VIP, frecuente ,," → ["VIP", "frecuente"]: trimmed, no empties or repeats, as the server takes them. */
    fun parse(text: String): List<String> =
        text.split(',').map { it.trim().take(MAX_LENGTH).trim() }.filter { it.isNotEmpty() }.distinct().take(MAX)
}
