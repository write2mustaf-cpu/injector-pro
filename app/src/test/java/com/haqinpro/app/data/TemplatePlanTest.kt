package com.haqinpro.app.data

import com.haqinpro.core.model.DialogSpec
import com.haqinpro.core.model.InjectionSpec
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class TemplatePlanTest {

    private fun template(name: String, title: String = "عنوان") = TemplatePayload(
        name = name,
        spec = InjectionSpec(name = name, dialog = DialogSpec(title = title, message = "نص")),
    )

    @Test
    fun `a new template is accepted unchanged`() {
        val result = planTemplateImport(emptyList(), listOf(template("ترحيب خاص")))
        assertEquals(1, result.accepted.size)
        assertEquals(0, result.skipped)
    }

    @Test
    fun `an existing name is skipped instead of duplicated`() {
        val result = planTemplateImport(listOf("ترحيب"), listOf(template("ترحيب")))
        assertTrue(result.accepted.isEmpty())
        assertEquals(1, result.skipped)
    }

    @Test
    fun `duplicates inside the same file are skipped`() {
        val result = planTemplateImport(emptyList(), listOf(template("أ"), template("أ")))
        assertEquals(1, result.accepted.size)
        assertEquals(1, result.skipped)
    }

    @Test
    fun `blank names and empty specs are refused`() {
        val result = planTemplateImport(
            emptyList(),
            listOf(template("   "), TemplatePayload("فارغ", InjectionSpec(dialog = null))),
        )
        assertTrue(result.accepted.isEmpty())
        assertEquals(2, result.skipped)
    }

    @Test
    fun `names are trimmed and capped`() {
        val result = planTemplateImport(
            emptyList(),
            listOf(template("  قصير  "), template("ت".repeat(80))),
        )
        assertEquals(listOf("قصير", "ت".repeat(MAX_TEMPLATE_NAME)), result.accepted.map { it.name })
    }

    @Test
    fun `an import never overwrites an existing template`() {
        val result = planTemplateImport(listOf("ترحيب"), listOf(template("ترحيب", title = "عنوان مختلف")))
        assertTrue(result.accepted.none { it.name == "ترحيب" })
    }
}
