package com.haqinpro.security.detect

import com.haqinpro.security.model.Finding
import com.haqinpro.security.model.Severity
import com.haqinpro.security.model.SecurityEnvironment
import com.haqinpro.security.model.SecurityLayer
import com.haqinpro.security.model.ThreatId

/**
 * Root is not itself an attack: half of this app's audience uses a rooted device on purpose.
 * It is reported as a medium signal because it is what makes runtime patching possible at all.
 */
class RootCheck : SecurityCheck {
    override val layer = SecurityLayer.ROOT

    override suspend fun inspect(environment: SecurityEnvironment): List<Finding> = buildList {
        environment.rootIndicators.forEach { indicator ->
            val isManager = indicator.startsWith(MANAGER_PREFIX)
            val name = indicator.removePrefix(MANAGER_PREFIX).removePrefix(BINARY_PREFIX)
            add(
                Finding(
                    id = if (isManager) ThreatId.ROOT_MANAGER_PRESENT else ThreatId.ROOT_BINARY_PRESENT,
                    severity = Severity.MEDIUM,
                    evidence = name,
                ),
            )
        }
    }

    companion object {
        const val MANAGER_PREFIX = "manager:"
        const val BINARY_PREFIX = "binary:"
    }
}
