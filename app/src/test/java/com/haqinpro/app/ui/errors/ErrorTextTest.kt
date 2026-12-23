package com.haqinpro.app.ui.errors

import android.app.Application
import androidx.test.core.app.ApplicationProvider
import com.haqinpro.app.ui.locale.AppLocales
import com.haqinpro.core.error.ErrorCatalog
import com.haqinpro.core.error.ErrorCode
import com.haqinpro.core.error.ErrorInfo
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * The Arabic wording lives in `:core` and the translations in resources; these tests fail when the
 * two drift apart, when a code has no wording, or when a non-Arabic locale leaks Arabic.
 */
@RunWith(RobolectricTestRunner::class)
@Config(application = Application::class, sdk = [33])
class ErrorTextTest {

    private val arabic = Regex("[\\u0600-\\u06FF]")

    private fun contextFor(tag: String) = AppLocales.localizedContext(
        ApplicationProvider.getApplicationContext<Application>(),
        tag,
    )

    @Test
    fun arabic_resources_match_the_catalog_wording() {
        val context = contextFor("ar")
        for (code in ErrorCode.entries) {
            val info = ErrorCatalog.of(code)
            assertEquals(code.name, info.titleAr, ErrorText.title(context, info))
            assertEquals(code.name, info.messageAr, ErrorText.message(context, info))
            assertEquals(code.name, info.solutionAr, ErrorText.solution(context, info))
        }
    }

    @Test
    fun every_code_is_translated_in_every_language() {
        for (tag in listOf("en", "ru", "tr")) {
            val context = contextFor(tag)
            val seen = mutableSetOf<String>()
            for (code in ErrorCode.entries) {
                val info = ErrorCatalog.of(code)
                val title = ErrorText.title(context, info)
                assertTrue("$tag: ${code.name} has no title", title.isNotBlank())
                assertTrue("$tag: ${code.name} has no message", ErrorText.message(context, info).isNotBlank())
                assertTrue("$tag: ${code.name} has no solution", ErrorText.solution(context, info).isNotBlank())
                assertFalse("$tag: ${code.name} still Arabic — $title", arabic.containsMatchIn(title))
                assertTrue("$tag: ${code.name} reuses the title “$title”", seen.add(title))
            }
        }
    }

    @Test
    fun a_code_this_build_does_not_know_still_gets_generic_wording() {
        val context = contextFor("en")
        val generic = ErrorText.title(context, ErrorInfo(titleAr = "عنوان", messageAr = "نص", solutionAr = "حل"))
        assertEquals(generic, ErrorText.title(context, ErrorInfo("عنوان", "نص", "حل", code = "HAP-9999")))
        assertNotEquals("عنوان", generic)
        assertFalse(arabic.containsMatchIn(generic))

        // Known codes never fall back to the generic panel.
        val known = ErrorCatalog.of(ErrorCode.SIGN_FAILED)
        assertNotEquals(generic, ErrorText.title(context, known))
    }
}
