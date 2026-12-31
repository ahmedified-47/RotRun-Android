package com.ahmed.rotrun

import android.Manifest
import android.app.Application
import android.app.NotificationManager
import android.content.Context
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.test.core.app.ApplicationProvider
import com.ahmed.rotrun.data.RotRunGraph
import com.ahmed.rotrun.data.RotRunRepository
import com.ahmed.rotrun.data.freshState
import com.ahmed.rotrun.logic.PaywallGate
import com.ahmed.rotrun.ui.FakeAndroidKeyStore
import com.ahmed.rotrun.ui.LocalRotTime
import com.ahmed.rotrun.ui.RotRunRoot
import com.ahmed.rotrun.ui.RotRunTheme
import com.ahmed.rotrun.ui.SettingsScreen
import com.ahmed.rotrun.watch.UpgradeReminders
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], qualifiers = "w393dp-h852dp-xxhdpi", application = android.app.Application::class)
class UpgradeRemindersTest {
    @get:Rule val compose = createComposeRule()

    private lateinit var context: Context

    @Before
    fun setUp() {
        FakeAndroidKeyStore.install()
        context = ApplicationProvider.getApplicationContext()
        shadowOf(context as Application).grantPermissions(Manifest.permission.POST_NOTIFICATIONS)
        context.getSystemService(NotificationManager::class.java).cancel(UpgradeReminders.NOTIFICATION_ID)
    }

    @Test
    fun freeUserIsScheduledEvenWhenTheOldToggleFlagIsOff() {
        val free = freshState().copy(upgradeReminders = false, premium = false)
        assertTrue(PaywallGate.shows)
        assertTrue(UpgradeReminders.scheduled(free))
        assertTrue(UpgradeReminders.scheduled(premium = false, paywall = true))
    }

    @Test
    fun premiumUserIsNeverScheduled() {
        val premium = freshState().copy(premium = true, lifetime = true, upgradeReminders = true)
        assertTrue(premium.premiumActive())
        assertFalse(UpgradeReminders.scheduled(premium))
        assertFalse(UpgradeReminders.scheduled(premium = true, paywall = true))
    }

    @Test
    fun closedPaywallDoesNotScheduleUpgradeMessages() {
        assertFalse(UpgradeReminders.scheduled(premium = false, paywall = false))
    }

    @Test
    fun freeUserReceivesTheUpgradeMessage() {
        UpgradeReminders.deliver(context, freshState().copy(premium = false, upgradeReminders = false))
        val posted = shadowOf(context.getSystemService(NotificationManager::class.java))
            .getNotification(UpgradeReminders.NOTIFICATION_ID)
        assertNotNull(posted)
        assertEquals(UpgradeReminders.TITLE, posted.extras.getString("android.title"))
        assertEquals(UpgradeReminders.BODY, posted.extras.getString("android.text"))
        assertFalse(UpgradeReminders.BODY.contains("$"))
        assertFalse(UpgradeReminders.BODY.contains("€"))
    }

    @Test
    fun premiumUserDoesNotReceiveTheUpgradeMessage() {
        UpgradeReminders.deliver(context, freshState().copy(premium = true, lifetime = true))
        val posted = shadowOf(context.getSystemService(NotificationManager::class.java))
            .getNotification(UpgradeReminders.NOTIFICATION_ID)
        assertNull(posted)
    }

    @Test
    fun tappingTheUpgradeMessageOpensThePremiumPurchaseScreen() {
        UpgradeReminders.deliver(context, freshState().copy(premium = false))
        val posted = shadowOf(context.getSystemService(NotificationManager::class.java))
            .getNotification(UpgradeReminders.NOTIFICATION_ID)
        assertNotNull(posted)
        val tap = posted.contentIntent
        assertNotNull(tap)
        val launched = shadowOf(tap).savedIntent
        assertTrue(UpgradeReminders.opensPaywall(launched))
        assertEquals(MainActivity::class.java.name, launched.component?.className)

        if (!RotRunGraph.ready()) RotRunGraph.repo = RotRunRepository(context)
        val repo = RotRunGraph.repo
        repo.update { it.copy(onboardingCompleted = true, premium = false, lifetime = false) }
        assertTrue(UpgradeReminders.consumePaywallTap(launched, repo::requestPaywall))
        assertFalse(UpgradeReminders.opensPaywall(launched))
        compose.setContent {
            CompositionLocalProvider(LocalRotTime provides 0L) {
                RotRunTheme { RotRunRoot(repo) }
            }
        }
        compose.onNodeWithText("RotRun Premium").assertIsDisplayed()
        compose.onNodeWithText("Free includes 3 chats with Rot a day. Voice is Premium. Prices come from Google Play.").assertIsDisplayed()
    }

    @Test
    fun settingsHasNoUpgradeRemindersToggle() {
        val repo = RotRunRepository(context)
        compose.setContent {
            CompositionLocalProvider(LocalRotTime provides 0L) {
                RotRunTheme {
                    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
                        SettingsScreen(freshState(), emptyList(), repo)
                    }
                }
            }
        }
        compose.onNodeWithText("Brain Health").assertIsDisplayed()
        compose.onNodeWithText("Upgrade reminders").assertDoesNotExist()
        compose.onNodeWithText("Upgrade Reminders").assertDoesNotExist()
    }
}
