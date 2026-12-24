package com.haqinpro.security

import com.google.common.truth.Truth.assertThat
import com.haqinpro.security.detect.BuildCheck
import com.haqinpro.security.detect.DebuggerCheck
import com.haqinpro.security.detect.EmulatorCheck
import com.haqinpro.security.detect.HookCheck
import com.haqinpro.security.detect.RootCheck
import com.haqinpro.security.model.Severity
import com.haqinpro.security.model.ThreatId
import kotlinx.coroutines.test.runTest
import org.junit.Test

class RuntimeChecksTest {

    @Test
    fun `a clean release build raises nothing`() = runTest {
        val environment = cleanEnvironment()
        assertThat(BuildCheck().inspect(environment)).isEmpty()
        assertThat(DebuggerCheck().inspect(environment)).isEmpty()
        assertThat(HookCheck().inspect(environment)).isEmpty()
        assertThat(RootCheck().inspect(environment)).isEmpty()
        assertThat(EmulatorCheck().inspect(environment)).isEmpty()
    }

    @Test
    fun `debuggable and test-keys builds are reported`() = runTest {
        val findings = BuildCheck().inspect(cleanEnvironment().copy(debuggable = true, buildTags = "test-keys"))
        assertThat(findings.map { it.id }).containsExactly(ThreatId.DEBUGGABLE_BUILD, ThreatId.TEST_KEYS_BUILD)
    }

    @Test
    fun `a tracer is critical and a jdwp debugger is high`() = runTest {
        val findings = DebuggerCheck().inspect(
            cleanEnvironment().copy(tracerPid = 4321, debuggerConnected = true, waitingForDebugger = true),
        )
        assertThat(findings.map { it.id }).containsExactly(
            ThreatId.TRACER_ATTACHED,
            ThreatId.DEBUGGER_ATTACHED,
            ThreatId.DEBUGGER_WAITING,
        )
        assertThat(findings.first { it.id == ThreatId.TRACER_ATTACHED }.severity).isEqualTo(Severity.CRITICAL)
    }

    @Test
    fun `frida in maps and xposed classes are both caught`() = runTest {
        val findings = HookCheck().inspect(
            cleanEnvironment().copy(
                hookFrameworks = listOf("xposed"),
                mappedHookLibraries = listOf("frida-agent", "libsubstrate"),
            ),
        )
        assertThat(findings.count { it.id == ThreatId.HOOK_FRAMEWORK_CLASS }).isEqualTo(1)
        assertThat(findings.count { it.id == ThreatId.HOOK_LIBRARY_MAPPED }).isEqualTo(2)
        assertThat(findings.all { it.severity == Severity.HIGH }).isTrue()
    }

    @Test
    fun `an apk patcher artifact is medium`() = runTest {
        val findings = HookCheck().inspect(cleanEnvironment().copy(hookFrameworks = listOf("lspatch")))
        assertThat(findings.single().id).isEqualTo(ThreatId.HOOK_PATCHER_ARTIFACT)
        assertThat(findings.single().severity).isEqualTo(Severity.MEDIUM)
    }

    @Test
    fun `root managers and binaries are told apart`() = runTest {
        val findings = RootCheck().inspect(
            cleanEnvironment().copy(rootIndicators = listOf("binary:su", "manager:magisk")),
        )
        assertThat(findings.map { it.id }).containsExactly(
            ThreatId.ROOT_BINARY_PRESENT,
            ThreatId.ROOT_MANAGER_PRESENT,
        )
        assertThat(findings.first().evidence).isEqualTo("su")
    }

    @Test
    fun `an emulator is informational only`() = runTest {
        val findings = EmulatorCheck().inspect(cleanEnvironment().copy(buildHardware = "ranchu"))
        assertThat(findings.single().id).isEqualTo(ThreatId.EMULATOR_SIGNALS)
        assertThat(findings.single().informational).isTrue()
    }
}
