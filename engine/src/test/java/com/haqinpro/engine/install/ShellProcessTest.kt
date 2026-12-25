package com.haqinpro.engine.install

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * A stuck `su` or `pm` used to block the install coroutine forever: `readText()` never returns while
 * the child is alive. These run real child processes, including one that never exits.
 */
class ShellProcessTest {

    private fun start(vararg command: String): Process =
        ProcessBuilder(*command).start()

    @Test
    fun `captures stdout and a zero exit code`() {
        val result = ShellProcess.drain(start("sh", "-c", "echo hello"))
        assertFalse(result.timedOut)
        assertTrue(result.ok)
        assertEquals(0, result.exitCode)
        assertEquals("hello", result.output)
    }

    @Test
    fun `captures stderr and a non-zero exit code`() {
        val result = ShellProcess.drain(start("sh", "-c", "echo out; echo err >&2; exit 3"))
        assertFalse(result.timedOut)
        assertFalse(result.ok)
        assertEquals(3, result.exitCode)
        assertTrue(result.output.contains("out"))
        assertTrue(result.output.contains("err"))
    }

    @Test
    fun `a child that never exits is killed at the deadline`() {
        val began = System.currentTimeMillis()
        val result = ShellProcess.drain(start("sh", "-c", "sleep 30"), timeoutMs = 400)
        val elapsed = System.currentTimeMillis() - began
        assertTrue("drain should report the timeout", result.timedOut)
        assertFalse(result.ok)
        assertTrue("drain returned after ${elapsed}ms instead of the 400ms deadline", elapsed < 10_000)
    }
}
