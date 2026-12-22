package com.haqinpro.app.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kotlinx.coroutines.flow.StateFlow
import java.util.Locale

/** Lifecycle aware collection so the UI stops observing when it is not visible. */
@Composable
fun <T> StateFlow<T>.collectAsStateSafe(): State<T> = collectAsStateWithLifecycle()

/** SI-style units in Latin letters: readable in every shipped language, and no locale lookup. */
fun formatBytes(bytes: Long): String {
    if (bytes <= 0) return "0 B"
    val units = listOf("B", "KB", "MB", "GB")
    var value = bytes.toDouble()
    var index = 0
    while (value >= 1024 && index < units.lastIndex) {
        value /= 1024
        index++
    }
    return String.format(Locale.US, if (value >= 10 || index == 0) "%.0f %s" else "%.1f %s", value, units[index])
}

fun shortName(packageName: String): String =
    packageName.split('.').takeLast(2).joinToString(".")
