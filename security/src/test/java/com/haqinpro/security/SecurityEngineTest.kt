package com.haqinpro.security

import com.google.common.truth.Truth.assertThat
import com.haqinpro.security.detect.SecurityCheck
import com.haqinpro.security.detect.SecurityEnvironmentReader
import com.haqinpro.security.log.MemorySecurityLog
import com.haqinpro.security.log.SecurityEvent
import com.haqinpro.security.model.Finding
import com.haqinpro.security.model.SecurityEnvironment
import com.haqinpro.security.model.SecurityLayer
import com.haqinpro.security.model.ThreatId
import com.haqinpro.security.model.Verdict
import com.haqinpro.security.policy.SecurityPolicyConfig
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.Test

class SecurityEngineTest {

    private class FixedReader(private val environment: SecurityEnvironment) : SecurityEnvironmentReader {
        override suspend fun read(): SecurityEnvironment = environment
    }

    private class ThrowingReader : SecurityEnvironmentReader {
        override suspend fun read(): SecurityEnvironment = throw IllegalStateException("no package info")
    }

    private class LayerCheck(
        override val layer: SecurityLayer,
        private val findings: List<Finding> = emptyList(),
        private val fail: Boolean = false,
        private val sleepMs: Long = 0,
    ) : SecurityCheck {
        override suspend fun inspect(environment: SecurityEnvironment): List<Finding> {
            if (sleepMs > 0) delay(sleepMs)
            if (fail) throw IllegalStateException("detector exploded")
            return findings
        }
    }

    private fun engine(
        reader: SecurityEnvironmentReader,
        checks: List<SecurityCheck>,
        log: MemorySecurityLog = MemorySecurityLog(),
        strict: Boolean = false,
    ) = SecurityEngine(
        reader = reader,
        checks = checks,
        config = SecurityPolicyConfig(strict = strict),
        log = log,
        engineVersion = SecurityEngine.ENGINE_VERSION,
        checkTimeoutMs = 1_000,
    )

    @Test
    fun `a clean scan reports secure and fills every layer`() = runTest {
        val report = engine(FixedReader(cleanEnvironment()), listOf(LayerCheck(SecurityLayer.SIGNATURE)))
            .scan(ScanReason.STARTUP)
        assertThat(report.verdict).isEqualTo(Verdict.SECURE)
        assertThat(report.score).isEqualTo(100)
        assertThat(report.layers).containsExactlyElementsIn(SecurityLayer.entries)
        assertThat(report.engineVersion).isNotEmpty()
    }

    @Test
    fun `a failing detector becomes an inspection finding and never throws`() = runTest {
        val report = engine(
            FixedReader(cleanEnvironment()),
            listOf(LayerCheck(SecurityLayer.HOOK, fail = true)),
        ).scan()
        assertThat(report.findings.single().id).isEqualTo(ThreatId.INSPECTION_UNAVAILABLE)
        assertThat(report.verdict).isEqualTo(Verdict.GUARDED)
    }

    @Test
    fun `an unreadable environment degrades instead of crashing`() = runTest {
        val report = engine(ThrowingReader(), listOf(LayerCheck(SecurityLayer.SIGNATURE))).scan()
        assertThat(report.verdict).isEqualTo(Verdict.SECURE)
        assertThat(report.durationMs).isAtLeast(0)
    }

    @Test
    fun `a slow detector is cut off by the timeout`() = runTest {
        val report = engine(
            FixedReader(cleanEnvironment()),
            listOf(LayerCheck(SecurityLayer.APK_INTEGRITY, sleepMs = 5_000)),
        ).scan()
        assertThat(report.findings.single().id).isEqualTo(ThreatId.INSPECTION_UNAVAILABLE)
    }

    @Test
    fun `the same threat is logged once per window`() = runTest {
        val log = MemorySecurityLog()
        val check = LayerCheck(SecurityLayer.HOOK, listOf(Finding(ThreatId.HOOK_LIBRARY_MAPPED, evidence = "frida-agent")))
        var now = 1_000L
        val engine = SecurityEngine(
            reader = FixedReader(cleanEnvironment()),
            checks = listOf(check),
            config = SecurityPolicyConfig(),
            log = log,
            engineVersion = SecurityEngine.ENGINE_VERSION,
            clock = { now },
            repeatWindowMs = 60_000,
        )
        engine.scan()
        engine.scan()
        now += 61_000
        engine.scan()
        val events: List<SecurityEvent> = log.observe().first()
        assertThat(events).hasSize(2)
        assertThat(events.first().evidence).isEqualTo("frida-agent")
    }

    @Test
    fun `strict mode is reflected in sensitive work`() = runTest {
        val check = LayerCheck(SecurityLayer.DEBUGGER, listOf(Finding(ThreatId.HOOK_LIBRARY_MAPPED)))
        val report = engine(FixedReader(cleanEnvironment()), listOf(check), strict = true).scan()
        assertThat(report.verdict).isEqualTo(Verdict.TAMPERED)
        assertThat(report.sensitiveWorkAllowed).isFalse()
    }
}
