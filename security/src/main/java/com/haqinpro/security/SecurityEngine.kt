package com.haqinpro.security

import com.haqinpro.security.detect.SecurityCheck
import com.haqinpro.security.detect.SecurityEnvironmentReader
import com.haqinpro.security.log.MemorySecurityLog
import com.haqinpro.security.log.SecurityEvent
import com.haqinpro.security.log.SecurityLog
import com.haqinpro.security.model.Finding
import com.haqinpro.security.model.SecurityEnvironment
import com.haqinpro.security.model.SecurityLayer
import com.haqinpro.security.model.SecurityReport
import com.haqinpro.security.model.ThreatId
import com.haqinpro.security.policy.SecurityDecision
import com.haqinpro.security.policy.SecurityPolicy
import com.haqinpro.security.policy.SecurityPolicyConfig
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withTimeout

enum class ScanReason { STARTUP, RESUME, MANUAL, BEFORE_SENSITIVE }

/**
 * Runs every layer, folds the answers into one verdict and records what it saw.
 *
 * The engine never throws: a layer that fails or runs too long becomes an
 * `INSPECTION_UNAVAILABLE` finding, so a broken detector can never be mistaken for a pass,
 * and can never take the app down either.
 */
class SecurityEngine(
    private val reader: SecurityEnvironmentReader,
    private val checks: List<SecurityCheck>,
    private val config: SecurityPolicyConfig,
    private val log: SecurityLog,
    private val engineVersion: String,
    private val clock: () -> Long = System::currentTimeMillis,
    private val dispatcher: CoroutineDispatcher = Dispatchers.IO,
    private val checkTimeoutMs: Long = 4_000,
    private val repeatWindowMs: Long = 15 * 60_000,
) {
    private val mutex = Mutex()
    private val lastLogged = HashMap<String, Long>()
    private val _state = MutableStateFlow(SecurityReport.empty(engineVersion, clock()))

    val state: StateFlow<SecurityReport> = _state.asStateFlow()

    /** Fire-and-forget warm-up so the first screen already has a verdict. */
    fun warmUp(scope: CoroutineScope, reason: ScanReason = ScanReason.STARTUP) {
        scope.launch(dispatcher) { runCatching { scan(reason) } }
    }

    suspend fun scan(reason: ScanReason = ScanReason.MANUAL): SecurityReport = mutex.withLock {
        val startedAt = clock()
        val environment = reader.readOrFallback()
        val findings = inspectAll(environment)
        val decision = SecurityPolicy.decide(findings, config)
        val report = SecurityReport(
            findings = findings.sortedWith(compareByDescending<Finding> { it.severity }.thenBy { it.id.ordinal }),
            verdict = decision.verdict,
            score = decision.score,
            scannedAt = startedAt,
            durationMs = (clock() - startedAt).coerceAtLeast(0),
            layers = SecurityLayer.entries,
            engineVersion = engineVersion,
            sensitiveWorkAllowed = decision.sensitiveWorkAllowed,
        )
        record(report, reason)
        _state.value = report
        report
    }

    /** Used by features that must not run on a hooked process when the policy is strict. */
    fun allowsSensitiveWork(): Boolean = _state.value.sensitiveWorkAllowed

    fun decision(): SecurityDecision =
        SecurityPolicy.decide(_state.value.findings, config)

    private suspend fun inspectAll(environment: SecurityEnvironment): List<Finding> = coroutineScope {
        val results = checks.map { check ->
            async(dispatcher) {
                runCatching { withTimeout(checkTimeoutMs) { check.inspect(environment) } }
                    .getOrElse {
                        listOf(
                            Finding(
                                id = ThreatId.INSPECTION_UNAVAILABLE,
                                evidence = check.layer.name.lowercase(),
                            ),
                        )
                    }
            }
        }.awaitAll()
        results.flatten().distinctBy { it.id to it.evidence }
    }

    private suspend fun SecurityEnvironmentReader.readOrFallback(): SecurityEnvironment =
        runCatching { read() }.getOrElse {
            SecurityEnvironment(
                packageName = "",
                versionCode = 0,
                versionName = "",
                debuggable = false,
                buildTags = "",
                buildFingerprint = "",
                buildModel = "",
                buildHardware = "",
                buildProduct = "",
                processInspectionAvailable = false,
            )
        }

    private suspend fun record(report: SecurityReport, reason: ScanReason) {
        val now = clock()
        report.threats.forEach { finding ->
            // A persistent condition must not flood the log on every resume.
            val key = "${finding.id}|${finding.evidence}"
            val previous = lastLogged[key]
            if (previous != null && now - previous < repeatWindowMs) return@forEach
            lastLogged[key] = now
            runCatching {
                log.append(
                    SecurityEvent(
                        at = now,
                        threatId = finding.id,
                        severity = finding.severity,
                        layer = finding.layer,
                        evidence = finding.evidence,
                        source = reason.name.lowercase(),
                    ),
                )
            }
        }
        prune(now)
    }

    private fun prune(now: Long) {
        if (lastLogged.size < 64) return
        lastLogged.entries.removeAll { now - it.value > repeatWindowMs * 4 }
    }

    companion object {
        const val ENGINE_VERSION = "3.1.0"

        /** Used by previews and unit tests that only need a working object. */
        fun inMemory(
            reader: SecurityEnvironmentReader,
            checks: List<SecurityCheck>,
            config: SecurityPolicyConfig = SecurityPolicyConfig(),
        ): SecurityEngine = SecurityEngine(
            reader = reader,
            checks = checks,
            config = config,
            log = MemorySecurityLog(),
            engineVersion = ENGINE_VERSION,
        )
    }
}
