package com.haqinpro.security

import com.google.common.truth.Truth.assertThat
import com.haqinpro.security.detect.InstallerCheck
import com.haqinpro.security.model.ThreatId
import kotlinx.coroutines.test.runTest
import org.junit.Test

class InstallerCheckTest {

    private val check = InstallerCheck()

    @Test
    fun `the play store is trusted`() = runTest {
        assertThat(check.inspect(cleanEnvironment())).isEmpty()
    }

    @Test
    fun `appteka is trusted`() = runTest {
        val environment = cleanEnvironment().copy(
            installerPackage = "com.tomclaw.appsend",
            installerIsPlay = false,
        )
        assertThat(check.inspect(environment)).isEmpty()
    }

    @Test
    fun `our own session installs are trusted`() = runTest {
        val environment = cleanEnvironment().copy(
            installerPackage = "com.haqinpro.app",
            installerIsPlay = false,
        )
        assertThat(check.inspect(environment)).isEmpty()
    }

    @Test
    fun `an adb sideload is only informational`() = runTest {
        val environment = cleanEnvironment().copy(
            installerPackage = null,
            installerInitiator = "com.android.shell",
            installerIsPlay = false,
        )
        val finding = check.inspect(environment).single()
        assertThat(finding.id).isEqualTo(ThreatId.INSTALLER_SIDELOADED)
        assertThat(finding.informational).isTrue()
    }

    @Test
    fun `an unknown installer is low severity`() = runTest {
        val environment = cleanEnvironment().copy(installerPackage = "com.example.tool", installerIsPlay = false)
        assertThat(check.inspect(environment).single().id).isEqualTo(ThreatId.INSTALLER_UNKNOWN)
    }

    @Test
    fun `claiming play while coming from elsewhere is spoofing`() = runTest {
        val environment = cleanEnvironment().copy(installerPackage = "com.example.tool", installerIsPlay = true)
        assertThat(check.inspect(environment).single().id).isEqualTo(ThreatId.INSTALLER_SPOOFED)
    }
}
