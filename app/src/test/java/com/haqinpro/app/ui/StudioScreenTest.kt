package com.haqinpro.app.ui

import android.app.Application
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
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
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** Drives the real studio screen with the real view model, database and engine facade. */
@HiltAndroidTest
@RunWith(RobolectricTestRunner::class)
@Config(application = HiltTestApplication::class, sdk = [33])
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

    private fun scrollTo(text: String) {
        compose.onNode(hasScrollToNodeAction()).performScrollToNode(hasText(text))
        compose.waitForIdle()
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
            deps.projects(),
            deps.templates(),
            deps.facade(),
            deps.settings(),
            deps.workspace(),
        )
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

        scrollTo("الأزرار")
        compose.onNodeWithText("الأزرار").performClick()
        compose.waitForIdle()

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

        scrollTo("الأزرار")
        compose.onNodeWithText("الأزرار").performClick()
        compose.waitForIdle()
        compose.onNodeWithTag("add_button_menu").performClick()
        compose.waitForIdle()
        compose.onNodeWithText("زر إغلاق").performClick()
        compose.waitForIdle()

        // The first card is the expanded one, so its chain editor is the visible one.
        val before = viewModel.spec.value.dialog!!.buttons.first().chain().size
        scrollTo("إضافة حدث للنقرة")
        compose.onNodeWithText("إضافة حدث للنقرة").performClick()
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

        scrollTo("القفل")
        compose.onNodeWithText("القفل").performClick()
        compose.waitForIdle()
        compose.onNodeWithTag("lock_switch").performClick()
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

        scrollTo("الصفحة")
        compose.onNodeWithText("الصفحة").performClick()
        compose.waitForIdle()
        compose.onNodeWithTag("page_switch").performClick()
        compose.waitForIdle()

        scrollTo("عنوان الصفحة")
        compose.onNodeWithTag("page_title").assertExists()
        compose.onNodeWithText("قوالب صفحات جاهزة").assertExists()
    }

    @Test
    fun fab_tab_toggles_the_overlay_button() {
        compose.setContent {
            HaqinTheme { StudioScreen(projectId, viewModel, onBack = {}, onBuild = {}) }
        }
        compose.waitForIdle()

        scrollTo("الزر")
        compose.onNodeWithText("الزر").performClick()
        compose.waitForIdle()
        scrollTo("تفعيل الزر العائم")
        compose.onNodeWithText("تفعيل الزر العائم").assertIsDisplayed()
    }
}
