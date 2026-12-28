package com.ahmed.rotrun.logic

/**
 * Cold-launch paywall for a signed-in Free user who already finished onboarding.
 * Cached Pro skips immediately. A Free cache waits until Play and account
 * entitlements settle, so a subscribed user is not flashed Screen 1.
 */
enum class LaunchPaywallDecision { Wait, Show, Skip }

object LaunchPaywall {
    fun decide(
        paywallShows: Boolean,
        signedIn: Boolean,
        onboardingCompleted: Boolean,
        coldLaunchPending: Boolean,
        cachedPremium: Boolean,
        entitlementsResolved: Boolean,
        premiumNow: Boolean,
    ): LaunchPaywallDecision {
        if (!coldLaunchPending) return LaunchPaywallDecision.Skip
        if (!paywallShows || !onboardingCompleted || !signedIn) return LaunchPaywallDecision.Skip
        if (cachedPremium || premiumNow) return LaunchPaywallDecision.Skip
        if (!entitlementsResolved) return LaunchPaywallDecision.Wait
        return if (premiumNow) LaunchPaywallDecision.Skip else LaunchPaywallDecision.Show
    }
}
