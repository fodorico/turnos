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
