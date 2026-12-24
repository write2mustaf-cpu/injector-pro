package com.haqinpro.security

import com.google.common.truth.Truth.assertThat
import com.haqinpro.security.detect.ApkIntegrityCheck
import com.haqinpro.security.model.ThreatId
import com.haqinpro.security.storage.ApkBaselineStore
import com.haqinpro.security.storage.InMemoryKeyValue
import kotlinx.coroutines.test.runTest
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File

class ApkIntegrityCheckTest {

    @get:Rule
    val folder = TemporaryFolder()

    private fun apk(content: String = "original"): File =
        folder.newFile("base.apk").apply { writeText(content) }

    @Test
    fun `the first run records a baseline instead of failing`() = runTest {
        val apk = apk()
        val store = ApkBaselineStore(InMemoryKeyValue())
        val check = ApkIntegrityCheck(store, now = { 1_000L })
        val findings = check.inspect(cleanEnvironment().copy(apkPath = apk.path, codeSourcePath = apk.path))
        assertThat(findings.single().id).isEqualTo(ThreatId.APK_BASELINE_RECORDED)
        assertThat(store.read()?.digest).hasLength(64)
        assertThat(store.read()?.versionCode).isEqualTo(27)
    }

    @Test
    fun `an unchanged apk passes on the next run`() = runTest {
        val apk = apk()
        val store = ApkBaselineStore(InMemoryKeyValue())
        val check = ApkIntegrityCheck(store, now = { 1_000L })
        check.inspect(cleanEnvironment().copy(apkPath = apk.path, codeSourcePath = apk.path))
        assertThat(check.inspect(cleanEnvironment().copy(apkPath = apk.path, codeSourcePath = apk.path))).isEmpty()
    }

    @Test
    fun `rewriting the installed apk is critical`() = runTest {
        val apk = apk()
        val store = ApkBaselineStore(InMemoryKeyValue())
        val check = ApkIntegrityCheck(store, now = { 1_000L })
        check.inspect(cleanEnvironment().copy(apkPath = apk.path, codeSourcePath = apk.path))
        apk.writeText("patched by a root tool")
        val findings = check.inspect(cleanEnvironment().copy(apkPath = apk.path, codeSourcePath = apk.path))
        assertThat(findings.single().id).isEqualTo(ThreatId.APK_MODIFIED_ON_DISK)
    }

    @Test
    fun `an upgrade re-bases instead of reporting tampering`() = runTest {
        val apk = apk()
        val store = ApkBaselineStore(InMemoryKeyValue())
        val check = ApkIntegrityCheck(store, now = { 1_000L })
        check.inspect(cleanEnvironment().copy(apkPath = apk.path, codeSourcePath = apk.path))
        apk.writeText("version 3.0.2")
        val findings = check.inspect(cleanEnvironment().copy(apkPath = apk.path, codeSourcePath = apk.path, versionCode = 28))
        assertThat(findings.single().id).isEqualTo(ThreatId.APK_BASELINE_RECORDED)
    }

    @Test
    fun `code loaded from outside the installed apk is reported`() = runTest {
        val apk = apk()
        val check = ApkIntegrityCheck(ApkBaselineStore(InMemoryKeyValue()))
        val findings = check.inspect(
            cleanEnvironment().copy(apkPath = apk.path, codeSourcePath = "/data/local/tmp/payload.dex"),
        )
        assertThat(findings.map { it.id }).contains(ThreatId.APK_CODE_SOURCE_MISMATCH)
    }

    @Test
    fun `a missing apk is reported, not crashed`() = runTest {
        val check = ApkIntegrityCheck(ApkBaselineStore(InMemoryKeyValue()))
        val findings = check.inspect(cleanEnvironment().copy(apkPath = "/nope/base.apk", codeSourcePath = "/nope/base.apk"))
        assertThat(findings.single().id).isEqualTo(ThreatId.APK_UNREADABLE)
    }
}
