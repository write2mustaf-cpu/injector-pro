package com.haqinpro.security.detect

import com.haqinpro.security.model.Finding
import com.haqinpro.security.model.SecurityEnvironment
import com.haqinpro.security.model.SecurityLayer
import com.haqinpro.security.model.ThreatId

/** The flags the binary was built with: a debuggable or test-keyed release is already unsafe. */
class BuildCheck : SecurityCheck {
    override val layer = SecurityLayer.BUILD

    override suspend fun inspect(environment: SecurityEnvironment): List<Finding> = buildList {
        if (environment.debuggable) add(Finding(ThreatId.DEBUGGABLE_BUILD, evidence = "android:debuggable"))
        if (environment.hasTestKeys) add(Finding(ThreatId.TEST_KEYS_BUILD, evidence = "ro.build.tags"))
    }
}
