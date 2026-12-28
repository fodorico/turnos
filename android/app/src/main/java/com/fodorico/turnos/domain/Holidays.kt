package com.fodorico.turnos.domain

import java.time.DayOfWeek
import java.time.LocalDate

/** An Argentine national holiday; [movable] ones are on the Monday Ley 27.399 (art. 6) gives,
 * and [from] is the day they fall on before moving. */
data class Holiday(val day: LocalDate, val name: String, val movable: Boolean = false, val from: LocalDate = day)

object Holidays {
    /** Easter Sunday (anonymous Gregorian algorithm). */
    fun easter(year: Int): LocalDate {
        val a = year % 19
        val b = year / 100
        val c = year % 100
        val d = b / 4
        val e = b % 4
        val f = (b + 8) / 25
        val g = (b - f + 1) / 3
        val h = (19 * a + b - d - g + 15) % 30
        val i = c / 4
        val k = c % 4
        val l = (32 + 2 * e + 2 * i - h - k) % 7
        val m = (a + 11 * h + 22 * l) / 451
        val month = (h + l - 7 * m + 114) / 31
        val day = (h + l - 7 * m + 114) % 31 + 1
        return LocalDate.of(year, month, day)
    }

    /** Tuesday and Wednesday go to the Monday before, Thursday and Friday to the Monday after. */
    fun moveByLaw(day: LocalDate): LocalDate = when (day.dayOfWeek) {
        DayOfWeek.TUESDAY -> day.minusDays(1)
        DayOfWeek.WEDNESDAY -> day.minusDays(2)
        DayOfWeek.THURSDAY -> day.plusDays(4)
        DayOfWeek.FRIDAY -> day.plusDays(3)
        else -> day
    }

    fun argentina(year: Int): List<Holiday> {
        val easter = easter(year)
        val fixed = listOf(
            Holiday(LocalDate.of(year, 1, 1), "Año nuevo"),
            Holiday(easter.minusDays(48), "Carnaval"),
            Holiday(easter.minusDays(47), "Carnaval"),
            Holiday(LocalDate.of(year, 3, 24), "Día de la Memoria"),
            Holiday(LocalDate.of(year, 4, 2), "Malvinas"),
            Holiday(easter.minusDays(2), "Viernes Santo"),
            Holiday(LocalDate.of(year, 5, 1), "Día del Trabajador"),
            Holiday(LocalDate.of(year, 5, 25), "Revolución de Mayo"),
            Holiday(LocalDate.of(year, 6, 20), "Día de la Bandera"),
            Holiday(LocalDate.of(year, 7, 9), "Día de la Independencia"),
            Holiday(LocalDate.of(year, 12, 8), "Inmaculada Concepción"),
            Holiday(LocalDate.of(year, 12, 25), "Navidad"),
        )
        val movable = listOf(
            LocalDate.of(year, 6, 17) to "Paso a la Inmortalidad de Güemes",
            LocalDate.of(year, 8, 17) to "Paso a la Inmortalidad de San Martín",
            LocalDate.of(year, 10, 12) to "Día del Respeto a la Diversidad Cultural",
            LocalDate.of(year, 11, 20) to "Día de la Soberanía Nacional",
        ).map { (day, name) -> Holiday(moveByLaw(day), name, movable = true, from = day) }
        return (fixed + movable).sortedBy { it.day }
    }
}
