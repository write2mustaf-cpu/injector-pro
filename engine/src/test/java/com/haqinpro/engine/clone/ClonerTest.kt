package com.haqinpro.engine.clone

import com.haqinpro.core.model.ultimate.CloneSpec
import com.haqinpro.engine.arsc.ArscReader
import com.haqinpro.engine.axml.AndroidManifest
import com.haqinpro.engine.sign.KeyStoreManager
import com.haqinpro.engine.zip.ZipArchive
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File

/** A clone must be an independent, installable package, verified by reading it back. */
class ClonerTest {

    @get:Rule
    val temp = TemporaryFolder()

    private val fixture: File by lazy {
        File(System.getProperty("fixtureApkPath") ?: "src/test/resources/fixtures/fixture.apk")
    }

    private fun key() = KeyStoreManager(temp.newFolder()).createKey("clone", "clone-pass".toCharArray())

    @Test
    fun `clones with a new identity and signs the result`() {
        val keys = KeyStoreManager(temp.newFolder())
        val keyFile = keys.createKey("clone", "clone-pass".toCharArray())
        val signingKey = keys.readKey(keyFile, "clone-pass".toCharArray())
        val output = File(temp.root, "clone.apk")

        val result = Cloner().clone(
            input = fixture,
            output = output,
            spec = CloneSpec(
                packageName = "com.haqinpro.clonetest.app",
                appLabel = "نسخة تجريبية",
                versionCode = 9_999,
                versionName = "9.9.9",
                minSdk = 24,
                targetSdk = 34,
                installLocation = CloneSpec.InstallLocation.INTERNAL,
            ),
            key = signingKey,
        )

        assertTrue(output.exists())
        assertTrue(result.verify.valid)
        assertEquals("com.haqinpro.clonetest.app", result.packageName)
        assertTrue(result.changes.any { it.what == "manifest package" })

        ZipArchive.open(output).use { archive ->
            val manifest = AndroidManifest.parse(archive.read(archive.entry("AndroidManifest.xml")!!))
            assertEquals("com.haqinpro.clonetest.app", manifest.packageName)
            assertEquals(9_999L, manifest.versionCode)
            assertEquals("9.9.9", manifest.versionName)
            assertEquals(24, manifest.minSdk)
            assertEquals(34, manifest.targetSdk)
            assertEquals("internalOnly", manifest.root.androidText("installLocation"))
            assertEquals("نسخة تجريبية", manifest.application.androidText("label"))
            assertTrue("original dex must survive", archive.contains("classes.dex"))
            assertTrue("original resources must survive", archive.contains("resources.arsc"))
            assertTrue("old signature files must be stripped", !archive.contains("META-INF/CERT.RSA"))
        }
    }

    @Test
    fun `replacing the icon overwrites the bitmap files the icon id points at`() {
        val keys = KeyStoreManager(temp.newFolder())
        val keyFile = keys.createKey("icon", "icon-pass".toCharArray())
        val signingKey = keys.readKey(keyFile, "icon-pass".toCharArray())

        val originalIcon = ZipArchive.open(fixture).use { archive ->
            val manifest = AndroidManifest.parse(archive.read(archive.entry("AndroidManifest.xml")!!))
            val arsc = ArscReader.parse(archive.read(archive.entry("resources.arsc")!!))
            val value = manifest.application.android("icon")
            val id = when (value) {
                is com.haqinpro.engine.axml.AttrValue.Reference -> value.id
                is com.haqinpro.engine.axml.AttrValue.IntValue -> value.data
                else -> null
            }
            if (id == null) return@use null
            val files = arsc.filesFor(id).filter { it.path.endsWith(".png") || it.path.endsWith(".webp") }
            if (files.isEmpty()) null else files.first().path to archive.read(archive.entry(files.first().path)!!)
        }
        if (originalIcon == null) return

        val iconBytes = byteArrayOf(0x89.toByte(), 0x50, 0x4E, 0x47, 1, 2, 3, 4)
        val output = File(temp.root, "icon-clone.apk")
        val result = Cloner().clone(
            input = fixture,
            output = output,
            spec = CloneSpec(packageName = "com.haqinpro.iconclone.app", iconPng = iconBytes),
            key = signingKey,
        )

        assertTrue(result.iconFiles.isNotEmpty())
        ZipArchive.open(output).use { archive ->
            val replaced = archive.read(archive.entry(originalIcon.first)!!)
            assertTrue("icon bytes must be the new ones", replaced.contentEquals(iconBytes))
            assertNotEquals(
                "and must differ from the original",
                originalIcon.second.toList(),
                replaced.toList(),
            )
        }
    }

    @Test
    fun `an invalid package name is refused before any work`() {
        val keys = KeyStoreManager(temp.newFolder())
        val keyFile = keys.createKey("bad", "bad-pass".toCharArray())
        val signingKey = keys.readKey(keyFile, "bad-pass".toCharArray())
        val output = File(temp.root, "bad.apk")

        val error = runCatching {
            Cloner().clone(fixture, output, CloneSpec(packageName = "nodots"), signingKey)
        }.exceptionOrNull()

        assertTrue(error != null)
        assertTrue(error!!.message!!.contains("اسم الحزمة"))
        assertTrue(!output.exists())
    }

    @Test
    fun `conflicts are reported for installed packages and reserved prefixes`() {
        val cloner = Cloner()
        val installed = setOf("com.haqinpro.taken.app")

        assertTrue(
            cloner.conflicts(CloneSpec(packageName = "com.haqinpro.taken.app"), installed).isNotEmpty(),
        )
        assertTrue(
            cloner.conflicts(CloneSpec(packageName = "android.copied.app"), emptySet()).isNotEmpty(),
        )
        assertTrue(
            cloner.conflicts(CloneSpec(packageName = "com.haqinpro.free.app"), installed).isEmpty(),
        )
    }

    @Test
    fun `spec validation rejects impossible combinations`() {
        val issues = CloneSpec(
            packageName = "com.ok.app",
            minSdk = 34,
            targetSdk = 24,
            versionCode = 0,
        ).issues("com.original.app")

        assertTrue(issues.any { it.contains("targetSdk") })
        assertTrue(issues.any { it.contains("versionCode") })
    }
}
