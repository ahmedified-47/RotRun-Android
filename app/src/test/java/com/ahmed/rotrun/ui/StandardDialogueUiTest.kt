package com.ahmed.rotrun.ui

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], qualifiers = "w393dp-h852dp-xxhdpi", application = android.app.Application::class)
class StandardDialogueUiTest {
    @get:Rule val compose = createComposeRule()

    @Test
    fun standardDialogueShowsTheChatAndNotTheQuickCheckPrompt() {
        compose.setContent {
            RotRunTheme {
                StandardDialogueFlow(appName = "Instagram", friend = null, onDismiss = {}, onUnlock = {})
            }
        }
        compose.onNodeWithText("Your Brain").assertIsDisplayed()
        compose.waitUntil(timeoutMillis = 4_000) {
            compose.onAllNodes(androidx.compose.ui.test.hasText("Tap to reply ↓")).fetchSemanticsNodes().isNotEmpty()
        }
        compose.onNodeWithText("Tap to reply ↓").assertIsDisplayed()
        compose.onNodeWithText("Do you really need to use this right now?").assertDoesNotExist()
    }
}
