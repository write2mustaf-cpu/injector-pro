package com.haqinpro.app

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.hasScrollToNodeAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToNode
import dagger.hilt.android.testing.HiltAndroidRule
import dagger.hilt.android.testing.HiltAndroidTest
import dagger.hilt.android.testing.HiltTestApplication
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** Boots the real activity, accepts the consent gate and checks the home screen is alive. */
@HiltAndroidTest
@RunWith(RobolectricTestRunner::class)
@Config(application = HiltTestApplication::class, sdk = [33])
class AppLaunchTest {

    @get:Rule(order = 0)
    val hilt = HiltAndroidRule(this)

    @get:Rule(order = 1)
    val compose = createAndroidComposeRule<MainActivity>()

    @Test
    fun consent_gate_then_home_screen() {
        compose.waitForIdle()
        compose.onNodeWithText("قبل أن تبدأ").assertIsDisplayed()

        compose.onNodeWithText("أفهم وأوافق على الاستخدام المسؤول").performScrollTo().performClick()
        compose.waitForIdle()
        compose.onNodeWithText("ابدأ الآن").performScrollTo().performClick()
        compose.waitForIdle()

        compose.waitUntil(timeoutMillis = 10_000) {
            compose.onAllNodesWithText("ابدأ التعديل").fetchSemanticsNodes().isNotEmpty()
        }
        // The hero button sits under the headline; scroll the landing page to it.
        compose.onNode(hasScrollToNodeAction()).performScrollToNode(hasText("ابدأ التعديل"))
        compose.waitForIdle()
        compose.onNodeWithText("ابدأ التعديل").assertIsDisplayed()
    }
}
