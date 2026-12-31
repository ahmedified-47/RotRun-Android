package com.ahmed.rotrun.ui

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.test.core.app.ApplicationProvider
import com.ahmed.rotrun.data.RotRunRepository
import com.github.takahirom.roborazzi.captureRoboImage
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], qualifiers = "w393dp-h852dp-night-xxhdpi", application = android.app.Application::class)
class TalkVoiceCallUiTest {
    @get:Rule val compose = createComposeRule()

    @Before
    fun keys() {
        FakeAndroidKeyStore.install()
    }

    @Test
    fun signedInChatHasNoEndCallUntilACallStarts() {
        val context = ApplicationProvider.getApplicationContext<android.content.Context>()
        context.getSharedPreferences("rotrun", android.content.Context.MODE_PRIVATE).edit().remove("chat.turns").apply()
        val repo = RotRunRepository(context)
        repo.backend.prepareChatPreview()
        compose.setContent {
            CompositionLocalProvider(LocalRotTime provides 0L) {
                RotRunTheme { TalkSheet(repo) {} }
            }
        }
        compose.onNodeWithContentDescription("Call Rot").assertIsDisplayed()
        compose.onNodeWithContentDescription("End call").assertDoesNotExist()
    }

    @Test
    fun activeCallShowsARedHangUpThatEndsTheVoiceSession() {
        val context = ApplicationProvider.getApplicationContext<android.content.Context>()
        context.getSharedPreferences("rotrun", android.content.Context.MODE_PRIVATE).edit().remove("chat.turns").apply()
        val repo = RotRunRepository(context)
        repo.backend.prepareVoicePreview("Talking")
        compose.setContent {
            CompositionLocalProvider(LocalRotTime provides 0L) {
                RotRunTheme { TalkSheet(repo) {} }
            }
        }
        compose.onNodeWithContentDescription("End call").assertIsDisplayed()
        compose.onNodeWithContentDescription("Call Rot").assertDoesNotExist()
        compose.onAllNodesWithText("Talking").fetchSemanticsNodes().let { nodes ->
            assertTrue(nodes.isNotEmpty())
        }
        compose.onNodeWithText("Routines").assertIsDisplayed()
        compose.onRoot().captureRoboImage("build/snapshots/talk-voice-call.png")
        compose.onNodeWithContentDescription("End call").performClick()
        compose.waitForIdle()
        compose.onNodeWithContentDescription("End call").assertDoesNotExist()
        compose.onNodeWithContentDescription("Call Rot").assertIsDisplayed()
        compose.onNodeWithText("Message Rot").assertIsDisplayed()
        assertFalse(repo.backend.voiceActive.value)
    }
}
