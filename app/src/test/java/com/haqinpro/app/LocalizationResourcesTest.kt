package com.haqinpro.app

import android.app.Application
import androidx.test.core.app.ApplicationProvider
import com.haqinpro.app.ui.locale.AppLanguage
import com.haqinpro.app.ui.locale.AppLocales
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * Guards the translation files themselves: a key that is missing, blank, still Arabic in a
 * non-Arabic locale, or whose format arguments drifted between languages fails the build here
 * rather than surfacing as a wrong label on a device.
 */
@RunWith(RobolectricTestRunner::class)
@Config(application = Application::class, sdk = [33])
class LocalizationResourcesTest {

    private val arabic = Regex("[\\u0600-\\u06FF]")
    private val placeholder = Regex("%(\\d+)\\$[sd]")

    private fun contextFor(tag: String) = AppLocales.localizedContext(
        ApplicationProvider.getApplicationContext<Application>(),
        tag,
    )

    private fun keys(): List<String> = R.string::class.java.fields.map { it.name }

    @Test
    fun every_key_resolves_in_every_language() {
        val arabicContext = contextFor("ar")
        val identifiers = R.string::class.java.fields.associate { it.name to it.getInt(null) }
        for (language in AppLanguage.entries) {
            val context = contextFor(language.tag)
            for (key in keys()) {
                val id = identifiers.getValue(key)
                val value = context.getString(id)
                assertTrue("${language.tag}: $key is blank", value.isNotBlank())
                if (language != AppLanguage.ARABIC) {
                    assertFalse(
                        "${language.tag}: $key still contains Arabic — “$value”",
                        arabic.containsMatchIn(value),
                    )
                }
                val reference = arabicContext.getString(id)
                // Order may follow the language's grammar; the set must not.
                assertEquals(
                    "${language.tag}: $key format arguments differ from Arabic",
                    placeholder.findAll(reference).map { it.value }.toSortedSet(),
                    placeholder.findAll(value).map { it.value }.toSortedSet(),
                )
            }
        }
    }

    @Test
    fun every_plural_has_the_forms_its_language_needs() {
        // Arabic and Russian pick a different form for 1, 2, 3-10 and 11+, so a plural that only
        // ships one/other silently reads wrong on a real device.
        val required = mapOf(
            "ar" to setOf("one", "two", "few", "many", "other"),
            "en" to setOf("one", "other"),
            "ru" to setOf("one", "few", "many", "other"),
            "tr" to setOf("one", "other"),
        )
        val ids = R.plurals::class.java.fields.associate { it.name to it.getInt(null) }
        assertTrue("no plurals found", ids.isNotEmpty())
        for ((tag, forms) in required) {
            val resources = contextFor(tag).resources
            for ((name, id) in ids) {
                for (form in forms) {
                    val quantity = quantityFor(form)
                    // Two placeholders is the widest shape any of these messages uses.
                    val text = resources.getQuantityString(id, quantity, quantity, quantity)
                    assertTrue("$tag: $name/$form is blank", text.isNotBlank())
                    if (tag != "ar") {
                        assertFalse("$tag: $name/$form still Arabic — “$text”", arabic.containsMatchIn(text))
                    }
                }
            }
        }
    }

    private fun quantityFor(form: String): Int = when (form) {
        "one" -> 1
        "two" -> 2
        "few" -> 3
        "many" -> 11
        else -> 100
    }

    @Test
    fun the_language_labels_are_written_in_their_own_language() {
        val arabic = contextFor("ar")
        assertEquals("العربية", arabic.getString(R.string.language_arabic))
        assertEquals("English", arabic.getString(R.string.language_english))
        assertEquals("Русский", arabic.getString(R.string.language_russian))
        assertEquals("Türkçe", arabic.getString(R.string.language_turkish))
    }

    @Test
    fun the_language_tag_of_an_unknown_value_falls_back_to_arabic() {
        assertEquals(AppLanguage.ARABIC, AppLanguage.of("de"))
        assertEquals(AppLanguage.ARABIC, AppLanguage.of(null))
        assertEquals(AppLanguage.ENGLISH, AppLanguage.of("en"))
        assertEquals(AppLanguage.RUSSIAN, AppLanguage.of("ru"))
        assertEquals(AppLanguage.TURKISH, AppLanguage.of("tr"))
        assertEquals(listOf("ar", "en", "ru", "tr"), AppLanguage.tags())
    }
}
