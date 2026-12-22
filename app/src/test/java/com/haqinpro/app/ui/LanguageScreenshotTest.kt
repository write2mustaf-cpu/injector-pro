package com.haqinpro.app.ui

import android.app.Application
import android.graphics.Bitmap
import android.graphics.Canvas
import android.os.Looper
import androidx.activity.ComponentActivity
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.test.core.app.ApplicationProvider
import com.haqinpro.app.data.ProjectEntity
import com.haqinpro.app.data.SettingsRepository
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
import java.io.File
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/**
 * Renders the primary screens in every shipped language at a small and a large width.
 *
 * The images are the visual record of the language work: they show the direction flip, the 2×2
 * language grid, and that no label is clipped on a 360dp phone.
 */
@HiltAndroidTest
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(application = HiltTestApplication::class, sdk = [33], qualifiers = "w360dp-h780dp-xxhdpi")
class LanguageScreenshotTest {

    @get:Rule(order = 0)
    val hilt = HiltAndroidRule(this)

    @get:Rule(order = 1)
    val compose = createAndroidComposeRule<ComponentActivity>()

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

    private fun project(): ProjectEntity = ProjectEntity(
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
    )

    private fun capture(name: String) {
        compose.mainClock.autoAdvance = false
        compose.mainClock.advanceTimeBy(900)
        shadowOf(Looper.getMainLooper()).idle()
        val view = compose.activity.window.decorView
        val bitmap = Bitmap.createBitmap(view.width, view.height, Bitmap.Config.ARGB_8888)
        view.draw(Canvas(bitmap))
        val dir = File("../docs/screenshots").apply { mkdirs() }
        File(dir, "$name.png").outputStream().use { out ->
            bitmap.compress(Bitmap.CompressFormat.PNG, 100, out)
        }
    }

    @Test
    fun home_in_every_language() {
        var language by mutableStateOf(AppLanguage.ARABIC.tag)
        compose.setContent {
            HaqinTheme {
                ProvideAppLanguage(language) {
                    HomeScreen(
                        projects = listOf(project()),
                        onStart = {},
                        onProjects = {},
                        onOpenProject = {},
                        onUltimate = {},
                    )
                }
            }
        }
        for (target in AppLanguage.entries) {
            language = target.tag
            compose.waitForIdle()
            capture("lang-${target.tag}-home-360dp")
        }
    }

    @Test
    fun consent_in_every_language() {
        var language by mutableStateOf(AppLanguage.ARABIC.tag)
        compose.setContent {
            HaqinTheme { ProvideAppLanguage(language) { ConsentScreen(onAccept = {}) } }
        }
        for (target in AppLanguage.entries) {
            language = target.tag
            compose.waitForIdle()
            capture("lang-${target.tag}-consent-360dp")
        }
    }

    @Test
    fun studio_in_every_language() {
        hilt.inject()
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
        var language by mutableStateOf(AppLanguage.ARABIC.tag)
        compose.setContent {
            HaqinTheme {
                ProvideAppLanguage(language) {
                    StudioScreen("missing", viewModel, onBack = {}, onBuild = {})
                }
            }
        }
        val context = ApplicationProvider.getApplicationContext<Application>()
        for (target in AppLanguage.entries) {
            AppLocales.persist(context, target.tag)
            viewModel.update {
                com.haqinpro.app.data.DefaultSpec.create(
                    AppLocales.localizedContext(context, target.tag),
                )
            }
            language = target.tag
            compose.waitForIdle()
            capture("lang-${target.tag}-studio-360dp")
        }
    }

    @Test
    fun settings_in_every_language() {
        hilt.inject()
        val deps = dagger.hilt.android.EntryPointAccessors.fromApplication(
            ApplicationProvider.getApplicationContext<Application>(),
            Deps::class.java,
        )
        val viewModel = SettingsViewModel(
            deps.settings(),
            deps.keyStoreManager(),
            deps.silentInstaller(),
            ApplicationProvider.getApplicationContext(),
        )
        var language by mutableStateOf(AppLanguage.ARABIC.tag)
        compose.setContent {
            HaqinTheme {
                ProvideAppLanguage(language) { SettingsScreen(viewModel, onBack = {}) }
            }
        }
        for (target in AppLanguage.entries) {
            language = target.tag
            compose.waitForIdle()
            capture("lang-${target.tag}-settings-360dp")
        }
    }
}
