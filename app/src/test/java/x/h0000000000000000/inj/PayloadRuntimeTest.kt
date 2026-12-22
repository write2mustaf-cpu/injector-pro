package x.h0000000000000000.inj

import android.app.Activity
import android.os.Looper
import android.view.View
import android.view.ViewGroup
import android.widget.TextView
import org.junit.Assert.assertEquals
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
 * Exercises the payload that is injected into the host app: the dialog must really appear
 * with its buttons, and the floating button must be attached to the activity content.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [33])
class PayloadRuntimeTest {

    private val json = """
        {"v":1,"pkg":"com.example.host","onOpen":false,"onExit":false,"targets":[],
         "dlg":{"t":"عنوان الدايلوك","m":"نص الرسالة","ic":"★","bg":"#FFFDF8","fg":"#2B2118",
                "ac":"#D9733B","cr":24,"el":12,"fs":16,"cc":true,"dna":true,
                "w":"OPEN","f":"EVERY","n":3,"dl":0,
                "b":[{"l":"حسناً","a":"DISMISS","v":"","s":1},{"l":"زيارة","a":"URL","v":"https://example.com","s":0}]},
         "btn":{"sh":"ROUNDED","c":"#D9733B","ic":"؟","al":100,"x":0.86,"y":0.8,"a":"DISMISS","v":""}}
    """.trimIndent()

    private fun activity(): Activity = Robolectric.buildActivity(Activity::class.java).setup().get()

    @Test
    fun config_parses_the_dialog_and_its_buttons() {
        val cfg = Cfg.parse(json)
        assertNotNull(cfg.dialog)
        assertEquals("عنوان الدايلوك", cfg.dialog.title)
        assertEquals(2, cfg.dialog.buttons.size)
        assertEquals("زيارة", cfg.dialog.buttons[1].label)
        assertEquals("URL", cfg.dialog.buttons[1].action)
        assertEquals("https://example.com", cfg.dialog.buttons[1].value)
        assertTrue("primary flag survives parsing", cfg.dialog.buttons[0].primary)
        assertNotNull("floating button config", cfg.fab)
        assertEquals("؟", cfg.fab.icon)
    }

    @Test
    fun dialog_is_shown_with_title_message_and_buttons() {
        val host = activity()
        DialogController.show(host, Cfg.parse(json), false)
        shadowOf(Looper.getMainLooper()).idle()

        val dialog = ShadowDialog.getLatestDialog()
        assertNotNull("the injected dialog must be shown", dialog)
        assertTrue("dialog must be visible", dialog!!.isShowing)

        val texts = mutableListOf<String>()
        collectTexts(dialog.window!!.decorView, texts)
        assertTrue("title must be rendered, found $texts", texts.contains("عنوان الدايلوك"))
        assertTrue("message must be rendered, found $texts", texts.contains("نص الرسالة"))
        assertTrue("expected both buttons, found $texts", texts.containsAll(listOf("حسناً", "زيارة")))
    }

    @Test
    fun dialog_message_links_are_clickable() {
        val withLink = json.replace(
            "نص الرسالة",
            "زوروا قناتنا https://example.com/channel للمزيد",
        )
        val host = activity()
        DialogController.show(host, Cfg.parse(withLink), false)
        shadowOf(Looper.getMainLooper()).idle()

        val dialog = ShadowDialog.getLatestDialog()
        assertNotNull(dialog)
        val views = mutableListOf<View>()
        collectViews(dialog!!.window!!.decorView, views)
        val message = views.filterIsInstance<TextView>()
            .firstOrNull { it.text?.contains("example.com") == true }
        assertNotNull("message view must exist", message)
        assertTrue("links must be clickable", message!!.linksClickable)
        assertTrue(
            "autoLink must install a movement method",
            message.movementMethod is android.text.method.LinkMovementMethod,
        )
    }

    @Test
    fun floating_button_is_attached_to_the_host_content() {
        val host = activity()
        FabController.attach(host, Cfg.parse(json))
        shadowOf(Looper.getMainLooper()).idle()

        val views = mutableListOf<View>()
        collectViews(host.findViewById(android.R.id.content), views)
        assertTrue(
            "the overlay button must be attached to android.R.id.content",
            views.any { it is TextView && it.text?.toString() == "؟" },
        )
    }

    @Test
    fun inline_button_sits_inside_the_content_with_its_label() {
        val inline = json.replace(
            "\"btn\":{\"sh\":\"ROUNDED\"",
            "\"btn\":{\"md\":\"INLINE\",\"lb\":\"قناتنا\",\"sh\":\"ROUNDED\"",
        )
        val cfg = Cfg.parse(inline)
        assertEquals("INLINE", cfg.fab.mode)
        assertEquals("قناتنا", cfg.fab.label)

        val host = activity()
        FabController.attach(host, cfg)
        shadowOf(Looper.getMainLooper()).idle()

        val content = host.findViewById<ViewGroup>(android.R.id.content)
        val button = (0 until content.childCount)
            .map { content.getChildAt(it) }
            .filterIsInstance<TextView>()
            .firstOrNull { it.text?.contains("قناتنا") == true }
        assertNotNull("the inline button must be a direct child of the content view", button)
        assertTrue("inline buttons are not draggable", button!!.hasOnClickListeners())
        assertTrue(
            "inline buttons keep their measured height",
            button.layoutParams.height > 0,
        )
    }

    @Test
    fun menu_entry_is_added_once_and_carries_the_label() {
        val menuJson = json.replace(
            "\"btn\":{\"sh\":\"ROUNDED\"",
            "\"btn\":{\"md\":\"MENU\",\"lb\":\"قناتنا\",\"sh\":\"ROUNDED\"",
        )
        val cfg = Cfg.parse(menuJson)
        val host = activity()
        val anchor = TextView(host)
        host.setContentView(anchor)
        val menu = android.widget.PopupMenu(host, anchor).menu

        assertTrue("the payload must add an item", MenuController.inject(host, menu, cfg))
        assertEquals("the item must carry the label", "قناتنا", menu.getItem(0).title)
        assertTrue(
            "a second call must not duplicate the entry",
            MenuController.inject(host, menu, cfg),
        )
        assertEquals(1, menu.size())
    }

    @Test
    fun menu_placement_does_not_add_a_floating_button() {
        val menuJson = json.replace(
            "\"btn\":{\"sh\":\"ROUNDED\"",
            "\"btn\":{\"md\":\"MENU\",\"lb\":\"قناتنا\",\"sh\":\"ROUNDED\"",
        )
        val host = activity()
        FabController.attach(host, Cfg.parse(menuJson))
        shadowOf(Looper.getMainLooper()).idle()

        val views = mutableListOf<View>()
        collectViews(host.findViewById(android.R.id.content), views)
        assertTrue(
            "menu placement must not overlay a button",
            views.none { it is TextView && it.text?.toString() == "قناتنا" },
        )
    }

    @Test
    fun broken_config_never_reaches_the_host_app() {
        // A corrupt config parses to null ("no config"), so nothing can reach the host app.
        assertNull("corrupt json must read as no config", Cfg.parse("{not valid json"))
        assertNull("empty json must read as no config", Cfg.parse(""))
        assertNull("null text must read as no config", Cfg.parse(null))

        val host = activity()
        Hook.run(host)
        shadowOf(Looper.getMainLooper()).idle()
        assertTrue("host activity survives a payload call without config", !host.isFinishing)
    }

    private fun collectTexts(root: View, out: MutableList<String>) {
        if (root is TextView) out.add(root.text?.toString().orEmpty())
        if (root is ViewGroup) {
            for (index in 0 until root.childCount) collectTexts(root.getChildAt(index), out)
        }
    }

    private fun collectViews(root: View?, out: MutableList<View>) {
        if (root == null) return
        out.add(root)
        if (root is ViewGroup) {
            for (index in 0 until root.childCount) collectViews(root.getChildAt(index), out)
        }
    }
}
