package com.fodorico.turnos.domain

/** Links to reach a business from its page. */
object Contact {
    /** WhatsApp's click-to-chat link for [number] (digits only, with the country code); null
     *  when there's no number. */
    fun whatsappUrl(number: String, text: String = ""): String? {
        val digits = number.filter(Char::isDigit)
        if (digits.length < 8) return null
        val message = if (text.isBlank()) "" else "?text=" + java.net.URLEncoder.encode(text, "UTF-8").replace("+", "%20")
        return "https://wa.me/$digits$message"
    }

    /** What the business writes to a customer about their booking, to send from its own WhatsApp. */
    fun bookingMessage(customerName: String, businessName: String, serviceName: String, day: String, time: String): String =
        "Hola $customerName, te escribo de $businessName por tu turno de $serviceName del $day a las $time."

    fun instagramUrl(handle: String): String? {
        val clean = handle.trim().removePrefix("@").substringAfterLast("instagram.com/").trimEnd('/')
        return if (clean.matches(Regex("[A-Za-z0-9._]{1,30}"))) "https://www.instagram.com/$clean/" else null
    }
}
