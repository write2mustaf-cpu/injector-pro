package com.haqinpro.engine

import com.haqinpro.core.error.EngineException
import com.haqinpro.core.model.ultimate.ManifestEdit
import com.haqinpro.engine.dex.DexEditor
import com.haqinpro.engine.inspect.Inspector
import com.haqinpro.engine.manifest.ManifestEditor
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test
import java.io.File

/**
 * The Ultimate engines are fed arbitrary user files. Every malformed input must surface as a typed
 * [EngineException] — never as a raw parser exception, an OOM, or a silent empty result — because the
 * UI turns only the typed error into an Arabic message with a fix.
 */
class UltimateEnginesCorruptInputTest {

    private fun junk(name: String, size: Int = 8192): File {
        val file = File.createTempFile("haqin-junk", "-$name")
        file.writeBytes(ByteArray(size) { ((it * 31) % 251).toByte() })
        return file
    }

    private fun expectEngineError(what: String, block: () -> Unit) {
        try {
            block()
            fail("$what: مرّ دون رفض")
        } catch (error: EngineException) {
            assertTrue("$what: رسالة فارغة", error.message.orEmpty().isNotBlank())
        }
    }

    @Test
    fun `inspector rejects a file that is not an apk`() {
        expectEngineError("فحص ملف عشوائي") { Inspector().inspect(junk("fake.apk")) }
    }

    @Test
    fun `inspector rejects an empty file`() {
        val empty = File.createTempFile("haqin-empty", ".apk")
        empty.writeBytes(ByteArray(0))
        expectEngineError("فحص ملف فارغ") { Inspector().inspect(empty) }
    }

    @Test
    fun `inspector reports a missing file instead of throwing io errors`() {
        expectEngineError("فحص ملف غير موجود") {
            Inspector().inspect(File("/nonexistent/haqin-${System.nanoTime()}.apk"))
        }
    }

    @Test
    fun `dex editor rejects bytes that are not a dex`() {
        expectEngineError("تحليل dex تالف") {
            DexEditor().classes("classes.dex", junk("bad.dex").readBytes(), null)
        }
    }

    @Test
    fun `dex editor rejects a truncated dex`() {
        val real = File(System.getProperty("payloadDexPath")).readBytes()
        expectEngineError("تحليل dex مقطوع") {
            DexEditor().classes("classes.dex", real.copyOf(real.size / 3), null)
        }
    }

    @Test
    fun `dex editor rejects an empty dex buffer`() {
        expectEngineError("تحليل dex فارغ") { DexEditor().classes("classes.dex", ByteArray(0), null) }
    }

    @Test
    fun `manifest editor rejects a binary manifest that is not axml`() {
        expectEngineError("تعديل manifest تالف") {
            ManifestEditor().apply(junk("bad-manifest.xml").readBytes(), ManifestEdit(debuggable = true))
        }
    }

    @Test
    fun `manifest editor rejects an empty manifest`() {
        expectEngineError("تعديل manifest فارغ") {
            ManifestEditor().apply(ByteArray(0), ManifestEdit(debuggable = true))
        }
    }

    @Test
    fun `manifest editor with no requested change reports that instead of touching the file`() {
        val outcome = ManifestEditor().apply(ByteArray(0), ManifestEdit())
        assertTrue(outcome.changes.isEmpty())
        assertTrue(outcome.warnings.isNotEmpty())
    }
}
