package com.haqinpro.app.ui

import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onRoot
import com.haqinpro.app.data.ProjectEntity
import com.haqinpro.app.ui.components.DialogPreview
import com.haqinpro.app.ui.screens.ConsentScreen
import com.haqinpro.app.ui.screens.HomeScreen
import com.haqinpro.app.ui.theme.HaqinTheme
import com.haqinpro.core.model.ButtonAction
import com.haqinpro.core.model.ButtonStyle
import com.haqinpro.core.model.DialogButtonSpec
import com.haqinpro.core.model.DialogSpec
import com.haqinpro.core.model.FabShape
import com.haqinpro.core.model.FabSpec
import com.haqinpro.core.model.InjectionSpec
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** Renders the main screens with fake data: catches composition crashes, not pixel bugs. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [33])
class ScreenSmokeTest {

    @get:Rule
    val compose = createComposeRule()

    @Test
    fun home_renders_with_projects() {
        compose.setContent {
            HaqinTheme {
                HomeScreen(
                    projects = listOf(sampleProject(), sampleProject().copy(id = "b", name = "تطبيق ثانٍ")),
                    onStart = {},
                    onProjects = {},
                    onOpenProject = {},

                    onUltimate = {},
                )
            }
        }
        compose.onRoot().assertExists()
    }

    @Test
    fun consent_renders() {
        compose.setContent { HaqinTheme { ConsentScreen(onAccept = {}) } }
        compose.onRoot().assertExists()
    }

    @Test
    fun preview_renders_dialog_and_fab() {
        val spec = InjectionSpec(
            dialog = DialogSpec(
                title = "عنوان",
                message = "نص الرسالة",
                iconEmoji = "★",
                showDontShowAgain = true,
                buttons = listOf(
                    DialogButtonSpec("موافق", ButtonAction.DISMISS, "", ButtonStyle.PRIMARY),
                    DialogButtonSpec("رابط", ButtonAction.URL, "https://example.com", ButtonStyle.SECONDARY),
                ),
            ),
            fab = FabSpec(enabled = true, shape = FabShape.ROUNDED, iconEmoji = "؟"),
        )
        compose.setContent { HaqinTheme { DialogPreview(spec) } }
        compose.onRoot().assertExists()
    }

    @Test
    fun preview_renders_fab_only() {
        compose.setContent {
            HaqinTheme { DialogPreview(InjectionSpec(dialog = null, fab = FabSpec(enabled = true))) }
        }
        compose.onRoot().assertExists()
    }

    private fun sampleProject() = ProjectEntity(
        id = "a",
        name = "موسيدي",
        packageName = "com.musaidi.app",
        versionName = "1.3.0",
        versionCode = 5,
        inputPath = "/tmp/in.apk",
        outputPath = null,
        stage = "VERIFIED",
        specJson = "{}",
        createdAt = 0,
        updatedAt = 1_700_000_000_000,
    )
}
