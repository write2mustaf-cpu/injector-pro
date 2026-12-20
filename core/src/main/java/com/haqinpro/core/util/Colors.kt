package com.haqinpro.core.util

object ColorUtils {

    /** Parses "#RRGGBB" or "#AARRGGBB" into an ARGB int. Falls back to [fallback]. */
    fun parse(value: String?, fallback: Int): Int {
        if (value.isNullOrBlank()) return fallback
        val raw = value.trim().removePrefix("#")
        return try {
            when (raw.length) {
                6 -> 0xFF000000.toInt() or raw.toLong(16).toInt()
                8 -> raw.toLong(16).toInt()
                3 -> {
                    val r = raw[0].toString().repeat(2)
                    val g = raw[1].toString().repeat(2)
                    val b = raw[2].toString().repeat(2)
                    0xFF000000.toInt() or (r + g + b).toLong(16).toInt()
                }
                else -> fallback
            }
        } catch (_: NumberFormatException) {
            fallback
        }
    }

    fun toHex(argb: Int): String = String.format("#%08X", argb)
}
