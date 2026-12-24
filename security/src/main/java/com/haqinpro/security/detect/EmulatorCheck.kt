package com.haqinpro.security.detect

import com.haqinpro.security.model.Finding
import com.haqinpro.security.model.SecurityEnvironment
import com.haqinpro.security.model.SecurityLayer
import com.haqinpro.security.model.ThreatId

/** Emulators make cloning trivial; informational only so testing on one still works. */
class EmulatorCheck : SecurityCheck {
    override val layer = SecurityLayer.EMULATOR

    override suspend fun inspect(environment: SecurityEnvironment): List<Finding> =
        if (environment.isEmulator) {
            listOf(Finding(ThreatId.EMULATOR_SIGNALS, evidence = environment.buildHardware.take(24)))
        } else {
            emptyList()
        }
}
