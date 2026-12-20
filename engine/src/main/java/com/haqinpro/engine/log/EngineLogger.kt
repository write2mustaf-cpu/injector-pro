package com.haqinpro.engine.log

import com.haqinpro.core.util.Formatters

enum class LogLevel { INFO, WARN, ERROR, SUCCESS }

data class LogEntry(
    val timestamp: Long,
    val stage: String,
    val level: LogLevel,
    val message: String,
) {
    fun format(): String =
        "${Formatters.timestamp(timestamp)} [$stage] ${level.name}: $message"
}

/**
 * Thread safe, in-memory engine log. The UI shows it live, and the "problem report"
 * action exports exactly this text — nothing else, no identifiers, no file paths of the
 * user's other data.
 */
class EngineLogger {

    private val entries = ArrayList<LogEntry>(256)

    fun info(stage: String, message: String) = add(stage, LogLevel.INFO, message)

    fun success(stage: String, message: String) = add(stage, LogLevel.SUCCESS, message)

    fun warn(stage: String, message: String) = add(stage, LogLevel.WARN, message)

    fun error(stage: String, message: String) = add(stage, LogLevel.ERROR, message)

    fun snapshot(): List<LogEntry> = synchronized(entries) { entries.toList() }

    fun toText(): String = snapshot().joinToString("\n") { it.format() }

    fun clear() = synchronized(entries) { entries.clear() }

    private fun add(stage: String, level: LogLevel, message: String) {
        synchronized(entries) {
            entries.add(LogEntry(System.currentTimeMillis(), stage, level, message))
            if (entries.size > MAX_ENTRIES) {
                entries.subList(0, entries.size - MAX_ENTRIES).clear()
            }
        }
    }

    companion object {
        private const val MAX_ENTRIES = 2000
    }
}
