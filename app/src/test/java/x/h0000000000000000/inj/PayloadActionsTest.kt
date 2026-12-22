package x.h0000000000000000.inj

import android.app.Activity
import android.content.Intent
import android.net.Uri
import android.os.Looper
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

/**
 * Button actions run inside the host app, where a missing browser, store or target activity must
 * degrade to a message instead of a crash — and must not silently do nothing.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [33])
class PayloadActionsTest {

    private fun activity(): Activity = Robolectric.buildActivity(Activity::class.java).setup().get()

    private fun idle() = shadowOf(Looper.getMainLooper()).idle()

    private fun lastIntent(host: Activity): Intent? = shadowOf(host).peekNextStartedActivity()

    @Test
    fun rating_without_a_store_opens_the_web_listing() {
        val host = activity()
        Actions.perform(host, null, "RATE", "", "")
        idle()
        val intent = lastIntent(host)
        assertNotNull("إجراء التقييم لم يفتح أي شاشة", intent)
        assertEquals(
            "https://play.google.com/store/apps/details?id=${host.packageName}",
            intent!!.data.toString(),
        )
    }

    @Test
    fun rating_prefers_the_market_when_a_store_answers_it() {
        val host = activity()
        val market = Intent(Intent.ACTION_VIEW, Uri.parse("market://details?id=${host.packageName}"))
        shadowOf(host.packageManager).addResolveInfoForIntent(
            market,
            android.content.pm.ResolveInfo().apply {
                activityInfo = android.content.pm.ActivityInfo().apply {
                    packageName = "com.android.vending"
                    name = "com.android.vending.Details"
                }
            },
        )
        Actions.perform(host, null, "RATE", "", "")
        idle()
        assertEquals("market://details?id=${host.packageName}", lastIntent(host)!!.data.toString())
    }

    @Test
    fun a_plain_url_gets_a_scheme_and_opens() {
        val host = activity()
        Actions.perform(host, null, "URL", "example.com/promo", "")
        idle()
        assertEquals("https://example.com/promo", lastIntent(host)!!.data.toString())
    }

    @Test
    fun telegram_handles_usernames_links_and_empty_values() {
        assertEquals("https://t.me/channel", Actions.telegramUrl("@channel"))
        assertEquals("https://t.me/channel", Actions.telegramUrl("channel"))
        assertEquals("https://t.me/joinchat/abc", Actions.telegramUrl("https://t.me/joinchat/abc"))
        assertEquals("tg://resolve?domain=x", Actions.telegramUrl("tg://resolve?domain=x"))
        assertEquals("", Actions.telegramUrl("   "))
    }

    @Test
    fun whatsapp_keeps_digits_and_encodes_the_prefilled_text() {
        assertEquals("https://wa.me/966500000000", Actions.whatsappUrl("+966 50 000 0000", ""))
        assertEquals(
            "https://wa.me/966500000000?text=%D8%A3%D9%87%D9%84%D8%A7%D9%8B",
            Actions.whatsappUrl("966500000000", "أهلاً"),
        )
        assertEquals("https://wa.me/", Actions.whatsappUrl("no digits here", ""))
        assertEquals("https://chat.example.com/x", Actions.whatsappUrl("https://chat.example.com/x", "x"))
    }

    @Test
    fun urls_keep_known_schemes_and_gain_https_otherwise() {
        assertEquals("https://a.example", Actions.normalizeUrl("a.example"))
        assertEquals("http://a.example", Actions.normalizeUrl("http://a.example"))
        assertEquals("tel:+123", Actions.normalizeUrl("tel:+123"))
        assertEquals("mailto:a@b.c", Actions.normalizeUrl("mailto:a@b.c"))
        assertEquals("", Actions.normalizeUrl(""))
    }

    @Test
    fun opening_a_missing_activity_reports_instead_of_crashing() {
        val host = activity()
        Actions.perform(host, null, "ACTIVITY", "com.example.host.DoesNotExist", "")
        idle()
        assertTrue("التطبيق المضيف يجب أن يبقى حياً", !host.isFinishing)
        assertNull("لا يجب فتح شاشة غير موجودة", lastIntent(host))
    }

    @Test
    fun an_unknown_action_changes_nothing() {
        val host = activity()
        Actions.perform(host, null, "SOMETHING_NEW", "x", "")
        idle()
        assertNull(lastIntent(host))
        assertTrue(!host.isFinishing)
    }

    @Test
    fun sharing_a_dialog_uses_a_chooser_with_the_text() {
        val host = activity()
        Actions.perform(host, null, "SHARE", "نص المشاركة", "")
        idle()
        val intent = lastIntent(host)
        assertNotNull(intent)
        assertEquals(Intent.ACTION_CHOOSER, intent!!.action)
        val inner = intent.getParcelableExtra<Intent>(Intent.EXTRA_INTENT)
        assertEquals("نص المشاركة", inner?.getStringExtra(Intent.EXTRA_TEXT))
    }
}
