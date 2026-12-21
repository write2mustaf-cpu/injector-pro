package com.haqinpro.app.ui

import com.haqinpro.app.ui.screens.Section
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/**
 * The studio is the injection surface. Application settings (language, theme, storage folder,
 * keys, signing schemes) live in the settings screen only; two copies of the same setting drift
 * apart and then contradict each other.
 */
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

    @Test
    fun `the studio has no application-settings section`() {
        assertEquals(expectedSections, Section.entries.map { it.name })
        assertFalse(
            "no section may be named after app settings",
            Section.entries.any { it.name == "SETTINGS" || it.title.contains("إعدادات التطبيق") },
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
                "section ${section.name} ('${section.title}') is not an injection concern",
                injectionWords.any { section.title.contains(it) },
            )
        }
    }

    @Test
    fun `the studio screen never writes application settings`() {
        val source = File("src/main/java/com/haqinpro/app/ui/screens/StudioScreen.kt").readText()
        listOf(
            "setSignSchemes", "setQuickTest", "setKeepWorkspace",
            "setAlign16k", "setVerifyCrc", "setTheme", "setLanguage",
        ).forEach { setter ->
            assertFalse(
                "StudioScreen must not call $setter: that setting belongs to the settings screen",
                source.contains("$setter("),
            )
        }
    }

    @Test
    fun `the studio points to the settings screen instead of editing signing there`() {
        val source = File("src/main/java/com/haqinpro/app/ui/screens/StudioScreen.kt").readText()
        assertTrue(
            "the build section must offer a way to change signing settings elsewhere",
            source.contains("تعديل مخططات التوقيع في الإعدادات"),
        )
    }
}
