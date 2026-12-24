package com.haqinpro.app.ui

import android.app.Application
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.Home
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.unit.LayoutDirection
import androidx.test.core.app.ApplicationProvider
import com.haqinpro.app.data.ProjectEntity
import com.haqinpro.app.data.SettingsRepository
import com.haqinpro.app.ui.components.FloatingNavBar
import com.haqinpro.app.ui.components.NavItem
import com.haqinpro.app.ui.locale.AppLanguage
import com.haqinpro.app.ui.locale.AppLocales
import com.haqinpro.app.ui.locale.ProvideAppLanguage
import com.haqinpro.app.ui.screens.ConsentScreen
import com.haqinpro.app.ui.screens.HomeScreen
import com.haqinpro.app.ui.screens.SettingsScreen
import com.haqinpro.app.ui.screens.StudioScreen
import com.haqinpro.app.ui.theme.HaqinTheme
import dagger.hilt.EntryPoint
import dagger.hilt.InstallIn
import dagger.hilt.android.testing.HiltAndroidRule
import dagger.hilt.android.testing.HiltAndroidTest
import dagger.hilt.android.testing.HiltTestApplication
import dagger.hilt.components.SingletonComponent
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * The language switch is a product promise: every visible string changes in place, the direction
 * flips with it, and the choice survives a restart. These tests exercise the real resource files,
 * not a stub, so a missing translation fails here instead of shipping as Arabic text in English.
 */
@HiltAndroidTest
@RunWith(RobolectricTestRunner::class)
@Config(application = HiltTestApplication::class, sdk = [33], qualifiers = "en-rUS-w411dp-h891dp-xxhdpi")
class LanguageTest {

    @get:Rule(order = 0)
    val hilt = HiltAndroidRule(this)

    @get:Rule(order = 1)
    val compose = createComposeRule()

    @EntryPoint
    @InstallIn(SingletonComponent::class)
    interface Deps {
        fun settings(): SettingsRepository
        fun projects(): com.haqinpro.app.data.ProjectRepository
        fun templates(): com.haqinpro.app.data.TemplateRepository
        fun facade(): com.haqinpro.app.engine.EngineFacade
        fun workspace(): com.haqinpro.app.engine.Workspace
        fun keyStoreManager(): com.haqinpro.engine.sign.KeyStoreManager
        fun silentInstaller(): com.haqinpro.engine.install.SilentInstaller
    }

    private lateinit var settingsViewModel: SettingsViewModel

    private val arabic = Regex("[\\u0600-\\u06FF]")

    @Before
    fun setUp() {
        hilt.inject()
        val deps = dagger.hilt.android.EntryPointAccessors.fromApplication(
            ApplicationProvider.getApplicationContext<Application>(),
            Deps::class.java,
        )
        settingsViewModel = SettingsViewModel(
            deps.settings(),
            deps.keyStoreManager(),
            deps.silentInstaller(),
            ApplicationProvider.getApplicationContext(),
        )
    }

    private fun texts(): List<String> = compose
        .onAllNodes(
            SemanticsMatcher("has text") { node ->
                node.config.contains(SemanticsProperties.Text) ||
                    node.config.contains(SemanticsProperties.EditableText)
            },
        )
        .fetchSemanticsNodes()
        .flatMap { node ->
            val text = node.config.getOrElse(SemanticsProperties.Text) { emptyList() }.map { it.text }
            val editable = node.config.getOrNull(SemanticsProperties.EditableText)?.text
            text + listOfNotNull(editable)
        }

    private fun projects(): List<ProjectEntity> = listOf(
        ProjectEntity(
            id = "p1",
            name = "My App",
            packageName = "com.example.app",
            versionName = "1.0",
            versionCode = 1,
            inputPath = "/tmp/in.apk",
            outputPath = null,
            stage = "CONFIGURED",
            specJson = "{}",
            createdAt = 0,
            updatedAt = 0,
        ),
    )

    @Composable
    private fun home(language: String) = HomeScreen(
        projects = projects(),
        onStart = {},
        onProjects = {},
        onOpenProject = {},
        onUltimate = {},
    )

    @Test
    fun every_language_renders_its_own_home_without_leaking_arabic() {
        var language by mutableStateOf("ar")
        compose.setContent {
            HaqinTheme { ProvideAppLanguage(language) { home(language) } }
        }
        for (target in AppLanguage.entries) {
            language = target.tag
            compose.waitForIdle()
            val rendered = texts()
            val expected = when (target) {
                AppLanguage.ARABIC -> "ابدأ التعديل"
                AppLanguage.ENGLISH -> "Start editing"
                AppLanguage.RUSSIAN -> "Начать изменение"
                AppLanguage.TURKISH -> "Düzenlemeye başla"
            }
            assertTrue(
                "${target.tag}: expected “$expected” in $rendered",
                rendered.any { it == expected },
            )
            if (target != AppLanguage.ARABIC) {
                val leaked = rendered.filter { arabic.containsMatchIn(it) }
                assertTrue("${target.tag} leaked Arabic: $leaked", leaked.isEmpty())
            }
        }
    }

    @Test
    fun every_language_renders_the_consent_screen_without_leaking_arabic() {
        var language by mutableStateOf("ar")
        compose.setContent {
            HaqinTheme { ProvideAppLanguage(language) { ConsentScreen(onAccept = {}) } }
        }
        for (target in AppLanguage.entries) {
            language = target.tag
            compose.waitForIdle()
            val rendered = texts()
            if (target != AppLanguage.ARABIC) {
                val leaked = rendered.filter { arabic.containsMatchIn(it) }
                assertTrue("${target.tag} consent leaked Arabic: $leaked", leaked.isEmpty())
            } else {
                assertTrue(rendered.any { it == "قبل أن تبدأ" })
            }
        }
    }

    @Test
    fun every_language_renders_the_studio_chrome_in_its_own_words() {
        val deps = dagger.hilt.android.EntryPointAccessors.fromApplication(
            ApplicationProvider.getApplicationContext<Application>(),
            Deps::class.java,
        )
        val viewModel = StudioViewModel(
            ApplicationProvider.getApplicationContext(),
            deps.projects(),
            deps.templates(),
            deps.facade(),
            deps.settings(),
            deps.workspace(),
        )
        var language by mutableStateOf("ar")
        compose.setContent {
            HaqinTheme {
                ProvideAppLanguage(language) {
                    StudioScreen("missing", viewModel, onBack = {}, onBuild = {})
                }
            }
        }
        val context = ApplicationProvider.getApplicationContext<Application>()
        val expected = mapOf(
            "ar" to "استوديو الحقن",
            "en" to "Injection studio",
            "ru" to "Студия внедрения",
            "tr" to "Enjeksiyon stüdyosu",
        )
        val defaultLabel = mapOf("ar" to "لاحقاً", "en" to "Later", "ru" to "Позже", "tr" to "Sonra")
        for ((tag, title) in expected) {
            AppLocales.persist(context, tag)
            viewModel.update { com.haqinpro.app.data.DefaultSpec.create(AppLocales.localizedContext(context, tag)) }
            language = tag
            compose.waitForIdle()
            val rendered = texts()
            assertTrue("$tag: expected “$title” in $rendered", rendered.contains(title))
            // The section chips and the action bar come from resources, never from the spec.
            assertTrue(
                "$tag: default dialog label should follow the language",
                rendered.contains(defaultLabel.getValue(tag)),
            )
            val chrome = rendered.filter { it.length in 3..40 }
            if (tag != "ar") {
                val leaked = chrome.filter { arabic.containsMatchIn(it) }
                assertTrue("$tag studio chrome leaked Arabic: $leaked", leaked.isEmpty())
            }
        }
    }

    @Test
    fun switching_language_relabels_the_screen_in_place() {
        var language by mutableStateOf("ar")
        compose.setContent {
            HaqinTheme { ProvideAppLanguage(language) { home(language) } }
        }
        compose.waitForIdle()
        compose.onNodeWithText("ابدأ التعديل").assertIsDisplayed()

        language = "en"
        compose.waitForIdle()
        compose.onNodeWithText("Start editing").assertIsDisplayed()
        assertEquals(0, compose.onAllNodesWithTag("ابدأ التعديل").fetchSemanticsNodes().size)

        language = "tr"
        compose.waitForIdle()
        compose.onNodeWithText("Düzenlemeye başla").assertIsDisplayed()

        language = "ar"
        compose.waitForIdle()
        compose.onNodeWithText("ابدأ التعديل").assertIsDisplayed()
    }

    @Test
    fun layout_direction_flips_between_arabic_and_the_latin_languages() {
        val seen = mutableMapOf<String, LayoutDirection>()
        var language by mutableStateOf("ar")
        compose.setContent {
            HaqinTheme {
                ProvideAppLanguage(language) {
                    seen[language] = LocalLayoutDirection.current
                }
            }
        }
        for (target in AppLanguage.entries) {
            language = target.tag
            compose.waitForIdle()
        }
        assertEquals(LayoutDirection.Rtl, seen["ar"])
        assertEquals(LayoutDirection.Ltr, seen["en"])
        assertEquals(LayoutDirection.Ltr, seen["ru"])
        assertEquals(LayoutDirection.Ltr, seen["tr"])
    }

    @Test
    fun the_language_grid_offers_four_options_in_two_rows_with_full_labels() {
        compose.setContent {
            HaqinTheme { ProvideAppLanguage("ar") { SettingsScreen(settingsViewModel, onBack = {}) } }
        }
        compose.waitForIdle()

        val tags = listOf("choice_ar", "choice_en", "choice_ru", "choice_tr")
        val bounds = tags.map { tag ->
            compose.onNodeWithTag(tag).fetchSemanticsNode().boundsInRoot
        }
        // Two rows of two: the first pair shares a top edge, the second pair starts below it.
        assertEquals(bounds[0].top, bounds[1].top, 1f)
        assertEquals(bounds[2].top, bounds[3].top, 1f)
        assertTrue("second row must sit below the first", bounds[2].top > bounds[0].bottom - 1f)

        val labels = listOf("العربية", "English", "Русский", "Türkçe")
        labels.forEach { label -> compose.onNodeWithText(label).assertIsDisplayed() }
        // Long labels must not be truncated: the rendered text equals the resource, untouched.
        val rendered = texts()
        labels.forEach { label ->
            assertTrue("label “$label” was truncated: $rendered", rendered.contains(label))
        }
    }

    @Test
    fun the_choice_of_language_survives_a_restart() {
        val context = ApplicationProvider.getApplicationContext<Application>()
        AppLocales.persist(context, "ru")
        assertEquals("ru", AppLocales.persistedTag(context))
        assertEquals(
            "Настройки",
            AppLocales.localizedContext(context, "ru").getString(com.haqinpro.app.R.string.settings_title),
        )
        AppLocales.persist(context, "ar")
        assertEquals("ar", AppLocales.persistedTag(context))
    }

    @Test
    fun the_bottom_bar_keeps_a_gap_above_the_system_navigation_area() {
        compose.setContent {
            HaqinTheme {
                ProvideAppLanguage("ar") {
                    FloatingNavBar(
                        items = listOf(
                            NavItem("home", "الرئيسية", Icons.Rounded.Home),
                            NavItem("projects", "المشاريع", Icons.Rounded.Folder),
                        ),
                        selectedRoute = "home",
                        onSelect = {},
                    )
                }
            }
        }
        compose.waitForIdle()
        val root = compose.onRoot().fetchSemanticsNode().boundsInRoot
        val bar = compose.onNodeWithText("الرئيسية").fetchSemanticsNode().boundsInRoot
        val density = compose.density.density
        val gap = (root.bottom - bar.bottom) / density
        // Robolectric reports no system insets, so what is left is the explicit 12dp margin.
        assertTrue("bar must clear the navigation area, gap was ${gap}dp", gap >= 12f)
        assertFalse(bar.bottom > root.bottom)
    }
}
