package com.haqinpro.app.engine

import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * The queue is judged before it starts: a missing input or a shared output must stop the batch
 * instead of failing halfway and leaving the user with half a result set.
 */
class BatchPreflightTest {

    private fun tempApk(bytes: Int = 1024): File =
        File.createTempFile("preflight", ".apk").also {
            it.deleteOnExit()
            it.writeBytes(ByteArray(bytes))
        }

    private fun item(
        id: String,
        input: File = tempApk(),
        output: File = File.createTempFile("out", ".apk").also { f -> f.delete(); f.deleteOnExit() },
        hasInjection: Boolean = true,
    ) = PreflightItem(id, id, input, output, hasInjection)

    @Test
    fun a_sound_queue_produces_no_issue() {
        assertEquals(emptyList<PreflightIssue>(), BatchPreflight.check(listOf(item("a"), item("b"))))
    }

    @Test
    fun a_missing_input_blocks_before_anything_runs() {
        val missing = File("/tmp/definitely-not-here-${System.nanoTime()}.apk")
        val issues = BatchPreflight.check(listOf(item("a", input = missing)))
        assertTrue(BatchPreflight.hasBlocking(issues))
        assertTrue(issues.single().message.contains("غير موجود"))
    }

    @Test
    fun an_empty_input_is_reported() {
        val empty = File.createTempFile("empty", ".apk").also { it.deleteOnExit() }
        val issues = BatchPreflight.check(listOf(item("a", input = empty)))
        assertTrue(issues.single().message.contains("فارغ"))
    }

    @Test
    fun writing_over_the_input_is_blocked() {
        val input = tempApk()
        val issues = BatchPreflight.check(listOf(item("a", input = input, output = input)))
        assertTrue(issues.any { it.message.contains("سيُفقد الأصل") })
    }

    @Test
    fun two_items_writing_the_same_file_are_blocked() {
        val shared = File.createTempFile("shared", ".apk").also { f -> f.delete(); f.deleteOnExit() }
        val issues = BatchPreflight.check(listOf(item("a", output = shared), item("b", output = shared)))
        assertEquals(2, issues.count { it.blocking && it.message.contains("نفس الملف") })
    }

    @Test
    fun a_repeated_project_is_blocked() {
        val issues = BatchPreflight.check(listOf(item("a"), item("a")))
        assertTrue(issues.any { it.message.contains("مكرر") })
    }

    @Test
    fun not_enough_space_blocks_with_the_exact_shortfall() {
        val issues = BatchPreflight.check(listOf(item("a"), item("b")), usableBytes = 1L)
        val space = issues.single { it.message.contains("المساحة") }
        assertTrue(space.blocking)
        assertTrue(space.message, space.message.contains("ينقص"))
    }

    @Test
    fun an_empty_spec_warns_without_blocking() {
        val issues = BatchPreflight.check(listOf(item("a", hasInjection = false)))
        assertEquals(1, issues.size)
        assertFalse(issues.single().blocking)
        assertFalse(BatchPreflight.hasBlocking(issues))
    }
}
