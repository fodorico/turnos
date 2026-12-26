package com.fodorico.turnos.domain

/** Links to reach a business from its page. */
object Contact {
    /** WhatsApp's click-to-chat link for [number] (digits only, with the country code); null
     *  when there's no number. */
    fun whatsappUrl(number: String): String? {
        val digits = number.filter(Char::isDigit)
        return if (digits.length >= 8) "https://wa.me/$digits" else null
    }

    fun instagramUrl(handle: String): String? {
        val clean = handle.trim().removePrefix("@").substringAfterLast("instagram.com/").trimEnd('/')
        return if (clean.matches(Regex("[A-Za-z0-9._]{1,30}"))) "https://www.instagram.com/$clean/" else null
    }
}
