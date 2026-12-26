package com.fodorico.turnos.domain

object Deposits {
    /** The deposit for [priceMinor]: a fixed amount capped at the price, or a percentage rounded
     *  half up to the minor unit, as the server does. */
    fun of(priceMinor: Long, kind: DepositKind, value: Long): Long = when (kind) {
        DepositKind.NONE -> 0
        DepositKind.FIXED -> minOf(value, priceMinor)
        DepositKind.PERCENT -> (priceMinor * value + 50) / 100
    }
}
