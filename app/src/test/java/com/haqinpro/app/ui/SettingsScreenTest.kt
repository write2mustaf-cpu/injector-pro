package com.haqinpro.app.ui

import android.app.Application
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import androidx.test.core.app.ApplicationProvider
import com.haqinpro.app.data.SettingsRepository
import com.haqinpro.app.ui.locale.ProvideAppLanguage
import com.haqinpro.app.ui.screens.SettingsScreen
import com.haqinpro.app.ui.screens.matchingSettingsBlocks
import com.haqinpro.app.ui.theme.HaqinTheme
import dagger.hilt.EntryPoint
import dagger.hilt.InstallIn
import dagger.hilt.android.testing.HiltAndroidRule
import dagger.hilt.android.testing.HiltAndroidTest
import dagger.hilt.android.testing.HiltTestApplication
import dagger.hilt.components.SingletonComponent
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** Exercises the settings screen's search, signing schemes and backup card against real storage. */
@HiltAndroidTest
@RunWith(RobolectricTestRunner::class)
@Config(application = HiltTestApplication::class, sdk = [33])
class SettingsScreenTest {

    @get:Rule(order = 0)
    val hilt = HiltAndroidRule(this)

    @get:Rule(order = 1)
    val compose = createComposeRule()

    @EntryPoint
    @InstallIn(SingletonComponent::class)
    interface Deps {
        fun settings(): SettingsRepository
        fun keyStoreManager(): com.haqinpro.engine.sign.KeyStoreManager
        fun silentInstaller(): com.haqinpro.engine.install.SilentInstaller
    }

    private lateinit var viewModel: SettingsViewModel

    @Before
    fun setUp() {
        hilt.inject()
        val deps = dagger.hilt.android.EntryPointAccessors.fromApplication(
            ApplicationProvider.getApplicationContext<Application>(),
            Deps::class.java,
        )
        viewModel = SettingsViewModel(
            deps.settings(),
            deps.keyStoreManager(),
            deps.silentInstaller(),
            ApplicationProvider.getApplicationContext(),
        )
    }

    @Test
    fun search_narrows_the_page_and_explains_an_empty_result() {
        compose.setContent {
            HaqinTheme { ProvideAppLanguage("ar") { SettingsScreen(viewModel, onBack = {}) } }
        }
        compose.waitForIdle()
        compose.onNodeWithText("المظهر").assertIsDisplayed()

        compose.onNodeWithTag("settings_search").performTextInput("zzz")
        compose.waitForIdle()
        assertTrue(
            compose.onAllNodesWithText("لا إعداد يطابق «zzz». جرّب كلمة أقصر مثل «توقيع» أو «مظهر».")
                .fetchSemanticsNodes().isNotEmpty(),
        )
        assertEquals(0, compose.onAllNodesWithText("مخططات التوقيع").fetchSemanticsNodes().size)
    }

    @Test
    fun searching_for_signing_hides_the_theme_card() {
        compose.setContent {
            HaqinTheme { ProvideAppLanguage("ar") { SettingsScreen(viewModel, onBack = {}) } }
        }
        compose.waitForIdle()

        compose.onNodeWithTag("settings_search").performTextInput("sign")
        compose.waitForIdle()
        // The settings page is a plain scrolling Column, so scroll the node itself into view.
        compose.onNodeWithText("مخططات التوقيع").performScrollTo().assertIsDisplayed()
        assertEquals(0, compose.onAllNodesWithText("المظهر").fetchSemanticsNodes().size)
    }

    @Test
    fun the_backup_card_is_reachable_from_the_page() {
        compose.setContent {
            HaqinTheme { ProvideAppLanguage("ar") { SettingsScreen(viewModel, onBack = {}) } }
        }
        compose.waitForIdle()
        compose.onNodeWithText("النسخ الاحتياطي للإعدادات").performScrollTo().assertIsDisplayed()
        compose.onNodeWithText("تصدير JSON").performScrollTo().assertIsDisplayed()
    }

    @Test
    fun the_filter_matches_arabic_and_english_keywords() {
        val catalogue = listOf(
            "theme" to listOf("المظهر", "theme"),
            "signing" to listOf("التوقيع", "sign"),
        )
        assertEquals(listOf("theme", "signing"), matchingSettingsBlocks(" ", catalogue))
        assertEquals(listOf("signing"), matchingSettingsBlocks("توقيع", catalogue))
        assertEquals(listOf("signing"), matchingSettingsBlocks("SIGN", catalogue))
        assertEquals(emptyList<String>(), matchingSettingsBlocks("nope", catalogue))
    }
}
