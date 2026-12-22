package com.haqinpro.app.ui

import android.content.Context
import android.content.res.Configuration
import androidx.test.core.app.ApplicationProvider
import com.haqinpro.app.R
import com.haqinpro.app.ui.locale.AppLocales
import com.haqinpro.app.ui.screens.Section
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.util.Locale

/**
 * The studio is the injection surface. Application settings (language, theme, storage folder,
 * keys, signing schemes) live in the settings screen only; two copies of the same setting drift
 * apart and then contradict each other.
 *
 * The titles are resources now, so the wording assertions resolve them in Arabic — the language
 * they were written for — instead of matching literals in the source.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [33])
class StudioScopeTest {

    private val expectedSections = listOf(
        "PREVIEW",
        "TARGET",
        "DIALOG",
        "BUTTONS",
        "EVENTS",
        "TIMING",
        "FAB",
        "LOCK",
        "PAGE",
        "APPEARANCE",
        "TEMPLATES",
        "BUILD",
        "LOG",
    )

    private val base: Context = ApplicationProvider.getApplicationContext()
    private val arabic: Context = AppLocales.localizedContext(base, "ar")

    private fun title(section: Section): String = arabic.getString(section.titleRes)

    @Test
    fun `the studio has no application-settings section`() {
        assertEquals(expectedSections, Section.entries.map { it.name })
        assertFalse(
            "no section may be named after app settings",
            Section.entries.any { it.name == "SETTINGS" || title(it).contains("إعدادات التطبيق") },
        )
    }

    @Test
    fun `every studio section is about injection or the dialog`() {
        val injectionWords = listOf(
            "المعاينة", "الهدف", "الدايلوك", "أزرار", "الأحداث", "التوقيت",
            "الزر العائم", "القفل", "الصفحة", "المظهر", "القوالب", "البناء", "السجل",
        )
        Section.entries.forEach { section ->
            assertTrue(
                "section ${section.name} ('${title(section)}') is not an injection concern",
                injectionWords.any { title(section).contains(it) },
            )
        }
    }

    @Test
    fun `every section title exists in all four languages`() {
        val tags = listOf("ar", "en", "ru", "tr")
        Section.entries.forEach { section ->
            tags.forEach { tag ->
                val text = AppLocales.localizedContext(base, tag).getString(section.titleRes)
                assertTrue("section ${section.name} has no $tag title", text.isNotBlank())
            }
        }
        assertEquals(
            "the four languages must not collapse into one",
            4,
            tags.map { AppLocales.localizedContext(base, it).getString(R.string.studio_section_dialog) }
                .toSet()
                .size,
        )
    }

    @Test
    fun `the language configuration really switches the direction`() {
        assertEquals(Locale("ar"), AppLocales.configuration(Configuration(), "ar").locales[0])
        assertEquals(
            Configuration.SCREENLAYOUT_LAYOUTDIR_RTL,
            AppLocales.configuration(Configuration(), "ar").screenLayout and
                Configuration.SCREENLAYOUT_LAYOUTDIR_MASK,
        )
        assertEquals(
            Configuration.SCREENLAYOUT_LAYOUTDIR_LTR,
            AppLocales.configuration(Configuration(), "en").screenLayout and
                Configuration.SCREENLAYOUT_LAYOUTDIR_MASK,
        )
    }
}
