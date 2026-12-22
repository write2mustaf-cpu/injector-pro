package x.h0000000000000000.inj

import android.app.Activity
import android.app.Dialog
import android.os.Looper
import android.view.View
import android.view.ViewGroup
import android.widget.EditText
import android.widget.TextView
import com.haqinpro.core.security.PasswordHash
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.After
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.shadows.ShadowDialog

/**
 * The password gate of the injected app: a wrong guess must cost an escalating wait, and the
 * attempt that reaches the configured limit must cost the longest wait of the ladder.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [33])
class LockLadderTest {

    @Before
    fun freshGate() {
        // The controller keeps the attempt counter and the visible dialog in statics, so one test
        // would otherwise inherit the ladder position of the previous one.
        LockController.resetSession()
        ShadowDialog.reset()
    }

    @After
    fun forgetGate() {
        // The unlocked flag is process wide: leaving it set would hide the gate from later tests.
        LockController.resetSession()
        ShadowDialog.reset()
    }

    private fun activity(): Activity = Robolectric.buildActivity(Activity::class.java).setup().get()

    private fun idle() = shadowOf(Looper.getMainLooper()).idle()

    private fun lockJson(max: Int, steps: List<Int>, exitAfter: Boolean = false): String {
        val salt = PasswordHash.newSalt()
        val verifier = PasswordHash.derive("1234", salt, 2_000)
        return """
            {"v":2,"pkg":"com.example.host","targets":[],
             "lock":{"mode":"SESSION","t":"قفل التطبيق","st":"أدخل الرمز","it":"NUMERIC",
                     "salt":"$salt","ver":"$verifier","iter":2000,"max":$max,
                     "ex":$exitAfter,"steps":[${steps.joinToString(",")}]},
             "dlg":{"t":"ت","m":"م"}}
        """.trimIndent()
    }

    private fun views(root: View?, out: MutableList<View>) {
        if (root == null) return
        out.add(root)
        if (root is ViewGroup) for (index in 0 until root.childCount) views(root.getChildAt(index), out)
    }

    private fun findButton(dialog: Dialog, label: String): TextView {
        val all = mutableListOf<View>()
        views(dialog.window!!.decorView, all)
        return all.filterIsInstance<TextView>()
            .first { it.text?.toString() == label && it !is EditText }
    }

    private fun feedbackTexts(dialog: Dialog): List<String> {
        val all = mutableListOf<View>()
        views(dialog.window!!.decorView, all)
        return all.filterIsInstance<TextView>().map { it.text?.toString().orEmpty() }
    }

    /** Lets a pending lockout elapse so the button accepts the next guess. */
    private fun waitOut(seconds: Long = 200) {
        shadowOf(Looper.getMainLooper()).idleFor(java.time.Duration.ofSeconds(seconds))
    }

    private fun attempt(dialog: Dialog, guess: String) {
        val all = mutableListOf<View>()
        views(dialog.window!!.decorView, all)
        all.filterIsInstance<EditText>().first().setText(guess)
        findButton(dialog, "فتح").performClick()
        idle()
    }

    @Test
    fun the_wait_escalates_and_the_limit_earns_the_longest_rung() {
        val host = activity()
        LockController.show(host, Cfg.parse(lockJson(max = 3, steps = listOf(1, 2, 3))))
        idle()
        val dialog = ShadowDialog.getLatestDialog()
        assertNotNull("بوابة القفل لم تظهر", dialog)

        attempt(dialog!!, "0000")
        assertTrue("المحاولة الأولى يجب أن تفرض أقصر انتظار: ${feedbackTexts(dialog)}",
            feedbackTexts(dialog).any { it.startsWith("انتظر 1") })
        waitOut()

        attempt(dialog, "0001")
        assertTrue("المحاولة الثانية يجب أن ترفع الانتظار: ${feedbackTexts(dialog)}",
            feedbackTexts(dialog).any { it.startsWith("انتظر 2") })

        waitOut()
        attempt(dialog, "0002")
        assertTrue("المحاولة التي تبلغ الحد يجب أن تأخذ أطول انتظار لا أقصره: ${feedbackTexts(dialog)}",
            feedbackTexts(dialog).any { it.startsWith("انتظر 3") })
    }

    @Test
    fun the_right_password_opens_the_app_without_waiting() {
        val host = activity()
        LockController.show(host, Cfg.parse(lockJson(max = 3, steps = listOf(30, 60, 120))))
        idle()
        val dialog = ShadowDialog.getLatestDialog()!!
        attempt(dialog, "1234")
        assertTrue("البوابة يجب أن تُغلق بعد الكلمة الصحيحة", !dialog.isShowing)
        assertTrue("النشاط يجب أن يبقى حياً", !host.isFinishing)
    }

    @Test
    fun the_limit_can_close_the_app_instead_of_waiting() {
        val host = activity()
        LockController.show(host, Cfg.parse(lockJson(max = 2, steps = listOf(1, 2), exitAfter = true)))
        idle()
        val dialog = ShadowDialog.getLatestDialog()!!
        attempt(dialog, "0000")
        assertTrue("لا إغلاق قبل بلوغ الحد", !host.isFinishing)
        waitOut(5)
        attempt(dialog, "0000")
        // Robolectric does not model finishAffinity(), so the observable part of the exit path is
        // that the gate closes at once instead of locking the field with a countdown.
        assertTrue("بلوغ الحد مع خيار الإغلاق يجب أن يغلق البوابة", !dialog.isShowing)
        assertTrue("لا يجب فرض انتظار عند الإغلاق: ${feedbackTexts(dialog)}",
            feedbackTexts(dialog).none { it.startsWith("انتظر") })
    }
}
