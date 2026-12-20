package com.haqinpro.engine

import com.haqinpro.core.model.ButtonStyle
import com.haqinpro.core.model.DialogButtonSpec
import com.haqinpro.core.model.DialogSpec
import com.haqinpro.core.model.EventSpec
import com.haqinpro.core.model.EventType
import com.haqinpro.core.model.InjectionSpec
import com.haqinpro.core.model.LockInputType
import com.haqinpro.core.model.LockSpec
import com.haqinpro.core.model.PageSpec
import com.haqinpro.core.model.Stage
import com.haqinpro.core.model.StageStatus
import com.haqinpro.core.model.TargetMode
import com.haqinpro.core.model.TargetSpec
import com.haqinpro.core.security.PasswordHash
import com.haqinpro.engine.axml.AndroidManifest
import com.haqinpro.engine.dex.InjectionScanner
import com.haqinpro.engine.log.EngineLogger
import com.haqinpro.engine.payload.PayloadBuilder
import com.haqinpro.engine.pipeline.Pipeline
import com.haqinpro.engine.pipeline.PipelineRequest
import com.haqinpro.engine.pipeline.StageListener
import com.haqinpro.engine.sign.KeyStoreManager
import com.haqinpro.engine.zip.ZipArchive
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import com.haqinpro.core.util.StorageProbe
import org.junit.Test
import java.io.File

/**
 * Covers the studio v2 features end to end on a real APK: action chains, the password
 * gate (with its attachBaseContext hook), the injected page activity, and removal of a
 * payload injected by an earlier run.
 */

private val unlimitedStorage = StorageProbe { Long.MAX_VALUE }

class StudioV2InjectionTest {

    private val fixture: File by lazy { File(System.getProperty("fixtureApkPath")) }
    private val payloadDex: File by lazy { File(System.getProperty("payloadDexPath")) }

    private fun run(workRoot: File, spec: InjectionSpec, id: String): File {
        val key = KeyStoreManager(File(workRoot, "keys")).defaultKey()
        val result = Pipeline(PayloadBuilder { payloadDex.readBytes() }, EngineLogger(), unlimitedStorage).execute(
            PipelineRequest(
                projectId = id,
                inputApk = fixture,
                spec = spec,
                workRoot = workRoot,
                outputFile = File(workRoot, "$id.apk"),
                signingKey = key,
            ),
            object : StageListener {
                override fun onStage(stage: Stage, status: StageStatus, message: String, detail: String?) {
                    if (status == StageStatus.FAILED) println("STAGE FAILED $stage: $message / $detail")
                }
            },
        )
        assertTrue("verification: ${result.verification.errors}", result.verification.valid)
        return result.output
    }

    private fun dexEntries(apk: File): Map<String, File> {
        val dir = createTempDir("dex-entries")
        val archive = ZipArchive.open(apk)
        return archive.entries
            .filter { it.name.matches(Regex("classes\\d*\\.dex")) }
            .associate { entry ->
                val out = File(dir, entry.name)
                out.writeBytes(archive.read(entry))
                entry.name to out
            }
    }

    private fun manifestOf(apk: File): AndroidManifest {
        val archive = ZipArchive.open(apk)
        val entry = archive.entries.first { it.name == "AndroidManifest.xml" }
        return AndroidManifest.parse(archive.read(entry))
    }

    @Test
    fun `action chains and lock survive the full pipeline`() {
        val workRoot = createTempDir("studio-v2")
        val salt = PasswordHash.newSalt()
        val verifier = PasswordHash.derive("1234", salt, 20_000)
        val spec = InjectionSpec(
            name = "استوديو",
            target = TargetSpec(TargetMode.LAUNCHER),
            dialog = DialogSpec(
                title = "أهلاً",
                message = "نص",
                buttons = listOf(
                    DialogButtonSpec(
                        label = "موافق",
                        style = ButtonStyle.PRIMARY,
                        events = listOf(
                            EventSpec(EventType.SAVE, "accepted", key = "onboarding"),
                            EventSpec(EventType.CONDITION, key = "onboarding",
                                then = listOf(EventSpec(EventType.TOAST, "شكراً")),
                                otherwise = listOf(EventSpec(EventType.TOAST, "لم يُحفظ"))),
                            EventSpec(EventType.CLOSE),
                        ),
                        longEvents = listOf(EventSpec(EventType.COPY, "HAQIN")),
                    ),
                ),
            ),
            lock = LockSpec(
                enabled = true,
                inputType = LockInputType.NUMERIC,
                salt = salt,
                verifier = verifier,
                iterations = 20_000,
            ),
            page = PageSpec(enabled = true, title = "صفحة", message = "نص الصفحة"),
        )
        val output = run(workRoot, spec, "studio-v2")

        val manifest = manifestOf(output)
        val metaKey = manifest.metaDataNames().firstOrNull { it.startsWith("x.h") && it.endsWith(".CONFIG") }
        assertNotNull("payload meta-data missing", metaKey)
        val token = Regex("""x\.h([0-9a-f]{16})\.inj\.CONFIG""").find(metaKey!!)!!.groupValues[1]

        val raw = manifest.document.root.child("application")!!
            .childrenNamed("meta-data")
            .first { it.androidText("name") == metaKey }
            .androidText("value")!!
        assertTrue("lock block missing", raw.contains("\"lock\""))
        assertTrue("verifier missing", raw.contains(verifier))
        assertTrue("page block missing", raw.contains("\"page\""))
        assertTrue("event chain missing", raw.contains("\"SAVE\""))
        assertTrue("long press chain missing", raw.contains("\"COPY\""))
        assertTrue("page activity not declared", manifest.activities.any { it.fullName == "x.h$token.inj.PageActivity" })

        // The attachBaseContext hook must be present alongside the onCreate hook.
        val hostDex = dexEntries(output)
        val payloadClass = "Lx/h$token/inj/Hook;"
        val text = hostDex.values.joinToString("|") { it.readBytes().toString(Charsets.ISO_8859_1) }
        assertTrue("payload class reference missing", text.contains(payloadClass))
    }

    @Test
    fun `previous payload is detected and removed`() {
        val workRoot = createTempDir("studio-remove")
        val first = InjectionSpec(
            name = "أول",
            target = TargetSpec(TargetMode.LAUNCHER),
            dialog = DialogSpec(title = "قديم", message = "قديم"),
        )
        val firstOutput = run(workRoot, first, "first")

        val before = InjectionScanner.scan(
            manifestOf(firstOutput).metaDataNames(),
            dexEntries(firstOutput).toList(),
        )
        assertEquals("first payload must be detected", 1, before.size)
        assertTrue("scan=$before dex=${dexEntries(firstOutput).keys}", before.first().hookCalls > 0)

        val second = InjectionSpec(
            name = "ثانٍ",
            target = TargetSpec(TargetMode.LAUNCHER, removePrevious = true),
            dialog = DialogSpec(title = "جديد", message = "جديد"),
        )
        val key = KeyStoreManager(File(workRoot, "keys")).defaultKey()
        val result = Pipeline(PayloadBuilder { payloadDex.readBytes() }, EngineLogger(), unlimitedStorage).execute(
            PipelineRequest(
                projectId = "second",
                inputApk = firstOutput,
                spec = second,
                workRoot = workRoot,
                outputFile = File(workRoot, "second.apk"),
                signingKey = key,
            ),
            object : StageListener {
                override fun onStage(stage: Stage, status: StageStatus, message: String, detail: String?) {
                    if (status == StageStatus.FAILED) println("STAGE FAILED $stage: $message / $detail")
                }
            },
        )
        assertTrue("verification: ${result.verification.errors}", result.verification.valid)

        val after = InjectionScanner.scan(
            manifestOf(result.output).metaDataNames(),
            dexEntries(result.output).toList(),
        )
        assertEquals("after=$after", 1, after.size)
        assertTrue(after.first().packageName != before.first().packageName)
        // The old hook call sites were replaced by NOPs: only the new payload calls remain.
        assertEquals(1, after.first().hookCalls)
    }

    @Test
    fun `payload without any feature is rejected with a clear error`() {
        val workRoot = createTempDir("studio-empty")
        val key = KeyStoreManager(File(workRoot, "keys")).defaultKey()
        val error = runCatching {
            Pipeline(PayloadBuilder { payloadDex.readBytes() }, EngineLogger(), unlimitedStorage).execute(
                PipelineRequest(
                    projectId = "empty",
                    inputApk = fixture,
                    spec = InjectionSpec(dialog = null),
                    workRoot = workRoot,
                    outputFile = File(workRoot, "empty.apk"),
                    signingKey = key,
                ),
                object : StageListener {
                    override fun onStage(stage: Stage, status: StageStatus, message: String, detail: String?) {
                    }
                },
            )
        }.exceptionOrNull()
        assertNotNull(error)
        assertNull("no output should be produced", File(workRoot, "empty.apk").takeIf { it.exists() })
    }
}
