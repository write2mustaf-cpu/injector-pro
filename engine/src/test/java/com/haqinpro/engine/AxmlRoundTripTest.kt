package com.haqinpro.engine

import com.haqinpro.engine.axml.AndroidManifest
import com.haqinpro.engine.axml.AxmlParser
import com.haqinpro.engine.axml.AxmlWriter
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class AxmlRoundTripTest {

    private fun fixtureManifest(): ByteArray {
        val path = System.getProperty("fixtureApkPath") ?: error("fixtureApkPath missing")
        val apk = java.io.File(path).readBytes()
        val archive = com.haqinpro.engine.zip.ZipArchive.open(java.io.File(path))
        return archive.use { it.readAll("AndroidManifest.xml")!! }
    }

    @Test
    fun `parses package version and activities`() {
        val manifest = AndroidManifest.parse(fixtureManifest())
        assertEquals("com.haqinpro.fixture", manifest.packageName)
        assertEquals(7L, manifest.versionCode)
        assertEquals("1.7", manifest.versionName)
        assertEquals(24, manifest.minSdk)
        assertEquals(35, manifest.targetSdk)
        assertEquals(3, manifest.activities.size)
        assertEquals("com.haqinpro.fixture.MainActivity", manifest.activities.first().fullName)
        assertTrue(manifest.activities.first().isLauncher)
        assertTrue(manifest.activities.any { it.fullName == "com.haqinpro.fixture.MenuActivity" })
        assertEquals(listOf("android.permission.INTERNET"), manifest.permissions)
        assertEquals(false, manifest.extractNativeLibs)
    }

    @Test
    fun `round trip keeps the document identical`() {
        val original = AndroidManifest.parse(fixtureManifest())
        val rewritten = AxmlWriter.write(original.document)
        val reparsed = AndroidManifest.parse(rewritten)
        assertEquals(original.packageName, reparsed.packageName)
        assertEquals(original.versionCode, reparsed.versionCode)
        assertEquals(original.activities.size, reparsed.activities.size)
        assertEquals(original.activities.map { it.fullName }, reparsed.activities.map { it.fullName })
        assertEquals(original.permissions, reparsed.permissions)
        assertEquals(original.minSdk, reparsed.minSdk)
    }

    @Test
    fun `added meta data is readable and keeps its resource id`() {
        val manifest = AndroidManifest.parse(fixtureManifest())
        manifest.addMetaData("x.h0123456789abcdef.inj.CONFIG", "{\"v\":1}")
        val bytes = manifest.toBytes()
        val document = AxmlParser.parse(bytes)
        val reparsed = AndroidManifest(document)
        val meta = reparsed.application.childrenNamed("meta-data")
            .first { it.androidText("name") == "x.h0123456789abcdef.inj.CONFIG" }
        assertEquals("{\"v\":1}", meta.androidText("value"))

        val nameIndex = document.strings.indexOf("name")
        assertNotNull(nameIndex)
        assertTrue("resource map must carry android:name", document.resourceMap[nameIndex] == 0x01010003)
        val valueIndex = document.strings.indexOf("value")
        assertTrue("resource map must carry android:value", document.resourceMap[valueIndex] == 0x01010024)
    }

    @Test
    fun `adding a second meta data block does not duplicate it`() {
        val manifest = AndroidManifest.parse(fixtureManifest())
        manifest.addMetaData("x.h0123456789abcdef.inj.CONFIG", "one")
        manifest.addMetaData("x.h0123456789abcdef.inj.CONFIG", "two")
        val reparsed = AndroidManifest.parse(manifest.toBytes())
        val entries = reparsed.application.childrenNamed("meta-data")
            .filter { it.androidText("name") == "x.h0123456789abcdef.inj.CONFIG" }
        assertEquals(1, entries.size)
        assertEquals("two", entries.first().androidText("value"))
    }
}
