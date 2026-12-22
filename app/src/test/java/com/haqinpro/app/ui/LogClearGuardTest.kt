package com.haqinpro.app.ui

import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/** Clearing the engine log is irreversible, so the screen must ask before doing it. */
class LogClearGuardTest {

    private val source = File("src/main/java/com/haqinpro/app/ui/screens/HelpScreen.kt").readText()

    @Test
    fun `the clear button asks for confirmation`() {
        assertTrue(
            "the clear button must open the confirmation state, not clear directly",
            source.contains("{ confirmClearLog = true }"),
        )
        assertTrue(
            "the confirmation dialog must exist",
            source.contains("R.string.help_clear_confirm_title"),
        )
    }

    @Test
    fun `sharing failures are surfaced instead of dropped`() {
        assertTrue(
            "share outcomes must be reported to the user",
            source.contains("Sharing.message("),
        )
        assertTrue(
            "the old fire-and-forget share must be gone",
            !source.contains("runCatching { context.startActivity(Intent.createChooser"),
        )
    }
}
