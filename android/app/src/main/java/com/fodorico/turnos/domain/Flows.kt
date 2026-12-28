package com.fodorico.turnos.domain

import java.time.Instant

/** When something happens to a booking, a message (simulated), a tag or points, some hours later. */
data class Automation(
    val id: Int,
    val name: String,
    /** booking.created, booking.completed, first_visit, booking.no_show or booking.cancelled. */
    val trigger: String,
    val serviceId: Int? = null,
    val delayHours: Int = 0,
    val message: String = "",
    val addTag: String = "",
    val givePoints: Int = 0,
    val active: Boolean = true,
    val runs: Int = 0,
    val lastRunAt: Instant? = null,
) {
    val doesSomething: Boolean get() = message.isNotBlank() || addTag.isNotBlank() || givePoints > 0
}

/** A consultation form sent before some services; [serviceIds] empty is every service. */
data class IntakeForm(
    val id: Int,
    val name: String,
    val intro: String = "",
    val fields: List<Question>,
    val serviceIds: List<Int> = emptyList(),
    /** 0 asks only once. */
    val everyDays: Int = 0,
    val askName: Boolean = false,
    val active: Boolean = true,
    val sent: Int = 0,
    val filled: Int = 0,
)

/** A form sent to a customer, with its answers once filled. */
data class FormRequest(
    val id: Int,
    val formId: Int,
    val formName: String,
    val customerId: Int,
    val customerName: String,
    val bookingId: Int?,
    val url: String,
    val answers: List<Answer>,
    val signedName: String,
    val doneAt: Instant?,
)

/** A form still to fill, on the customer's booking: [url] is a path on the web. */
data class PendingForm(val name: String, val url: String)

object Flows {
    val TRIGGERS = listOf("booking.created", "booking.completed", "first_visit", "booking.no_show", "booking.cancelled")

    /** The message with its blanks filled: {nombre}, {servicio}, {negocio} and {reservar}. */
    fun fillIn(text: String, name: String, service: String, business: String, link: String): String =
        text.replace("{nombre}", name).replace("{servicio}", service).replace("{negocio}", business).replace("{reservar}", link).take(1000)

    /** Templates to start from. */
    val TEMPLATES = listOf(
        Automation(0, "Cuidados al otro día", "booking.completed", delayHours = 24, message = "Hola {nombre}, ¿cómo te sentiste después de tu {servicio}? Cualquier duda, escribinos. {negocio}"),
        Automation(0, "Bienvenida a nuevos", "first_visit", delayHours = 2, message = "¡Gracias por venir por primera vez a {negocio}, {nombre}! Te esperamos de nuevo: {reservar}", addTag = "Nuevo"),
        Automation(0, "Recuperar a quien faltó", "booking.no_show", delayHours = 3, message = "Hola {nombre}, te extrañamos hoy en {negocio}. Si querés, elegí otro horario: {reservar}", addTag = "Faltó"),
    )
}

/** One answer of the "help me choose" guide and the services it points to. */
data class FinderAnswer(val label: String, val serviceIds: List<Int>)

data class FinderStep(val question: String, val answers: List<FinderAnswer>)

/** A before or after picture of the visit, shared by the team. */
data class VisitPhoto(val id: Int, val kind: String)

object Finder {
    /** The services left after an answer: those in both, or the answer's own when none are. */
    fun narrow(current: List<Int>?, answer: FinderAnswer): List<Int> {
        if (current == null) return answer.serviceIds
        val both = current.filter { it in answer.serviceIds }
        return both.ifEmpty { answer.serviceIds }
    }

    /** The guide with only [shown] services; answers left empty go, and questions left with one. */
    fun forPage(steps: List<FinderStep>, shown: Set<Int>): List<FinderStep> = steps.mapNotNull { step ->
        val answers = step.answers.mapNotNull { a -> a.serviceIds.filter { it in shown }.takeIf { it.isNotEmpty() }?.let { a.copy(serviceIds = it) } }
        if (answers.size >= 2) step.copy(answers = answers) else null
    }

    /** Why the guide can't be saved, or null: each question needs 2 to 6 answers with services. */
    fun problem(steps: List<FinderStep>): String? = when {
        steps.size > 5 -> "invalid"
        steps.any { it.question.isBlank() || it.answers.size !in 2..6 || it.answers.any { a -> a.label.isBlank() || a.serviceIds.isEmpty() } } -> "invalid"
        else -> null
    }
}

/** A raise (or cut) of prices set for a day; [appliedAt] once it applied. */
data class PriceSchedule(
    val id: Int,
    val percent: Double,
    val category: String,
    val roundTo: Int,
    val includeProfessionals: Boolean,
    val applyOn: java.time.LocalDate,
    val appliedAt: Instant?,
)

object Combos {
    /** The combo's price: the parts added up less the discount, rounded to whole units. */
    fun price(parts: List<Long>, discountPercent: Int): Long =
        Math.floorDiv(parts.sum() * (100 - discountPercent) / 100 + 50, 100L) * 100

    /** The professionals who give every part. */
    fun commonResources(parts: List<List<Int>>): List<Int> =
        parts.drop(1).fold(parts.firstOrNull().orEmpty()) { acc, ids -> acc.filter { it in ids } }
}

object PriceList {
    /** The services and their prices as a message to share, grouped by category. */
    fun text(businessName: String, services: List<Service>, currency: String, link: String?): String {
        val shown = services.filter { it.active && it.online }
        val lines = mutableListOf("Lista de precios de $businessName")
        shown.groupBy { it.category }.forEach { (category, list) ->
            if (category.isNotBlank()) lines += "\n$category"
            list.forEach { s ->
                val price = if (s.priceMinor <= 0) "Consultar" else Money.format(s.priceMinor, currency)
                lines += "- ${s.name}: $price (${s.durationMinutes} min)"
            }
        }
        if (link != null) lines += "\nReservá en $link"
        return lines.joinToString("\n")
    }
}
