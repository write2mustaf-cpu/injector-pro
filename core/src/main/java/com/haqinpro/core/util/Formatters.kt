package com.haqinpro.core.util

import java.util.Locale
import java.util.concurrent.TimeUnit

object Formatters {

    fun bytes(value: Long): String {
        if (value < 0) return "-"
        if (value < 1024) return "$value بايت"
        val units = arrayOf("ك.ب", "م.ب", "ج.ب", "ت.ب")
        var v = value.toDouble()
        var i = -1
        while (v >= 1024 && i < units.lastIndex) {
            v /= 1024.0
            i++
        }
        return String.format(Locale.US, "%.1f %s", v, units[i])
    }

    fun duration(millis: Long): String {
        if (millis < 1000) return "$millis م.ث"
        val minutes = TimeUnit.MILLISECONDS.toMinutes(millis)
        val seconds = TimeUnit.MILLISECONDS.toSeconds(millis) % 60
        return if (minutes > 0) "$minutes د $seconds ث" else "$seconds ث"
    }

    fun timestamp(millis: Long): String {
        val sdf = java.text.SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.US)
        return sdf.format(java.util.Date(millis))
    }

    fun shortDate(millis: Long): String {
        val sdf = java.text.SimpleDateFormat("dd MMM yyyy · HH:mm", Locale("ar"))
        return sdf.format(java.util.Date(millis))
    }

    fun number(value: Int): String = String.format(Locale.US, "%,d", value)
}
