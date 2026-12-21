package com.haqinpro.core.validation

import com.haqinpro.core.model.ButtonAction
import com.haqinpro.core.model.ButtonStyle
import com.haqinpro.core.model.DialogButtonSpec
import com.haqinpro.core.model.DialogSpec
import com.haqinpro.core.model.EventSpec
import com.haqinpro.core.model.EventType
import com.haqinpro.core.model.FabPlacement
import com.haqinpro.core.model.FabSpec
import com.haqinpro.core.model.InjectionSpec
import com.haqinpro.core.model.LockSpec
import com.haqinpro.core.model.PageSpec
import com.haqinpro.core.model.TargetMode
import com.haqinpro.core.model.TargetSpec
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SpecValidatorTest {

    private fun spec(
        dialog: DialogSpec? = DialogSpec(title = "عنوان", message = "نص"),
        fab: FabSpec = FabSpec(),
        lock: LockSpec = LockSpec(),
        page: PageSpec = PageSpec(),
        target: TargetSpec = TargetSpec(),
    ) = InjectionSpec(target = target, dialog = dialog, fab = fab, lock = lock, page = page)

    private fun fields(issues: List<SpecIssue>) = issues.map { it.field }.toSet()

    @Test
    fun `a valid dialog has no issues`() {
        assertTrue(SpecValidator.validate(spec()).isEmpty())
    }

    @Test
    fun `an empty dialog is reported before building`() {
        val issues = SpecValidator.validate(spec(dialog = DialogSpec(title = " ", message = "")))
        assertTrue(SpecField.DIALOG_TEXT in fields(issues))
        assertTrue(SpecValidator.blockers(issues).isNotEmpty())
        assertTrue("the hint must explain the fix", issues.first().hintAr.isNotBlank())
    }

    @Test
    fun `a lock without a password blocks the build`() {
        val issues = SpecValidator.validate(spec(lock = LockSpec(enabled = true)))
        val issue = issues.first { it.field == SpecField.LOCK_PASSWORD }
        assertTrue(issue.blocking)
        assertTrue(issue.hintAr.contains("PBKDF2"))
    }

    @Test
    fun `a lock with a verifier passes`() {
        val lock = LockSpec(enabled = true, salt = "c2FsdA==", verifier = "dmVy")
        assertTrue(SpecValidator.validate(spec(lock = lock)).none { it.blocking })
    }

    @Test
    fun `weak iteration count is a warning not a blocker`() {
        val lock = LockSpec(enabled = true, salt = "s", verifier = "v", iterations = 1_000)
        val issue = SpecValidator.validate(spec(lock = lock)).first { it.messageAr.contains("PBKDF2") }
        assertFalse(issue.blocking)
    }

    @Test
    fun `a page without buttons is reported`() {
        val issues = SpecValidator.validate(spec(page = PageSpec(enabled = true, buttons = emptyList())))
        assertTrue(SpecField.PAGE_BUTTONS in fields(issues))
    }

    @Test
    fun `an invalid url inside a button chain is caught`() {
        val button = DialogButtonSpec(
            label = "زيارة",
            style = ButtonStyle.PRIMARY,
            events = listOf(EventSpec(EventType.URL, "example.com")),
        )
        val issues = SpecValidator.validate(spec(dialog = DialogSpec(title = "t", buttons = listOf(button))))
        assertTrue(issues.any { it.messageAr.contains("رابط غير صالح") })
    }

    @Test
    fun `a legacy action without a value is caught`() {
        val button = DialogButtonSpec("افتح", action = ButtonAction.URL, value = "")
        val issues = SpecValidator.validate(spec(dialog = DialogSpec(title = "t", buttons = listOf(button))))
        assertTrue(issues.any { it.messageAr.contains("رابط غير صالح") })
    }

    @Test
    fun `a fab with an action but no value is caught`() {
        val issues = SpecValidator.validate(
            spec(fab = FabSpec(enabled = true, action = ButtonAction.ACTIVITY, value = "")),
        )
        assertTrue(SpecField.FAB_VALUE in fields(issues))
    }

    @Test
    fun `a menu fab targeting the application is rejected`() {
        val issues = SpecValidator.validate(
            spec(
                fab = FabSpec(enabled = true, placement = FabPlacement.MENU),
                target = TargetSpec(mode = TargetMode.APPLICATION),
            ),
        )
        assertTrue(SpecField.FAB_PLACEMENT in fields(issues))
    }

    @Test
    fun `specific target without activities is rejected`() {
        val issues = SpecValidator.validate(spec(target = TargetSpec(mode = TargetMode.SPECIFIC)))
        assertTrue(SpecField.TARGET_ACTIVITIES in fields(issues))
    }

    @Test
    fun `an empty spec is rejected`() {
        val issues = SpecValidator.validate(spec(dialog = null))
        assertTrue(issues.any { it.messageAr == "لا يوجد شيء للحقن" })
    }

    @Test
    fun `a non numeric delay inside a chain is rejected`() {
        val button = DialogButtonSpec(
            label = "تأخير",
            events = listOf(EventSpec(EventType.DELAY, "ثانية")),
        )
        val issues = SpecValidator.validate(spec(dialog = DialogSpec(title = "t", buttons = listOf(button))))
        assertTrue(issues.any { it.messageAr == "مدة التأخير غير صالحة" })
    }

    @Test
    fun `the first blocker follows the spec order so the editor can jump to it`() {
        val issues = SpecValidator.validate(
            spec(
                dialog = DialogSpec(title = "", message = ""),
                lock = LockSpec(enabled = true),
            ),
        )
        assertEquals(listOf(SpecField.DIALOG_TEXT, SpecField.LOCK_PASSWORD), issues.map { it.field })
    }
}
