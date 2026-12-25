package com.haqinpro.app.ui

import android.app.Application
import android.graphics.Bitmap
import android.graphics.Canvas
import android.os.Looper
import androidx.activity.ComponentActivity
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.test.core.app.ApplicationProvider
import com.haqinpro.app.data.ProjectEntity
import com.haqinpro.app.data.ProjectRepository
import com.haqinpro.app.data.SettingsRepository
import com.haqinpro.app.data.AppCatalog
import com.haqinpro.app.data.TemplateRepository
import com.haqinpro.app.engine.EngineFacade
import com.haqinpro.app.engine.Workspace
import com.haqinpro.app.ui.components.DialogPreview
import com.haqinpro.app.ui.screens.ConsentScreen
import com.haqinpro.app.ui.screens.HelpScreen
import com.haqinpro.app.ui.screens.HomeScreen
import com.haqinpro.app.ui.screens.PickerScreen
import com.haqinpro.app.ui.screens.ProjectsScreen
import com.haqinpro.app.ui.screens.SettingsScreen
import com.haqinpro.app.ui.screens.StudioScreen
import com.haqinpro.app.ui.theme.HaqinTheme
import com.haqinpro.core.model.ButtonAction
import com.haqinpro.core.model.ButtonStyle
import com.haqinpro.core.model.DialogButtonSpec
import com.haqinpro.core.model.DialogSpec
import com.haqinpro.core.model.FabShape
import com.haqinpro.core.model.FabSpec
import com.haqinpro.core.model.InjectionSpec
import com.haqinpro.engine.sign.KeyStoreManager
import dagger.hilt.EntryPoint
import dagger.hilt.InstallIn
import dagger.hilt.android.testing.HiltAndroidRule
import dagger.hilt.android.testing.HiltAndroidTest
import dagger.hilt.android.testing.HiltTestApplication
import dagger.hilt.components.SingletonComponent
import java.io.File
import kotlinx.coroutines.runBlocking
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.GraphicsMode

/**
 * Renders the real screens off-device and writes the PNGs used by the README.
 *
 * The test is also a regression guard: a screen that stops composing fails here.
 */
// Fixed identity and clock: a relative timestamp in the image would change on every run.
private const val SCREENSHOT_PROJECT_ID = "screenshot-project"
private const val SCREENSHOT_NOW = 1_700_000_000_000L
private const val SCREENSHOT_LIST_PROJECT_ID = "screenshot-project-list"

@HiltAndroidTest
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(application = HiltTestApplication::class, sdk = [33], qualifiers = "ar-rSA-w411dp-h891dp-xxhdpi")
class ScreenshotTest {

    @get:Rule(order = 0)
    val hilt = HiltAndroidRule(this)

    @get:Rule(order = 1)
    val compose = createAndroidComposeRule<ComponentActivity>()

    @EntryPoint
    @InstallIn(SingletonComponent::class)
    interface Deps {
        fun projects(): ProjectRepository
        fun templates(): TemplateRepository
        fun facade(): EngineFacade
        fun settings(): SettingsRepository
        fun workspace(): Workspace
        fun catalog(): AppCatalog
        fun keys(): KeyStoreManager
    }

    private lateinit var projectId: String

    @Before
    fun setUp() {
        hilt.inject()
        val deps = entryPoint()
        projectId = runBlocking {
            deps.projects().create(
                id = SCREENSHOT_PROJECT_ID,
                name = "مساعدي",
                packageName = "com.musaidi.app",
                versionName = "1.3.0",
                versionCode = 5,
                inputPath = "/tmp/missing.apk",
                spec = InjectionSpec(),
                now = SCREENSHOT_NOW,
            ).id
        }
    }

    @Test
    fun consent() {
        compose.setContent { HaqinTheme { ConsentScreen(onAccept = {}) } }
        capture("01-consent")
    }

    @Test
    fun home() {
        compose.setContent {
            HaqinTheme {
                HomeScreen(
                    projects = listOf(project("مساعدي", "com.musaidi.app", "1.3.0")),
                    onStart = {},
                    onProjects = {},
                    onOpenProject = {},

                    onUltimate = {},
                )
            }
        }
        capture("02-home")
    }

    @Test
    fun injection_preview() {
        val spec = InjectionSpec(
            dialog = DialogSpec(
                title = "أهلاً بك في مساعدي",
                message = "تم تحديث التطبيق. اضغط متابعة للاستفادة من الميزات الجديدة.",
                iconEmoji = "★",
                showDontShowAgain = true,
                buttons = listOf(
                    DialogButtonSpec("متابعة", ButtonAction.DISMISS, "", ButtonStyle.PRIMARY),
                    DialogButtonSpec("قناة الدعم", ButtonAction.URL, "https://t.me/", ButtonStyle.SECONDARY),
                ),
            ),
            fab = FabSpec(enabled = true, shape = FabShape.ROUNDED, iconEmoji = "؟"),
        )
        compose.setContent { HaqinTheme { DialogPreview(spec) } }
        capture("03-dialog-preview")
    }

    @Test
    fun studio() {
        val deps = entryPoint()
        val viewModel = StudioViewModel(
            ApplicationProvider.getApplicationContext(),
            deps.projects(),
            deps.templates(),
            deps.facade(),
            deps.settings(),
            deps.workspace(),
        )
        compose.setContent {
            HaqinTheme { StudioScreen(projectId, viewModel, onBack = {}, onBuild = {}) }
        }
        capture("04-studio")
    }

    @Test
    fun settings() {
        val deps = entryPoint()
        val context = ApplicationProvider.getApplicationContext<android.content.Context>()
        val viewModel = SettingsViewModel(
            deps.settings(),
            deps.keys(),
            com.haqinpro.engine.install.SilentInstaller(context),
            context,
        )
        compose.setContent { HaqinTheme { SettingsScreen(viewModel, onBack = {}) } }
        capture("05-settings")
    }

    @Test
    fun projects() {
        val deps = entryPoint()
        runBlocking {
            deps.projects().create(
                id = SCREENSHOT_LIST_PROJECT_ID,
                name = "مساعدي 1.3.0",
                packageName = "com.musaidi.app",
                versionName = "1.3.0",
                versionCode = 5,
                inputPath = "/tmp/a.apk",
                spec = InjectionSpec(),
                now = SCREENSHOT_NOW,
            )
        }
        val viewModel = ProjectsViewModel(
            ApplicationProvider.getApplicationContext(),
            deps.projects(),
            deps.workspace(),
        )
        compose.setContent {
            HaqinTheme { ProjectsScreen(viewModel, onOpen = {}, onNewProject = {}) }
        }
        capture("06-projects")
    }

    @Test
    fun help() {
        val deps = entryPoint()
        compose.setContent { HaqinTheme { HelpScreen(deps.facade(), onBack = {}) } }
        capture("07-help")
    }

    @Test
    fun picker() {
        val deps = entryPoint()
        val viewModel = PickerViewModel(
            ApplicationProvider.getApplicationContext(),
            deps.catalog(),
            deps.projects(),
            deps.facade(),
            deps.workspace(),
        )
        compose.setContent {
            HaqinTheme { PickerScreen(viewModel, onBack = {}, onReady = {}) }
        }
        capture("08-picker")
    }

    private fun entryPoint(): Deps = dagger.hilt.android.EntryPointAccessors.fromApplication(
        ApplicationProvider.getApplicationContext<Application>(),
        Deps::class.java,
    )

    private fun project(name: String, pkg: String, version: String) = ProjectEntity(
        id = name,
        name = name,
        packageName = pkg,
        versionName = version,
        versionCode = 5,
        inputPath = "/tmp/in.apk",
        outputPath = null,
        stage = "VERIFIED",
        specJson = "{}",
        createdAt = 0,
        updatedAt = 1_700_000_000_000,
    )

    private fun capture(name: String) {
        // The landing page keeps a shimmer running, so the clock is advanced by hand instead of
        // waiting for an idle state that never arrives, then the window is rasterised directly.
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
}
