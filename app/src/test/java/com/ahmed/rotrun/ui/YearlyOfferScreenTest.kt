package com.ahmed.rotrun.ui

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import com.ahmed.rotrun.logic.CatalogStatus
import com.ahmed.rotrun.logic.OfferQuotes
import com.ahmed.rotrun.logic.PlanQuote
import com.ahmed.rotrun.logic.PlayCatalog
import com.ahmed.rotrun.logic.Products
import com.github.takahirom.roborazzi.captureRoboImage
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], qualifiers = "w393dp-h852dp-xxhdpi", application = android.app.Application::class)
class YearlyOfferScreenTest {
    @get:Rule val compose = createComposeRule()

    @After
    fun resetCatalog() {
        PlayCatalog.plans.value = emptyMap()
        PlayCatalog.status.value = CatalogStatus.Loading
    }

    @Test
    fun screenTwoShowsTheYearly70IntroAndNeverTheLifetimePrice() {
        val lifetime = OfferQuotes.lifetimeQuote("buy", "A$299.00", 299_000_000L, "life")!!
        val yearly70 = PlanQuote(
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
        )
        PlayCatalog.plans.value = mapOf(
            Products.LIFETIME to lifetime,
            Products.YEARLY70 to yearly70,
        )
        PlayCatalog.status.value = CatalogStatus.Ready
        var redeemed = 0
        compose.setContent {
            CompositionLocalProvider(LocalRotTime provides 0L) {
                RotRunTheme {
                    OneTimeOffer(
                        onRedeem = { redeemed += 1 },
                        onOther = {},
                        showClose = true,
                        onClose = {},
                    )
                }
            }
        }
        compose.onAllNodesWithText("A$69.99").fetchSemanticsNodes().let { assertTrue(it.isNotEmpty()) }
        compose.onNodeWithText("A$299.00").assertDoesNotExist()
        compose.onNodeWithText("Lifetime").assertDoesNotExist()
        compose.onNodeWithText("A$249.99").assertIsDisplayed()
        assertStacked("A one-time yearly offer", "This offer shows once. Prices come from Google Play.")
        assertStacked("This offer shows once. Prices come from Google Play.", "A$249.99")
        assertStacked("A$249.99", "A$69.99")
        compose.onRoot().captureRoboImage("build/snapshots/yearly-offer-screen2.png")
        compose.onNodeWithText("Redeem", substring = true).performClick()
        assertEquals(1, redeemed)
    }

    @Test
    fun screenTwoDoesNotShowLifetimeWhenYearly70IsMissingOrLoading() {
        val lifetime = OfferQuotes.lifetimeQuote("buy", "A$299.00", 299_000_000L, "life")!!
        PlayCatalog.plans.value = mapOf(Products.LIFETIME to lifetime)
        PlayCatalog.status.value = CatalogStatus.Loading
        compose.setContent {
            CompositionLocalProvider(LocalRotTime provides 0L) {
                RotRunTheme {
                    OneTimeOffer(
                        onRedeem = { error("Screen 2 must not launch a purchase without yearly70") },
                        onOther = {},
                        showClose = true,
                        onClose = {},
                    )
                }
            }
        }
        compose.onNodeWithText("Loading price…").assertIsDisplayed()
        compose.onNodeWithText("A$299.00").assertDoesNotExist()
        compose.onNodeWithText("Lifetime").assertDoesNotExist()
        assertStacked("A one-time yearly offer", "This offer shows once. Prices come from Google Play.")
        assertStacked("This offer shows once. Prices come from Google Play.", "Loading price…")
        compose.onRoot().captureRoboImage("build/snapshots/yearly-offer-screen2-loading.png")
        compose.onNodeWithText("Redeem offer").performClick()
        PlayCatalog.status.value = CatalogStatus.Unavailable
        compose.waitForIdle()
        compose.onNodeWithText("Offer price unavailable").assertDoesNotExist()
        compose.onNodeWithText("Loading price…").assertIsDisplayed()
        compose.onNodeWithText("A$299.00").assertDoesNotExist()
        compose.onNodeWithText("Lifetime").assertDoesNotExist()
    }

    private fun assertStacked(above: String, below: String) {
        val top = compose.onAllNodesWithText(above).fetchSemanticsNodes().first().boundsInRoot
        val bottom = compose.onAllNodesWithText(below).fetchSemanticsNodes().first().boundsInRoot
        assertTrue("$below overlaps $above", bottom.top + 0.5f >= top.bottom)
    }
}
