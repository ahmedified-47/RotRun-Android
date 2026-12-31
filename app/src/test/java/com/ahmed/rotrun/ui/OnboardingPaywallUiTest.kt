package com.ahmed.rotrun.ui

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.test.core.app.ApplicationProvider
import com.ahmed.rotrun.data.RotRunRepository
import com.ahmed.rotrun.logic.CatalogStatus
import com.ahmed.rotrun.logic.PlanQuote
import com.ahmed.rotrun.logic.PlayCatalog
import com.ahmed.rotrun.logic.Products
import com.ahmed.rotrun.logic.ShortOnboardingStep
import com.github.takahirom.roborazzi.captureRoboImage
import org.junit.After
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
@Config(sdk = [35], qualifiers = "w393dp-h852dp-xxhdpi", application = android.app.Application::class)
class OnboardingPaywallUiTest {
    @get:Rule val compose = createComposeRule()

    @Before
    fun keys() {
        FakeAndroidKeyStore.install()
        PlayCatalog.plans.value = mapOf(
            Products.YEARLY70 to PlanQuote(
                id = Products.YEARLY70,
                formattedPrice = "A$69.99",
                priceMicros = 69_990_000L,
                renewalFormatted = "A$249.99",
                renewalMicros = 249_990_000L,
                offerToken = "y70",
                offerId = "first-year-70",
                basePlanId = "yearly",
                regularFormatted = "A$249.99",
                regularMicros = 249_990_000L,
            ),
        )
        PlayCatalog.status.value = CatalogStatus.Ready
    }

    @After
    fun resetCatalog() {
        PlayCatalog.plans.value = emptyMap()
        PlayCatalog.status.value = CatalogStatus.Loading
    }

    @Test
    fun freshSignupShowsAllThreePlansThenTheYearlyOfferThenHomeAsFree() {
        val context = ApplicationProvider.getApplicationContext<android.content.Context>()
        context.getSharedPreferences("rotrun", android.content.Context.MODE_PRIVATE).edit().clear().apply()
        val repo = RotRunRepository(context)
        repo.update {
            it.copy(
                onboardingCompleted = false,
                onboardingStep = ShortOnboardingStep.GetAccess.raw,
                premium = false,
                lifetime = false,
                productId = null,
                premiumUntil = 0L,
                yearly70Dismissed = false,
                skippedOneTimeOffer = false,
            )
        }
        compose.setContent {
            CompositionLocalProvider(LocalRotTime provides 0L) {
                RotRunTheme { RotRunRoot(repo) }
            }
        }
        compose.onNodeWithText("RotRun Premium").assertIsDisplayed()
        compose.onNodeWithText("Yearly").assertIsDisplayed()
        compose.onNodeWithText("Monthly").assertIsDisplayed()
        compose.onNodeWithText("Lifetime").performScrollTo().assertIsDisplayed()
        compose.onRoot().captureRoboImage("build/snapshots/onboarding-paywall-plans.png")
        compose.onNodeWithText("✕").performClick()
        compose.waitForIdle()
        compose.onAllNodesWithText("A one-time yearly offer").fetchSemanticsNodes().let { nodes ->
            assertTrue(nodes.isNotEmpty())
        }
        compose.onNodeWithText("This offer shows once. Prices come from Google Play.").assertIsDisplayed()
        compose.onRoot().captureRoboImage("build/snapshots/onboarding-paywall-yearly70.png")
        compose.onNodeWithText("✕").performClick()
        compose.waitForIdle()
        compose.onNodeWithText("Home").assertIsDisplayed()
        compose.onRoot().captureRoboImage("build/snapshots/onboarding-paywall-home-free.png")
        assertTrue(repo.state.value.onboardingCompleted)
        assertFalse(repo.state.value.premiumActive())
        compose.onNodeWithText("RotRun Premium").assertDoesNotExist()
    }
}
