package com.haqinpro.engine.manifest

import com.haqinpro.core.model.ultimate.ManifestEdit
import com.haqinpro.engine.axml.AndroidManifest
import com.haqinpro.engine.zip.ZipArchive
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/** Every manifest change must be readable back from the written bytes. */
class ManifestEditorTest {

    private val editor = ManifestEditor()

    private fun manifestBytes(): ByteArray {
        val fixture = File(System.getProperty("fixtureApkPath") ?: "src/test/resources/fixtures/fixture.apk")
        ZipArchive.open(fixture).use { archive ->
            return archive.read(archive.entry("AndroidManifest.xml")!!)
        }
    }

    @Test
    fun `application flags are written and read back`() {
        val original = manifestBytes()
        val outcome = editor.apply(
            original,
            ManifestEdit(
                debuggable = true,
                allowBackup = false,
                largeHeap = true,
                usesCleartextTraffic = true,
            ),
        )
        val parsed = AndroidManifest.parse(outcome.bytes)
        val app = parsed.application

        assertEquals(true, app.android("debuggable")?.asBoolean(false))
        assertEquals(false, app.android("allowBackup")?.asBoolean(true))
        assertEquals(true, app.android("largeHeap")?.asBoolean(false))
        assertEquals(true, app.android("usesCleartextTraffic")?.asBoolean(false))
        assertTrue("each flag is reported", outcome.changes.size >= 4)
        assertEquals(
            "package must not change",
            AndroidManifest.parse(original).packageName,
            parsed.packageName,
        )
    }

    @Test
    fun `permissions can be added and removed`() {
        val original = manifestBytes()
        val before = AndroidManifest.parse(original)
        val removed = before.permissions.first()
        val added = "android.permission.VIBRATE"

        val outcome = editor.apply(
            original,
            ManifestEdit(addedPermissions = setOf(added), removedPermissions = setOf(removed)),
        )
        val after = AndroidManifest.parse(outcome.bytes).permissions

        assertTrue("added permission must be present", added in after)
        assertFalse("removed permission must be gone", removed in after)
    }

    @Test
    fun `the launcher activity cannot be disabled`() {
        val original = manifestBytes()
        val manifest = AndroidManifest.parse(original)
        val launcher = manifest.activities.first { it.isLauncher }

        val outcome = editor.apply(original, ManifestEdit(disabledComponents = setOf(launcher.fullName)))
        val after = AndroidManifest.parse(outcome.bytes)

        assertTrue(
            "launcher must stay enabled",
            after.activities.first { it.fullName == launcher.fullName }.element
                .android("enabled")?.asBoolean(true) != false,
        )
        assertTrue(
            "the refusal must be explained",
            outcome.warnings.any { it.contains("نقطة تشغيل") },
        )
    }

    @Test
    fun `a non launcher component can be disabled`() {
        val original = manifestBytes()
        val manifest = AndroidManifest.parse(original)
        val target = manifest.activities.firstOrNull { !it.isLauncher } ?: return

        val outcome = editor.apply(original, ManifestEdit(disabledComponents = setOf(target.fullName)))
        val after = AndroidManifest.parse(outcome.bytes)
        val element = after.activities.first { it.fullName == target.fullName }.element

        assertEquals(false, element.android("enabled")?.asBoolean(true))
    }

    @Test
    fun `unknown attributes and components are refused with a warning`() {
        val original = manifestBytes()
        val outcome = editor.apply(
            original,
            ManifestEdit(
                disabledComponents = setOf("com.example.DoesNotExist"),
                attributes = listOf(ManifestEdit.AttributeEdit("application", "notARealAttribute", "1")),
            ),
        )

        assertTrue(outcome.warnings.any { it.contains("لا يوجد مكوّن") })
        assertTrue(outcome.warnings.any { it.contains("غير معروفة") })
    }

    @Test
    fun `an empty edit changes nothing`() {
        val original = manifestBytes()
        val outcome = editor.apply(original, ManifestEdit())

        assertTrue(outcome.bytes.contentEquals(original))
        assertTrue(outcome.changes.isEmpty())
    }

    @Test
    fun `validation warns about risky flags`() {
        val issues = editor.validate(
            manifestBytes(),
            ManifestEdit(debuggable = true, usesCleartextTraffic = true),
        )

        assertTrue(issues.any { it.contains("debuggable") })
        assertTrue(issues.any { it.contains("cleartext") })
    }

    @Test
    fun `exported can be set on a real component`() {
        val original = manifestBytes()
        val manifest = AndroidManifest.parse(original)
        val activity = manifest.activities.first()

        val outcome = editor.apply(
            original,
            ManifestEdit(exportedOverrides = mapOf(activity.fullName to true)),
        )
        val after = AndroidManifest.parse(outcome.bytes)

        assertEquals(
            true,
            after.activities.first { it.fullName == activity.fullName }.element
                .android("exported")?.asBoolean(false),
        )
    }
}
