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

    /** A quick reply with the booking's details in place of {nombre}, {dia} and {hora}. */
    fun fillQuickReply(text: String, customerName: String, day: String, time: String): String =
        text.replace("{nombre}", customerName.trim().substringBefore(' '))
            .replace("{dia}", day)
            .replace("{hora}", time)

    /** What the business writes to a customer about their booking, to send from its own WhatsApp. */
    fun bookingMessage(customerName: String, businessName: String, serviceName: String, day: String, time: String): String =
        "Hola $customerName, te escribo de $businessName por tu turno de $serviceName del $day a las $time."

    /** A map search for the business's [address], which opens in the maps app or the browser;
     *  null when there's no address. */
    fun mapsUrl(address: String): String? {
        if (address.isBlank()) return null
        return "https://www.google.com/maps/search/?api=1&query=" + java.net.URLEncoder.encode(address.trim(), "UTF-8").replace("+", "%20")
    }

    fun instagramUrl(handle: String): String? {
        val clean = handle.trim().removePrefix("@").substringAfterLast("instagram.com/").trimEnd('/')
        return if (clean.matches(Regex("[A-Za-z0-9._]{1,30}"))) "https://www.instagram.com/$clean/" else null
    }
}
