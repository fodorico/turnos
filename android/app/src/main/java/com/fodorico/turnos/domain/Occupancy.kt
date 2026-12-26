package com.fodorico.turnos.domain

import java.time.Duration
import java.time.Instant

/** Working time and how much of it was booked, as the server's reports count them. */
object Occupancy {
    /** Minutes from [open] to [close] that none of [blocked] covers. */
    fun openMinutes(open: Instant, close: Instant, blocked: List<Pair<Instant, Instant>>): Int {
        var pieces = listOf(open to close)
        for ((a, b) in blocked) {
            pieces = pieces.flatMap { (x, y) ->
                if (!b.isAfter(x) || !a.isBefore(y)) {
                    listOf(x to y)
                } else {
                    listOfNotNull((x to a).takeIf { a.isAfter(x) }, (b to y).takeIf { b.isBefore(y) })
                }
            }
        }
        return pieces.sumOf { (x, y) -> Duration.between(x, y).toMinutes().toInt() }
    }

    /** Booked over working, 0 to 1, rounded to 3 places; null without working time. */
    fun ratio(booked: Int, working: Int): Double? =
        if (working <= 0) null else Math.round(minOf(1.0, booked.toDouble() / working) * 1000) / 1000.0
}
