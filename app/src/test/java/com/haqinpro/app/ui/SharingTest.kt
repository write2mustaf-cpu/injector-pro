package com.haqinpro.app.ui

import android.content.Context
import androidx.core.content.FileProvider
import androidx.test.core.app.ApplicationProvider
import com.haqinpro.app.ui.components.Sharing
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import java.io.File

/** A share button that fails must say so: these are the outcomes the screens report. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [33])
class SharingTest {

    private val context: Context = ApplicationProvider.getApplicationContext()

    @Before
    fun resetProviderCache() {
        // FileProvider caches its path strategy statically per authority, but Robolectric gives each
        // test method a new temp data dir: without this reset the second test looks for roots that
        // belong to the first test's directory.
        val field = FileProvider::class.java.getDeclaredField("sCache")
        field.isAccessible = true
        (field.get(null) as MutableMap<*, *>).clear()
    }

    private fun outputFile(name: String = "app-signed.apk"): File {
        val dir = File(context.filesDir, "outputs").apply { mkdirs() }
        return File(dir, name).apply { writeText("apk") }
    }

    @Test
    fun `sharing an output file starts a chooser with a readable uri`() {
        val file = outputFile()
        val outcome = Sharing.shareFile(context, file, "application/vnd.android.package-archive", "مشاركة")

        assertEquals(Sharing.Outcome.Shared, outcome)
        assertNull("a successful share needs no message", Sharing.message(context, outcome))
        val started = shadowOf(context as android.app.Application).nextStartedActivity
        assertNotNull("a chooser must be started", started)
        assertEquals(android.content.Intent.ACTION_CHOOSER, started.action)
        assertTrue(
            "the receiving app needs read access",
            started.flags and android.content.Intent.FLAG_GRANT_READ_URI_PERMISSION != 0,
        )
    }

    @Test
    fun `a missing file is reported instead of throwing`() {
        val outcome = Sharing.shareFile(context, File(context.filesDir, "nope.apk"), "application/vnd.android.package-archive", "مشاركة")

        assertTrue(outcome is Sharing.Outcome.Failed)
        assertTrue(Sharing.message(context, outcome)!!.contains("nope.apk"))
    }

    @Test
    fun `a file outside the provider roots is reported, not crashed`() {
        val outside = File(context.cacheDir.parentFile ?: context.cacheDir, "outside-${System.nanoTime()}.apk")
            .apply { writeText("apk") }
        try {
            val outcome = Sharing.shareFile(context, outside, "application/vnd.android.package-archive", "مشاركة")
            assertTrue("expected NotShareable, got $outcome", outcome is Sharing.Outcome.NotShareable)
            // Compared against the resource: the default test locale is en-US, not Arabic.
            assertEquals(
                context.getString(com.haqinpro.app.R.string.share_not_shareable),
                Sharing.message(context, outcome),
            )
        } finally {
            outside.delete()
        }
    }

    @Test
    fun `sharing text reports success and every failure carries a fix`() {
        val outcome = Sharing.shareText(context, "تقرير", "سطر السجل", "مشاركة السجل")
        assertEquals(Sharing.Outcome.Shared, outcome)

        listOf(
            Sharing.Outcome.NoReceiver,
            Sharing.Outcome.NotShareable("سبب"),
            Sharing.Outcome.Failed("سبب"),
        ).forEach { failure ->
            val message = Sharing.message(context, failure)
            assertNotNull(message)
            assertTrue("the message must suggest what to do", message!!.contains("—"))
        }
    }
}
