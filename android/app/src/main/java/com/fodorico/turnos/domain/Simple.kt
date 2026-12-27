package com.fodorico.turnos.domain

import java.time.LocalTime

/** A service to start from: the owner picks it and writes the price. */
data class ServiceTemplate(val name: String, val minutes: Int, val capacity: Int = 1)

/** Usual services of each kind of business, to load the first ones in a few taps (simple mode). */
object ServiceTemplates {
    /** Kind of business (its key for the label) and its services, in Spanish like the demo. */
    val KINDS: List<Pair<String, List<ServiceTemplate>>> = listOf(
        "hair" to listOf(ServiceTemplate("Corte", 30), ServiceTemplate("Corte y barba", 45), ServiceTemplate("Color", 90), ServiceTemplate("Peinado", 45)),
        "health" to listOf(ServiceTemplate("Primera consulta", 45), ServiceTemplate("Consulta de control", 30), ServiceTemplate("Consulta online", 30)),
        "beauty" to listOf(ServiceTemplate("Limpieza facial", 60), ServiceTemplate("Manicura", 45), ServiceTemplate("Depilación", 30), ServiceTemplate("Masaje", 60)),
        "sports" to listOf(ServiceTemplate("Cancha de fútbol 5", 60), ServiceTemplate("Cancha de pádel", 90), ServiceTemplate("Cancha de tenis", 60)),
        "classes" to listOf(ServiceTemplate("Clase grupal", 60, capacity = 10), ServiceTemplate("Clase individual", 60), ServiceTemplate("Clase de prueba", 45)),
        "rooms" to listOf(ServiceTemplate("Sala por hora", 60), ServiceTemplate("Sala por 2 horas", 120), ServiceTemplate("Sala por 3 horas", 180)),
    )

    fun of(kind: String): List<ServiceTemplate> = KINDS.firstOrNull { it.first == kind }?.second.orEmpty()
}

/** Weekly hours that most businesses use, filled in one tap. */
data class HoursPreset(val key: String, val days: Set<Int>, val ranges: List<Pair<LocalTime, LocalTime>>) {
    fun toHours(): List<HoursRange> = days.sorted().flatMap { day -> ranges.map { (from, to) -> HoursRange(day, from, to) } }
}

object HoursPresets {
    private fun t(text: String): LocalTime = LocalTime.parse(text)

    val ALL: List<HoursPreset> = listOf(
        HoursPreset("weekdays_9_18", (0..4).toSet(), listOf(t("09:00") to t("18:00"))),
        HoursPreset("weekdays_split", (0..4).toSet(), listOf(t("09:00") to t("13:00"), t("14:00") to t("18:00"))),
        HoursPreset("mon_sat_split", (0..5).toSet(), listOf(t("09:00") to t("13:00"), t("16:00") to t("20:00"))),
        HoursPreset("tue_sat_10_20", (1..5).toSet(), listOf(t("10:00") to t("20:00"))),
        HoursPreset("every_day_10_22", (0..6).toSet(), listOf(t("10:00") to t("22:00"))),
    )
}

/** What a new business still has to do before taking bookings, for simple mode's checklist. */
data class SetupSteps(val hasServices: Boolean, val hoursReady: Boolean, val online: Boolean) {
    val done: Boolean get() = hasServices && hoursReady && online
    val count: Int get() = listOf(hasServices, hoursReady, online).count { it }

    companion object {
        fun of(services: List<Service>, resources: List<Resource>, onlinePaused: Boolean): SetupSteps {
            val active = resources.filter { it.active }
            return SetupSteps(
                hasServices = services.any { it.active },
                hoursReady = active.isNotEmpty() && active.all { it.hours.isNotEmpty() },
                online = !onlinePaused,
            )
        }
    }
}
