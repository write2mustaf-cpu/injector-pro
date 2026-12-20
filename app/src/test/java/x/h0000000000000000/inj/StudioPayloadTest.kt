package x.h0000000000000000.inj

import android.app.Activity
import android.app.Dialog
import android.os.Looper
import android.view.View
import android.view.ViewGroup
import android.widget.TextView
import com.haqinpro.core.security.PasswordHash
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.shadows.ShadowDialog

/**
 * Verifies the studio-v2 runtime: action chains, the password gate and the injected page.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [33])
class StudioPayloadTest {

    private fun activity(): Activity = Robolectric.buildActivity(Activity::class.java).setup().get()

    private fun idle() = shadowOf(Looper.getMainLooper()).idle()

    private fun texts(root: View): List<String> {
        val out = mutableListOf<String>()
        fun walk(view: View) {
            if (view is TextView) out.add(view.text?.toString().orEmpty())
            if (view is ViewGroup) for (i in 0 until view.childCount) walk(view.getChildAt(i))
        }
        walk(root)
        return out
    }

    @Test
    fun chain_runs_save_then_branch_and_close() {
        val json = """
            {"v":2,"pkg":"com.example.host","targets":[],
             "dlg":{"t":"ت","m":"م","w":"OPEN","f":"EVERY",
              "b":[{"l":"موافق","a":"DISMISS","v":"","s":1,
                    "ev":[{"t":"SAVE","k":"onboarding","v":"done"},
                          {"t":"CONDITION","k":"onboarding",
                           "th":[{"t":"TOAST","v":"ok"}],
                           "el":[{"t":"TOAST","v":"no"}]},
                          {"t":"CLOSE"}]}]}}
        """.trimIndent()
        val host = activity()
        val cfg = Cfg.parse(json)
        assertEquals("three chain steps", 3, cfg.dialog.buttons[0].events.size)

        DialogController.show(host, cfg, true)
        idle()

        val dialog = ShadowDialog.getLatestDialog()
        assertNotNull(dialog)
        val button = texts(dialog.window!!.decorView).firstOrNull { it == "موافق" }
        assertNotNull("button label rendered", button)

        val prefs = host.getSharedPreferences("haqin_inj_state", 0)
        assertEquals("flag must not exist before the click", null, prefs.getString("onboarding", null))

        clickLabel(dialog, "موافق")
        idle()

        assertEquals("SAVE step must persist the value", "done", prefs.getString("onboarding", null))
        assertFalse("CLOSE step must dismiss", dialog.isShowing)
    }

    @Test
    fun long_press_chain_is_exposed_to_the_button() {
        val json = """
            {"v":2,"pkg":"com.example.host","targets":[],
             "dlg":{"t":"ت","m":"م","b":[{"l":"اضغط","a":"DISMISS","v":"","s":1,
                    "ev":[{"t":"CLOSE"}],"lv":[{"t":"COPY","v":"HAQIN"}]}]}}
        """.trimIndent()
        val cfg = Cfg.parse(json)
        assertTrue(cfg.dialog.buttons[0].hasChain())
        assertTrue(cfg.dialog.buttons[0].hasLongChain())
        assertEquals("COPY", cfg.dialog.buttons[0].longEvents[0].type)
    }

    @Test
    fun lock_gate_accepts_the_right_password_only() {
        val salt = PasswordHash.newSalt()
        val verifier = PasswordHash.derive("1234", salt, 5_000)
        val json = """
            {"v":2,"pkg":"com.example.host","targets":[],
             "lock":{"mode":"SESSION","t":"قفل التطبيق","st":"أدخل الرمز","it":"NUMERIC",
                     "salt":"$salt","ver":"$verifier","iter":5000,"max":5,"steps":[5,30,60]},
             "dlg":{"t":"ت","m":"م"}}
        """.trimIndent()
        val host = activity()
        val cfg = Cfg.parse(json)
        assertNotNull("lock must parse", cfg.lock)
        assertTrue(LockCrypto.verify("1234", salt, verifier, 5_000))
        assertFalse(LockCrypto.verify("4321", salt, verifier, 5_000))

        LockController.show(host, cfg)
        idle()

        val dialog = ShadowDialog.getLatestDialog()
        assertNotNull("lock gate must be shown", dialog)
        assertTrue(dialog.isShowing)
        assertTrue(texts(dialog.window!!.decorView).any { it.contains("قفل التطبيق") })
        assertFalse("no unlock without a password", LockController.isUnlocked())
    }

    @Test
    fun page_renders_title_message_and_buttons() {
        val json = """
            {"v":2,"pkg":"com.example.host","targets":[],
             "page":{"t":"صفحة الترحيب","m":"نص الصفحة","b":[{"l":"متابعة","a":"DISMISS","s":1}]}}
        """.trimIndent()
        val host = activity()
        val cfg = Cfg.parse(json)
        assertNotNull(cfg.page)
        PageController.render(host, cfg)

        val all = texts(host.window.decorView)
        assertTrue("title rendered: $all", all.contains("صفحة الترحيب"))
        assertTrue("message rendered: $all", all.contains("نص الصفحة"))
        assertTrue("button rendered: $all", all.contains("متابعة"))
    }

    private fun clickLabel(dialog: Dialog, label: String) {
        val view = findView(dialog.window!!.decorView) { it is TextView && it.text?.toString() == label }
        assertNotNull("button $label", view)
        view!!.performClick()
    }

    private fun findView(root: View, predicate: (View) -> Boolean): View? {
        if (predicate(root)) return root
        if (root is ViewGroup) {
            for (i in 0 until root.childCount) {
                findView(root.getChildAt(i), predicate)?.let { return it }
            }
        }
        return null
    }
}
