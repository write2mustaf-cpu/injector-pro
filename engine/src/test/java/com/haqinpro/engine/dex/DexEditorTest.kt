package com.haqinpro.engine.dex

import com.android.tools.smali.dexlib2.AccessFlags
import com.android.tools.smali.dexlib2.Opcode
import com.android.tools.smali.dexlib2.Opcodes
import com.android.tools.smali.dexlib2.immutable.ImmutableClassDef
import com.android.tools.smali.dexlib2.immutable.ImmutableMethod
import com.android.tools.smali.dexlib2.immutable.ImmutableMethodImplementation
import com.android.tools.smali.dexlib2.immutable.instruction.ImmutableInstruction10x
import com.android.tools.smali.dexlib2.immutable.instruction.ImmutableInstruction11x
import com.android.tools.smali.dexlib2.immutable.instruction.ImmutableInstruction21c
import com.android.tools.smali.dexlib2.immutable.instruction.ImmutableInstruction35c
import com.android.tools.smali.dexlib2.immutable.reference.ImmutableMethodReference
import com.android.tools.smali.dexlib2.immutable.reference.ImmutableStringReference
import com.android.tools.smali.dexlib2.writer.io.MemoryDataStore
import com.android.tools.smali.dexlib2.writer.pool.DexPool
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * The dex editor is exercised on a dex this test builds itself, so the input is known exactly and
 * the assertions describe real bytecode changes rather than a fixture's incidental content.
 */
class DexEditorTest {

    private val editor = DexEditor()

    private fun buildDex(): ByteArray {
        val makeText = ImmutableMethodReference(
            "Landroid/widget/Toast;",
            "makeText",
            listOf("Landroid/content/Context;", "Ljava/lang/CharSequence;", "I"),
            "Landroid/widget/Toast;",
        )
        val show = ImmutableMethodReference("Landroid/widget/Toast;", "show", emptyList(), "V")
        val instructions = listOf(
            ImmutableInstruction21c(Opcode.CONST_STRING, 0, ImmutableStringReference("مرحباً")),
            ImmutableInstruction35c(Opcode.INVOKE_STATIC, 1, 0, 0, 0, 0, 0, makeText),
            ImmutableInstruction11x(Opcode.MOVE_RESULT_OBJECT, 1),
            ImmutableInstruction35c(Opcode.INVOKE_VIRTUAL, 1, 1, 0, 0, 0, 0, show),
            ImmutableInstruction10x(Opcode.RETURN_VOID),
        )
        val method = ImmutableMethod(
            "Lcom/example/Sample;",
            "run",
            emptyList(),
            "V",
            AccessFlags.PUBLIC.value or AccessFlags.STATIC.value,
            emptySet(),
            emptySet(),
            ImmutableMethodImplementation(2, instructions, null, null),
        )
        val classDef = ImmutableClassDef(
            "Lcom/example/Sample;",
            AccessFlags.PUBLIC.value,
            "Ljava/lang/Object;",
            emptyList(),
            null,
            emptySet(),
            emptyList(),
            listOf(method),
        )
        val pool = DexPool(Opcodes.getDefault())
        pool.internClass(classDef)
        val store = MemoryDataStore()
        pool.writeTo(store)
        return store.data
    }

    @Test
    fun `lists classes with their method counts`() {
        val rows = editor.classes("classes.dex", buildDex())

        assertEquals(1, rows.size)
        assertEquals("com.example.Sample", rows.first().className)
        assertEquals(1, rows.first().methodCount)
        assertEquals("Ljava/lang/Object;", rows.first().superClass)
    }

    @Test
    fun `finds the toast show call`() {
        val sites = editor.findCalls("classes.dex", buildDex(), "Landroid/widget/Toast;->show")

        assertEquals(1, sites.size)
        assertEquals("Lcom/example/Sample;", sites.first().className)
        assertEquals("run", sites.first().methodName)
    }

    @Test
    fun `removing the toast call leaves valid bytecode and no call site`() {
        val original = buildDex()
        val result = editor.removeCalls("classes.dex", original, "Landroid/widget/Toast;->show")

        assertEquals(1, result.patched)
        assertTrue(result.changed)
        assertTrue(editor.validate(result.bytes).isEmpty())
        assertTrue(editor.findCalls("classes.dex", result.bytes, "Landroid/widget/Toast;->show").isEmpty())
        assertTrue(
            "the message text must stay untouched",
            editor.searchStrings("classes.dex", result.bytes, "مرحباً").isNotEmpty(),
        )
    }

    @Test
    fun `removing a value returning call is refused instead of corrupting the method`() {
        val error = runCatching {
            editor.removeCalls("classes.dex", buildDex(), "Landroid/widget/Toast;->makeText")
        }.exceptionOrNull()

        assertTrue("must fail loudly", error != null)
        assertTrue(error!!.message!!.contains("move-result"))
    }

    @Test
    fun `log injection inserts a tag and strip removes it`() {
        val original = buildDex()
        val injected = editor.injectLogging(
            "classes.dex",
            original,
            listOf("Lcom/example/Sample;" to "run"),
            level = "DEBUG",
        )

        assertEquals(1, injected.patched)
        assertTrue(editor.validate(injected.bytes).isEmpty())
        assertTrue(
            "the tag must be findable in the rewritten dex",
            editor.searchStrings("classes.dex", injected.bytes, "HaqinPro/").isNotEmpty(),
        )
        val smali = editor.smali(injected.bytes, "com.example.Sample")
        assertTrue(smali.contains("const-string"))
        assertTrue(smali.contains("Landroid/util/Log;->d"))

        val stripped = editor.stripLogging("classes.dex", injected.bytes)
        assertEquals(1, stripped.patched)
        assertTrue(editor.searchStrings("classes.dex", stripped.bytes, "HaqinPro/").isEmpty())
        assertTrue(editor.validate(stripped.bytes).isEmpty())
        assertTrue(
            "stripping must keep the original message",
            editor.searchStrings("classes.dex", stripped.bytes, "مرحباً").isNotEmpty(),
        )
    }

    @Test
    fun `smali dump shows the method and its instructions`() {
        val text = editor.smali(buildDex(), "com.example.Sample")

        assertTrue(text.contains(".class public Lcom/example/Sample;"))
        assertTrue(text.contains(".method public static run()V"))
        assertTrue(text.contains("invoke-virtual"))
        assertTrue(text.contains("return-void"))
    }

    @Test
    fun `a missing class is reported, not silently empty`() {
        val error = runCatching { editor.smali(buildDex(), "com.example.Missing") }.exceptionOrNull()
        assertTrue(error != null)
    }

    @Test
    fun `invalid dex bytes are refused`() {
        val error = runCatching { editor.classes("classes.dex", byteArrayOf(1, 2, 3)) }.exceptionOrNull()
        assertTrue(error != null)
    }

    @Test
    fun `validation reports nothing for the original dex`() {
        assertTrue(editor.validate(buildDex()).isEmpty())
        assertFalse(buildDex().isEmpty())
    }
}
