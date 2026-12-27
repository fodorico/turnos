package com.fodorico.turnos.domain

import java.time.Duration
import java.time.Instant

/** Small checks that make booking quicker, the same as the web's. */
object BookingHelp {
    private val DOMAINS = listOf("gmail.com", "hotmail.com", "outlook.com", "yahoo.com", "yahoo.com.ar", "icloud.com", "live.com", "hotmail.com.ar")

    private fun distance(a: String, b: String): Int {
        val row = IntArray(b.length + 1) { it }
        for (i in 1..a.length) {
            var prev = row[0]
            row[0] = i
            for (j in 1..b.length) {
                val keep = row[j]
                row[j] = minOf(row[j] + 1, row[j - 1] + 1, prev + if (a[i - 1] == b[j - 1]) 0 else 1)
                prev = keep
            }
        }
        return row[b.length]
    }

    /** The email as it was likely meant, when its domain is one or two letters off a usual one. */
    fun emailSuggestion(value: String): String? {
        val text = value.trim()
        val at = text.lastIndexOf('@')
        if (at < 1) return null
        val domain = text.substring(at + 1).lowercase()
        if (domain.isEmpty() || domain in DOMAINS) return null
        val (best, off) = DOMAINS.map { it to distance(domain, it) }.minBy { it.second }
        return if (off in 1..2) text.substring(0, at) + "@" + best else null
    }

    /** Minutes until a time that starts within two hours, to say "in 40 min"; null otherwise. */
    fun soonMinutes(startsAt: Instant, now: Instant): Long? {
        val minutes = Duration.between(now, startsAt).toMinutes()
        return minutes.takeIf { it in 1..120 }
    }

    /** A name of a single word: the business finds people better with the last name too. */
    fun lacksSurname(name: String): Boolean = name.trim().split(Regex("\\s+")).filter { it.isNotBlank() }.size == 1

    /** Whole minutes left to pay before the held time is let go; 0 once it passed. */
    fun minutesLeft(holdExpiresAt: Instant, now: Instant): Long {
        val seconds = Duration.between(now, holdExpiresAt).seconds
        return if (seconds <= 0) 0 else (seconds + 59) / 60
    }
}
