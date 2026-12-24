package com.haqinpro.security.detect

import com.haqinpro.security.model.Finding
import com.haqinpro.security.model.SecurityEnvironment
import com.haqinpro.security.model.SecurityLayer
import com.haqinpro.security.model.ThreatId

/** Confirms the Keystore really seals and re-opens data on this device. */
class StorageCheck(private val keystoreUsable: () -> Boolean) : SecurityCheck {
    override val layer = SecurityLayer.STORAGE

    override suspend fun inspect(environment: SecurityEnvironment): List<Finding> =
        if (keystoreUsable()) emptyList() else listOf(Finding(ThreatId.SECURE_STORAGE_UNAVAILABLE, evidence = "keystore"))
}
