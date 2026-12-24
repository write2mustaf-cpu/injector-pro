package com.haqinpro.security.log

import com.haqinpro.security.model.Finding
import com.haqinpro.security.model.SecurityLayer
import com.haqinpro.security.model.Severity
import com.haqinpro.security.model.ThreatId
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

/** One recorded security decision. Nothing personal is stored: only the signal and its evidence token. */
data class SecurityEvent(
    val id: Long = 0,
    val at: Long,
    val threatId: ThreatId,
    val severity: Severity,
    val layer: SecurityLayer,
    val evidence: String?,
    val source: String,
)

interface SecurityLog {
    suspend fun append(event: SecurityEvent)

    fun observe(limit: Int = 100): Flow<List<SecurityEvent>>

    /** Clears the history the user asked to forget. Logs without storage keep nothing. */
    suspend fun clear() = Unit
}

/** Log used by tests and as the fallback when the database cannot be opened. */
class MemorySecurityLog(private val capacity: Int = 200) : SecurityLog {
    private val events = MutableStateFlow<List<SecurityEvent>>(emptyList())
    private var nextId = 1L

    override suspend fun append(event: SecurityEvent) {
        events.update { current ->
            (current + event.copy(id = nextId++)).takeLast(capacity)
        }
    }

    override fun observe(limit: Int): Flow<List<SecurityEvent>> = events.asStateFlow()

    override suspend fun clear() {
        events.value = emptyList()
    }

    companion object {
        fun from(findings: List<Finding>, at: Long, source: String) = findings.map { finding ->
            SecurityEvent(
                at = at,
                threatId = finding.id,
                severity = finding.severity,
                layer = finding.layer,
                evidence = finding.evidence,
                source = source,
            )
        }
    }
}
