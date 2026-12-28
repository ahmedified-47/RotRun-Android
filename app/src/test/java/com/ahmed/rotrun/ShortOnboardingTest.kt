package com.ahmed.rotrun

import com.ahmed.rotrun.data.freshState
import com.ahmed.rotrun.logic.PaywallGate
import com.ahmed.rotrun.logic.ShortOnboarding
import com.ahmed.rotrun.logic.ShortOnboardingStep
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ShortOnboardingTest {
    @Test
    fun shortFlowAsksForNameAndPhotoThenShowsTheSignupPaywall() {
        assertEquals(7, ShortOnboardingStep.entries.size)
        assertTrue(PaywallGate.shows)
        var state = freshState()
        assertEquals(0, state.onboardingStep)
        assertFalse(state.onboardingCompleted)
        state = ShortOnboarding.advance(state, signedIn = true)
        assertEquals(ShortOnboardingStep.Profile.raw, state.onboardingStep)
        state = ShortOnboarding.advance(state, signedIn = true)
        assertEquals(ShortOnboardingStep.Permissions.raw, state.onboardingStep)
        state = ShortOnboarding.advance(state)
        assertEquals(ShortOnboardingStep.Setup.raw, state.onboardingStep)
        state = ShortOnboarding.advance(state)
        assertEquals(ShortOnboardingStep.Ready.raw, state.onboardingStep)
        state = ShortOnboarding.advance(state)
        assertEquals(ShortOnboardingStep.GetAccess.raw, state.onboardingStep)
        assertFalse(state.onboardingCompleted)
        assertEquals(4, state.goalHours)
        assertEquals("Medium", state.brainHealth)
        assertTrue(state.standardDialogue)
        assertTrue(state.quickCheck)
        assertTrue(state.appLists.any { it.id == "list.brainmelt" })
        assertTrue(state.blockers.any { it.id == "brick" })
    }

    @Test
    fun googleSignInDoesNotSkipTheSignupPaywall() {
        var state = freshState()
        state = ShortOnboarding.advance(state, signedIn = true)
        assertEquals(ShortOnboardingStep.Profile.raw, state.onboardingStep)
        state = ShortOnboarding.advance(state, signedIn = true)
        state = ShortOnboarding.advance(state, signedIn = true)
        state = ShortOnboarding.advance(state, signedIn = true)
        state = ShortOnboarding.advance(state, signedIn = true)
        assertEquals(ShortOnboardingStep.GetAccess.raw, state.onboardingStep)
        assertFalse(state.onboardingCompleted)
        assertFalse(state.premiumActive())
    }

    @Test
    fun closingTheMainPaywallOpensTheYearlyOfferWhenEligible() {
        val paywall = freshState().copy(onboardingStep = ShortOnboardingStep.GetAccess.raw)
        val offer = ShortOnboarding.declineAccess(paywall, openScreenTwo = true)
        assertEquals(ShortOnboardingStep.OneTimeOffer.raw, offer.onboardingStep)
        assertFalse(offer.onboardingCompleted)
        assertTrue(offer.declinedGetAccess)
        assertFalse(offer.yearly70Dismissed)
    }

    @Test
    fun closingTheMainPaywallSkipsTheYearlyOfferWhenIneligible() {
        val paywall = freshState().copy(onboardingStep = ShortOnboardingStep.GetAccess.raw)
        val home = ShortOnboarding.declineAccess(paywall, openScreenTwo = false)
        assertTrue(home.onboardingCompleted)
        assertFalse(home.premiumActive())
        assertTrue(home.declinedGetAccess)
        assertTrue(home.skippedOneTimeOffer)
    }

    @Test
    fun closingTheYearlyOfferEntersHomeAsFree() {
        val offer = freshState().copy(
            onboardingStep = ShortOnboardingStep.OneTimeOffer.raw,
            declinedGetAccess = true,
        )
        val home = ShortOnboarding.leaveOffer(offer)
        assertTrue(home.onboardingCompleted)
        assertFalse(home.premiumActive())
        assertTrue(home.yearly70Dismissed)
        assertTrue(home.skippedOneTimeOffer)
    }

    @Test
    fun premiumSignupSkipsThePaywallWithoutGrantingANewPlan() {
        val ready = freshState().copy(
            onboardingStep = ShortOnboardingStep.Ready.raw,
            premium = true,
            productId = "com.ahmed.rotrun.subscription.yearly",
            premiumUntil = System.currentTimeMillis() + 86_400_000L,
        )
        val finished = ShortOnboarding.advance(ready)
        assertTrue(finished.onboardingCompleted)
        assertTrue(finished.premiumActive())
    }

    @Test
    fun finishedUsersStayFinishedAndOldUnfinishedStepsRestart() {
        val finished = freshState().copy(onboardingCompleted = true, onboardingStep = 37)
        assertTrue(ShortOnboardingStep.migrate(finished).onboardingCompleted)
        assertEquals(37, ShortOnboardingStep.migrate(finished).onboardingStep)
        val unfinished = ShortOnboardingStep.migrate(freshState().copy(onboardingCompleted = false, onboardingStep = 28))
        assertFalse(unfinished.onboardingCompleted)
        assertEquals(0, unfinished.onboardingStep)
        val midShort = ShortOnboardingStep.migrate(freshState().copy(onboardingStep = 2))
        assertEquals(2, midShort.onboardingStep)
        val midPaywall = ShortOnboardingStep.migrate(freshState().copy(onboardingStep = ShortOnboardingStep.GetAccess.raw))
        assertEquals(ShortOnboardingStep.GetAccess.raw, midPaywall.onboardingStep)
        val skipped = ShortOnboarding.advance(freshState(), signedIn = false)
        assertEquals(ShortOnboardingStep.Permissions.raw, skipped.onboardingStep)
    }

    @Test
    fun onboardingFreeLimitOpensThePaywall() {
        assertTrue(ShortOnboarding.freeLimitOpensPaywall())
    }

    @Test
    fun backStaysInsideTheShortFlow() {
        val setup = freshState().copy(onboardingStep = ShortOnboardingStep.Setup.raw)
        assertEquals(ShortOnboardingStep.Permissions.raw, ShortOnboarding.back(setup).onboardingStep)
        val permissions = freshState().copy(onboardingStep = ShortOnboardingStep.Permissions.raw)
        assertEquals(ShortOnboardingStep.Profile.raw, ShortOnboarding.back(permissions).onboardingStep)
        assertEquals(0, ShortOnboarding.back(freshState()).onboardingStep)
        val offer = freshState().copy(onboardingStep = ShortOnboardingStep.OneTimeOffer.raw)
        assertEquals(ShortOnboardingStep.GetAccess.raw, ShortOnboarding.back(offer).onboardingStep)
    }
}
