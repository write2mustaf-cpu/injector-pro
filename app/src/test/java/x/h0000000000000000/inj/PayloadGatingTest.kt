package x.h0000000000000000.inj

import android.app.Activity
import android.app.Dialog
import android.os.Looper
import android.view.View
import android.view.ViewGroup
import android.widget.CheckBox
import android.widget.TextView
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.shadows.ShadowDialog

/**
 * The rules a user feels but cannot see in a preview: how often a dialog comes back, the
 * "do not show again" box, and what happens when the payload is attached twice to one screen.
 *
 * Each case uses a fresh activity because the payload remembers per-activity state, while the
 * SharedPreferences behind the counters survive across activities inside one test.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [33])
class PayloadGatingTest {

    private fun activity(): Activity = Robolectric.buildActivity(Activity::class.java).setup().get()

    private fun idle() = shadowOf(Looper.getMainLooper()).idle()

    private fun config(frequency: String, everyN: Int = 3, dontShowAgain: Boolean = false): String =
        """
        {"v":2,"pkg":"com.example.host","onOpen":false,"onExit":false,"targets":[],
         "dlg":{"t":"عنوان","m":"نص","w":"OPEN","f":"$frequency","n":$everyN,"dl":0,
                "cc":true,"dna":$dontShowAgain,
                "b":[{"l":"حسناً","a":"DISMISS","v":"","s":1}]}}
        """.trimIndent()

    /** Shows the dialog on a fresh screen and reports whether it really appeared. */
    private fun shows(cfgJson: String): Boolean {
        ShadowDialog.reset()
        val host = activity()
        DialogController.show(host, Cfg.parse(cfgJson), false)
        idle()
        val dialog = ShadowDialog.getLatestDialog()
        return dialog != null && dialog.isShowing
    }

    private fun lastDialog(): Dialog = ShadowDialog.getLatestDialog()

    private fun findCheckBox(root: View?): CheckBox? {
        if (root == null) return null
        if (root is CheckBox) return root
        if (root is ViewGroup) {
            for (index in 0 until root.childCount) {
                findCheckBox(root.getChildAt(index))?.let { return it }
            }
        }
        return null
    }

    private fun texts(root: View): List<String> {
        val out = mutableListOf<String>()
        fun walk(view: View) {
            if (view is TextView) out.add(view.text?.toString().orEmpty())
            if (view is ViewGroup) for (index in 0 until view.childCount) walk(view.getChildAt(index))
        }
        walk(root)
        return out
    }

    @Test
    fun first_only_shows_exactly_once() {
        val json = config("FIRST")
        assertTrue("المرة الأولى يجب أن تظهر", shows(json))
        assertFalse("المرة الثانية يجب ألا تظهر", shows(json))
        assertFalse("المرة الثالثة يجب ألا تظهر", shows(json))
    }

    @Test
    fun every_n_shows_on_the_first_and_every_nth_time_after_it() {
        val json = config("EVERY_N", everyN = 3)
        assertTrue("الظهور الأول", shows(json))
        assertFalse("الثاني ممنوع", shows(json))
        assertFalse("الثالث ممنوع", shows(json))
        assertTrue("الرابع مسموح لأن العدّاد بلغ 3", shows(json))
    }

    @Test
    fun every_frequency_always_shows() {
        val json = config("EVERY")
        repeat(3) { attempt ->
            assertTrue("الظهور رقم ${attempt + 1} يجب أن يحدث", shows(json))
        }
    }

    @Test
    fun per_version_stays_hidden_until_the_version_changes() {
        val json = config("PER_VERSION")
        assertTrue("الظهور الأول لهذه النسخة", shows(json))
        assertFalse("نفس النسخة: لا تكرار", shows(json))
    }

    @Test
    fun never_again_blocks_every_frequency() {
        val host = activity()
        Store.setNeverAgain(host)
        assertFalse(shows(config("EVERY")))
        assertFalse(shows(config("FIRST")))
        assertFalse(shows(config("EVERY_N", everyN = 1)))
    }

    @Test
    fun the_do_not_show_again_box_persists_the_decision() {
        val json = config("EVERY", dontShowAgain = true)
        assertTrue(shows(json))
        val dialog = lastDialog()
        val checkBox = findCheckBox(dialog.window!!.decorView)
        assertNotNull("خانة «لا تعرض مجدداً» مفقودة", checkBox)
        checkBox!!.isChecked = true
        dialog.dismiss()
        idle()

        val host = activity()
        assertTrue("القرار لم يُحفظ", Store.neverAgain(host))
        assertFalse("بعد التحديد يجب ألا تظهر", shows(json))
    }

    @Test
    fun a_finishing_screen_never_gets_a_dialog() {
        ShadowDialog.reset()
        val host = activity()
        host.finish()
        DialogController.show(host, Cfg.parse(config("EVERY")), false)
        idle()
        assertNull("لا دايلوك على شاشة تُغلق", ShadowDialog.getLatestDialog())
    }

    @Test
    fun the_dialog_is_not_duplicated_on_the_same_screen() {
        val json = config("EVERY")
        ShadowDialog.reset()
        val host = activity()
        DialogController.show(host, Cfg.parse(json), false)
        idle()
        DialogController.show(host, Cfg.parse(json), false)
        idle()
        val shown = ShadowDialog.getShownDialogs().count { it.isShowing }
        assertEquals("يجب ألا يُعرض أكثر من دايلوك واحد على الشاشة نفسها", 1, shown)
    }

    @Test
    fun attaching_the_button_twice_adds_it_once() {
        val json = """
            {"v":2,"pkg":"com.example.host","onOpen":false,"onExit":false,"targets":[],
             "btn":{"md":"OVERLAY","sh":"CIRCLE","c":"#D9733B","ic":"★","al":100,
                    "x":0.86,"y":0.8,"a":"DISMISS","v":""}}
        """.trimIndent()
        val host = activity()
        val cfg = Cfg.parse(json)
        FabController.attach(host, cfg)
        FabController.attach(host, cfg)
        idle()
        val icons = texts(host.findViewById(android.R.id.content)).count { it == "★" }
        assertEquals("الحقن المزدوج يجب ألا يضيف زراً ثانياً", 1, icons)
    }

    @Test
    fun a_finishing_screen_never_gets_a_button() {
        val json = """
            {"v":2,"pkg":"com.example.host","onOpen":false,"onExit":false,"targets":[],
             "btn":{"md":"OVERLAY","sh":"CIRCLE","ic":"◆","al":100,"x":0.8,"y":0.8,
                    "a":"DISMISS","v":""}}
        """.trimIndent()
        val host = activity()
        host.finish()
        FabController.attach(host, Cfg.parse(json))
        idle()
        assertFalse(texts(host.findViewById(android.R.id.content)).contains("◆"))
    }
}
