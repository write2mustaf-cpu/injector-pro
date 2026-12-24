package com.haqinpro.app.security

import com.haqinpro.app.data.SecurityDao
import com.haqinpro.app.data.SecurityEventEntity
import com.haqinpro.security.log.MemorySecurityLog
import com.haqinpro.security.log.SecurityEvent
import com.haqinpro.security.log.SecurityLog
import com.haqinpro.security.model.SecurityLayer
import com.haqinpro.security.model.Severity
import com.haqinpro.security.model.ThreatId
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map

/**
 * Security history in Room. If the database is unavailable — a broken migration on a very old
 * install, for instance — the events still reach the in-memory log instead of disappearing.
 */
class RoomSecurityLog(
    private val dao: SecurityDao,
    private val fallback: SecurityLog = MemorySecurityLog(),
) : SecurityLog {

    override suspend fun append(event: SecurityEvent) {
        val stored = runCatching {
            dao.insert(
                SecurityEventEntity(
                    at = event.at,
                    threatId = event.threatId.name,
                    severity = event.severity.name,
                    layer = event.layer.name,
                    evidence = event.evidence,
                    source = event.source,
                ),
            )
        }.isSuccess
        if (!stored) fallback.append(event)
    }

    override fun observe(limit: Int): Flow<List<SecurityEvent>> =
        dao.observe(limit)
            .map { rows -> rows.mapNotNull { it.toEvent() } }
            .catch { emit(emptyList()) }

    override suspend fun clear() {
        runCatching { dao.clear() }
        fallback.clear()
    }

    private fun SecurityEventEntity.toEvent(): SecurityEvent? {
        val threat = runCatching { ThreatId.valueOf(threatId) }.getOrNull() ?: return null
        return SecurityEvent(
            id = id,
            at = at,
            threatId = threat,
            severity = runCatching { Severity.valueOf(severity) }.getOrDefault(threat.severity),
            layer = runCatching { SecurityLayer.valueOf(layer) }.getOrDefault(threat.layer),
            evidence = evidence,
            source = source,
        )
    }
}
