package com.ahmed.rotrun.ui

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.test.core.app.ApplicationProvider
import com.ahmed.rotrun.data.RotRunRepository
import com.ahmed.rotrun.data.freshState
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], qualifiers = "w393dp-h852dp-xxhdpi", application = android.app.Application::class)
class RotProfileIconsUiTest {
    @get:Rule val compose = createComposeRule()

    @Before
    fun keys() {
        FakeAndroidKeyStore.install()
    }

    @Test
    fun talkToRotMatchesTheIosChatChrome() {
        val repo = RotRunRepository(ApplicationProvider.getApplicationContext())
        compose.setContent {
            CompositionLocalProvider(LocalRotTime provides 0L) {
                RotRunTheme { TalkSheet(repo) {} }
            }
        }
        compose.onNodeWithText("Sign in to chat").assertIsDisplayed()
        compose.onNodeWithText("Routines").assertIsDisplayed()
        compose.onNodeWithContentDescription("Close").assertIsDisplayed()
        compose.onAllNodesWithContentDescription("Brain").fetchSemanticsNodes().let { nodes ->
            org.junit.Assert.assertTrue(nodes.isNotEmpty())
        }
    }

    @Test
    fun signedInTalkShowsIosGreetingAndSuggestions() {
        val context = ApplicationProvider.getApplicationContext<android.content.Context>()
        context.getSharedPreferences("rotrun", android.content.Context.MODE_PRIVATE).edit().remove("chat.turns").apply()
        val repo = RotRunRepository(context)
        repo.backend.prepareChatPreview()
        compose.setContent {
            CompositionLocalProvider(LocalRotTime provides 0L) {
                RotRunTheme { TalkSheet(repo) {} }
            }
        }
        compose.onNodeWithText("Ask Rot anything").assertIsDisplayed()
        compose.onNodeWithText("How's my brain today?").assertIsDisplayed()
        compose.onNodeWithText("What should I do instead?").assertIsDisplayed()
        compose.onNodeWithText("Help me put the phone down").assertIsDisplayed()
        compose.onNodeWithText("Hey, how are you? How can I help you?").assertIsDisplayed()
        compose.onNodeWithText("Your brain").assertIsDisplayed()
        compose.onNodeWithText("Message Rot").assertIsDisplayed()
        compose.onNodeWithText("Today's biggest apps:", substring = true).assertDoesNotExist()
        compose.onNodeWithContentDescription("Call Rot").assertIsDisplayed()
    }

    @Test
    fun settingsThemesUseRotSpritesAndAppIconsStayOnTheIconPage() {
        val repo = RotRunRepository(ApplicationProvider.getApplicationContext())
        compose.setContent {
            CompositionLocalProvider(LocalRotTime provides 0L) {
                RotRunTheme {
                    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
                        SettingsScreen(freshState().copy(streak = 3, theme = "Sunrise"), emptyList(), repo)
                    }
                }
            }
        }
        compose.onNodeWithText("Rewards").performClick()
        compose.onNodeWithText("Themes").assertIsDisplayed()
        compose.onNodeWithText("Sunrise").assertIsDisplayed()
        compose.onAllNodesWithContentDescription("Rot").fetchSemanticsNodes().let { nodes ->
            org.junit.Assert.assertTrue(nodes.size >= 3)
        }
        compose.onNodeWithText("Upgrade reminders").assertDoesNotExist()
    }

    @Test
    fun settingsAppIconRowOpensTheIconPickerWithoutCrashing() {
        val repo = RotRunRepository(ApplicationProvider.getApplicationContext())
        compose.setContent {
            CompositionLocalProvider(LocalRotTime provides 0L) {
                RotRunTheme {
                    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
                        SettingsScreen(freshState().copy(streak = 3, theme = "Sunrise"), emptyList(), repo)
                    }
                }
            }
        }
        compose.onNodeWithText("App Icon").performScrollTo()
        compose.onNodeWithText("App Icon").performClick()
        compose.onNodeWithText("Use any unlocked icon on your Home Screen.").assertIsDisplayed()
        compose.onNodeWithText("Default").assertIsDisplayed()
        compose.onNodeWithContentDescription("Default").assertIsDisplayed()
    }

}
