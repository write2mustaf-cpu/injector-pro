package com.haqinpro.security.detect

import com.haqinpro.security.model.Finding
import com.haqinpro.security.model.Severity
import com.haqinpro.security.model.SecurityEnvironment
import com.haqinpro.security.model.SecurityLayer
import com.haqinpro.security.model.ThreatId

/** JDWP, "wait for debugger" and a non-zero TracerPid in `/proc/self/status`. */
class DebuggerCheck : SecurityCheck {
    override val layer = SecurityLayer.DEBUGGER

    override suspend fun inspect(environment: SecurityEnvironment): List<Finding> = buildList {
        if (environment.tracerPid > 0) {
            add(Finding(ThreatId.TRACER_ATTACHED, Severity.CRITICAL, evidence = "tracer=${environment.tracerPid}"))
        }
        if (environment.debuggerConnected) add(Finding(ThreatId.DEBUGGER_ATTACHED, evidence = "jdwp"))
        if (environment.waitingForDebugger) add(Finding(ThreatId.DEBUGGER_WAITING, evidence = "suspend"))
    }
}
