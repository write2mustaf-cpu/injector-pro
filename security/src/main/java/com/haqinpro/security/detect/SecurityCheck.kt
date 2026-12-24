package com.haqinpro.security.detect

import com.haqinpro.security.model.Finding
import com.haqinpro.security.model.SecurityEnvironment
import com.haqinpro.security.model.SecurityLayer

/**
 * A single layer of the defence. Implementations must be cheap and must not throw:
 * the engine still guards every call, but a check that reports instead of crashing
 * keeps the diagnosis readable.
 */
interface SecurityCheck {
    val layer: SecurityLayer

    suspend fun inspect(environment: SecurityEnvironment): List<Finding>
}
