package com.fodorico.turnos.data

/** The business settings of [com.fodorico.turnos.domain.MORE_SETTINGS], read and saved as plain values. */
interface MorePanel {
    /** Each setting's value: Boolean, Long, Double, String, a list of String or Long, or null. */
    suspend fun moreSettings(): Map<String, Any?>

    /** Saves only [changes]; answers every value after it. */
    suspend fun saveMoreSettings(changes: Map<String, Any?>): Map<String, Any?>
}
