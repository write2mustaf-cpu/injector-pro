package com.haqinpro.app.ui

import android.app.Application
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.hasScrollToNodeAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.performScrollToNode
import androidx.test.core.app.ApplicationProvider
import com.haqinpro.app.data.ProjectRepository
import com.haqinpro.app.data.SettingsRepository
import com.haqinpro.app.data.TemplateRepository
import com.haqinpro.app.engine.EngineFacade
import com.haqinpro.app.engine.Workspace
import com.haqinpro.app.ui.screens.StudioScreen
import com.haqinpro.app.ui.theme.HaqinTheme
import com.haqinpro.core.model.InjectionSpec
import dagger.hilt.EntryPoint
import dagger.hilt.InstallIn
import dagger.hilt.android.testing.HiltTestApplication
import dagger.hilt.android.testing.HiltAndroidRule
import dagger.hilt.android.testing.HiltAndroidTest
import dagger.hilt.components.SingletonComponent
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** Drives the real studio screen with the real view model, database and engine facade. */
@HiltAndroidTest
@RunWith(RobolectricTestRunner::class)
// Arabic qualifiers: the studio is Arabic-first, and its wording is asserted in Arabic.
@Config(application = HiltTestApplication::class, sdk = [33], qualifiers = "ar-rSA-ldrtl")
class StudioScreenTest {

    @get:Rule(order = 0)
    val hilt = HiltAndroidRule(this)

    @get:Rule(order = 1)
    val compose = createComposeRule()

    @EntryPoint
    @InstallIn(SingletonComponent::class)
    interface Deps {
        fun projects(): ProjectRepository
        fun templates(): TemplateRepository
        fun facade(): EngineFacade
        fun settings(): SettingsRepository
        fun workspace(): Workspace
    }

    private lateinit var viewModel: StudioViewModel
    private var projectId: String = ""

    private fun openSection(title: String) {
        scrollTo(title)
        compose.onNodeWithText(title).performClick()
        compose.waitForIdle()
    }

    private fun scrollTo(text: String) {
        // Expanding a section changes the list height, so the first scroll can land on a layout
        // that is one frame behind; retry after an idle instead of failing the whole suite.
        var attempt = 0
        while (true) {
            compose.waitForIdle()
            try {
                compose.onNode(hasScrollToNodeAction()).performScrollToNode(hasText(text))
                compose.waitForIdle()
                return
            } catch (error: AssertionError) {
                if (++attempt >= 3) throw error
            }
        }
    }

    @Before
    fun setUp() {
        hilt.inject()
        val deps = dagger.hilt.android.EntryPointAccessors.fromApplication(
            ApplicationProvider.getApplicationContext<Application>(),
            Deps::class.java,
        )
        projectId = runBlocking {
            deps.projects().create(
                name = "تطبيق اختبار",
                packageName = "com.example.demo",
                versionName = "1.0",
                versionCode = 1,
                inputPath = "/tmp/missing.apk",
                spec = InjectionSpec(),
            ).id
        }
        viewModel = StudioViewModel(
            ApplicationProvider.getApplicationContext(),
            deps.projects(),
            deps.templates(),
            deps.facade(),
            deps.settings(),
            deps.workspace(),
        )
    }

    @Test
    fun build_is_blocked_and_jumps_to_the_missing_dialog_text() {
        // The dialog is enabled by default but has no title and no message.
        var started = false
        compose.setContent {
            HaqinTheme {
                StudioScreen(projectId, viewModel, onBack = {}, onBuild = { started = true })
            }
        }
        compose.waitForIdle()

        compose.onNodeWithTag("build_now").performClick()
        compose.waitForIdle()

        // Nothing was started and the blocker card explains why.
        assertEquals(false, started)
        assertTrue(
            compose.onAllNodesWithText("الدايلوك بلا عنوان أو نص").fetchSemanticsNodes().isNotEmpty(),
        )
    }

    @Test
    fun a_lock_without_a_password_blocks_the_build() {
        var started = false
        compose.setContent {
            HaqinTheme {
                StudioScreen(projectId, viewModel, onBack = {}, onBuild = { started = true })
            }
        }
        compose.waitForIdle()
        // A dialog with text keeps the lock the only blocker, so the card must name it.
        viewModel.update {
            it.copy(
                dialog = it.dialog!!.copy(title = "عنوان", message = "نص"),
                lock = it.lock.copy(enabled = true),
            )
        }
        compose.waitForIdle()

        compose.onNodeWithTag("build_now").performClick()
        compose.waitForIdle()

        assertEquals(false, started)
        assertTrue(
            compose.onAllNodesWithText("القفل مفعّل بلا كلمة مرور").fetchSemanticsNodes().isNotEmpty(),
        )
    }

    @Test
    fun page_events_are_labelled_as_page_close_not_dialog_close() {
        compose.setContent {
            HaqinTheme { StudioScreen(projectId, viewModel, onBack = {}, onBuild = {}) }
        }
        compose.waitForIdle()
        // Given a page with its default "متابعة" button (a CLOSE event).
        viewModel.update { it.copy(page = it.page.copy(enabled = true)) }
        compose.waitForIdle()

        openSection("الصفحة الكاملة")
        scrollTo("أحداث الزر 1 (1)")
        compose.onAllNodesWithText("1. إغلاق الصفحة")[0].assertExists()
        // The dialog chain still says "إغلاق الدايلوك"; the page one must not.
        assertEquals(0, compose.onAllNodesWithText("1. إغلاق الدايلوك").fetchSemanticsNodes().size)
    }

    @Test
    fun chips_wrap_instead_of_scrolling_off_screen() {
        compose.setContent {
            HaqinTheme { StudioScreen(projectId, viewModel, onBack = {}, onBuild = {}) }
        }
        compose.waitForIdle()
        openSection("التوقيت والتكرار")
        // Every trigger option is laid out, including the last one that used to be clipped.
        scrollTo("عند الخروج")
        compose.onNodeWithText("عند الخروج").assertIsDisplayed()
    }

    @Test
    fun build_button_is_visible() {
        compose.setContent {
            HaqinTheme { StudioScreen(projectId, viewModel, onBack = {}, onBuild = {}) }
        }
        compose.waitForIdle()
        // Regression: the scrolling body used to consume the whole column and hide the footer.
        compose.onNodeWithText("ابنِ الآن").assertIsDisplayed()
    }

    @Test
    fun buttons_tab_adds_a_link_button_with_its_event_chain() {
        compose.setContent {
            HaqinTheme { StudioScreen(projectId, viewModel, onBack = {}, onBuild = {}) }
        }
        compose.waitForIdle()

        openSection("أزرار الدايلوك")

        compose.onNodeWithTag("add_button_menu").performClick()
        compose.waitForIdle()
        compose.onNodeWithText("زر رابط").performClick()
        compose.waitForIdle()

        // One preset creates the label plus a two-step chain (open URL, then close).
        val added = viewModel.spec.value.dialog!!.buttons.last()
        assertEquals("زيارة الرابط", added.label)
        assertEquals(2, added.chain().size)
        assertEquals("URL", added.chain().first().type.name)
    }

    @Test
    fun event_chain_accepts_new_steps() {
        compose.setContent {
            HaqinTheme { StudioScreen(projectId, viewModel, onBack = {}, onBuild = {}) }
        }
        compose.waitForIdle()

        openSection("أزرار الدايلوك")
        compose.onNodeWithTag("add_button_menu").performClick()
        compose.waitForIdle()
        compose.onNodeWithText("زر إغلاق").performClick()
        compose.waitForIdle()

        openSection("الأحداث")
        val before = viewModel.spec.value.dialog!!.buttons.first().chain().size
        scrollTo("إضافة حدث للنقرة")
        compose.onAllNodesWithText("إضافة حدث للنقرة")[0].performClick()
        compose.waitForIdle()
        compose.onNodeWithText("تأخير زمني").performClick()
        compose.waitForIdle()

        val chain = viewModel.spec.value.dialog!!.buttons.first().chain()
        assertEquals(before + 1, chain.size)
        assertEquals("تأخير زمني", chain.last().type.labelAr)
    }

    @Test
    fun lock_tab_exposes_password_and_attempts() {
        compose.setContent {
            HaqinTheme { StudioScreen(projectId, viewModel, onBack = {}, onBuild = {}) }
        }
        compose.waitForIdle()

        openSection("القفل")
        compose.onNodeWithTag("lock_switch_top").performClick()
        compose.waitForIdle()

        scrollTo("عنوان القفل")
        compose.onNodeWithTag("lock_password").assertExists()
        compose.onNodeWithText("عنوان القفل").assertExists()
        compose.onNodeWithText("نمط").assertExists()
    }

    @Test
    fun page_tab_offers_templates_and_fields() {
        compose.setContent {
            HaqinTheme { StudioScreen(projectId, viewModel, onBack = {}, onBuild = {}) }
        }
        compose.waitForIdle()

        openSection("الصفحة الكاملة")
        compose.onNodeWithTag("page_switch_top").performClick()
        compose.waitForIdle()

        scrollTo("عنوان الصفحة")
        compose.onNodeWithTag("page_title").assertExists()
        scrollTo("صورة الصفحة")
        compose.onNodeWithText("صورة الصفحة").assertExists()
    }

    @Test
    fun fab_tab_toggles_the_overlay_button() {
        compose.setContent {
            HaqinTheme { StudioScreen(projectId, viewModel, onBack = {}, onBuild = {}) }
        }
        compose.waitForIdle()

        openSection("الزر العائم")
        compose.onNodeWithTag("fab_switch").performClick()
        compose.waitForIdle()
        scrollTo("الشفافية")
        compose.onNodeWithText("الشفافية").assertIsDisplayed()
    }
}
