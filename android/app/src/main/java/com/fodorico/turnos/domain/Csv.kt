package com.fodorico.turnos.domain

/** CSV cells as the server writes them: quoted when needed, and never runnable as a formula. */
object Csv {
    private val formula = charArrayOf('=', '+', '-', '@', '\t', '\r')

    fun cell(value: String): String {
        val safe = if (value.isNotEmpty() && value[0] in formula) "'$value" else value
        return if (safe.any { it == ',' || it == '"' || it == '\n' || it == '\r' }) "\"" + safe.replace("\"", "\"\"") + "\"" else safe
    }
}
