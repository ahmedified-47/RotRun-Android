package com.ahmed.rotrun

import com.ahmed.rotrun.logic.LaunchPaywall
import com.ahmed.rotrun.logic.LaunchPaywallDecision
import org.junit.Assert.assertEquals
import org.junit.Test

class LaunchPaywallTest {
    @Test
    fun freeSignedInUserSeesThePaywallOnColdLaunchAfterEntitlementsSettle() {
        assertEquals(
            LaunchPaywallDecision.Show,
            LaunchPaywall.decide(
                paywallShows = true,
                signedIn = true,
                onboardingCompleted = true,
                coldLaunchPending = true,
                cachedPremium = false,
                entitlementsResolved = true,
                premiumNow = false,
            ),
        )
    }

    @Test
    fun freeCacheWaitsUntilEntitlementsResolve() {
        assertEquals(
            LaunchPaywallDecision.Wait,
            LaunchPaywall.decide(
                paywallShows = true,
                signedIn = true,
                onboardingCompleted = true,
                coldLaunchPending = true,
                cachedPremium = false,
                entitlementsResolved = false,
                premiumNow = false,
            ),
        )
    }

    @Test
    fun cachedProNeverFlashesThePaywall() {
        assertEquals(
            LaunchPaywallDecision.Skip,
            LaunchPaywall.decide(
                paywallShows = true,
                signedIn = true,
                onboardingCompleted = true,
                coldLaunchPending = true,
                cachedPremium = true,
                entitlementsResolved = false,
                premiumNow = true,
            ),
        )
    }

    @Test
    fun resolvedProSkipsThePaywall() {
        assertEquals(
            LaunchPaywallDecision.Skip,
            LaunchPaywall.decide(
                paywallShows = true,
                signedIn = true,
                onboardingCompleted = true,
                coldLaunchPending = true,
                cachedPremium = false,
                entitlementsResolved = true,
                premiumNow = true,
            ),
        )
    }

    @Test
    fun laterResumeDoesNotShowTheColdLaunchPaywallAgain() {
        assertEquals(
            LaunchPaywallDecision.Skip,
            LaunchPaywall.decide(
                paywallShows = true,
                signedIn = true,
                onboardingCompleted = true,
                coldLaunchPending = false,
                cachedPremium = false,
                entitlementsResolved = true,
                premiumNow = false,
            ),
        )
    }

    @Test
    fun unsignedOrUnfinishedSignupDoesNotUseTheColdLaunchPaywall() {
        assertEquals(
            LaunchPaywallDecision.Skip,
            LaunchPaywall.decide(
                paywallShows = true,
                signedIn = false,
                onboardingCompleted = true,
                coldLaunchPending = true,
                cachedPremium = false,
                entitlementsResolved = true,
                premiumNow = false,
            ),
        )
        assertEquals(
            LaunchPaywallDecision.Skip,
            LaunchPaywall.decide(
                paywallShows = true,
                signedIn = true,
                onboardingCompleted = false,
                coldLaunchPending = true,
                cachedPremium = false,
                entitlementsResolved = true,
                premiumNow = false,
            ),
        )
    }
}
