package com.ahmed.rotrun.logic

import com.ahmed.rotrun.data.SavedState
import com.ahmed.rotrun.data.freshState

/** Short signup. Name and photo are asked once, after sign-in. Paywall and the yearly offer come last. */
enum class ShortOnboardingStep(val raw: Int) {
    Welcome(0),
    Profile(1),
    Permissions(2),
    Setup(3),
    Ready(4),
    GetAccess(5),
    OneTimeOffer(6),
    ;

    fun progress(): Float = (raw + 1) / entries.size.toFloat()

    fun isPaywall(): Boolean = this == GetAccess || this == OneTimeOffer

    companion object {
        fun fromRaw(raw: Int): ShortOnboardingStep = entries.firstOrNull { it.raw == raw } ?: Welcome

        /** An unfinished old signup restarts on the short flow. A finished signup stays finished. */
        fun migrate(state: SavedState): SavedState {
            if (state.onboardingCompleted) return state
            val step = if (state.onboardingStep in 0..OneTimeOffer.raw) state.onboardingStep else 0
            return state.copy(onboardingStep = step)
        }
    }
}

object ShortOnboarding {
    /** A second blocked app during signup opens the upgrade paywall. */
    fun freeLimitOpensPaywall(): Boolean = true

    fun needsPaywall(state: SavedState, paywallShows: Boolean = PaywallGate.shows): Boolean =
        paywallShows && !state.premiumActive()

    fun advance(state: SavedState, signedIn: Boolean = true, paywallShows: Boolean = PaywallGate.shows): SavedState {
        if (state.onboardingCompleted) return state
        val step = ShortOnboardingStep.fromRaw(state.onboardingStep)
        if (step == ShortOnboardingStep.Ready) {
            return if (needsPaywall(state, paywallShows)) {
                state.copy(onboardingStep = ShortOnboardingStep.GetAccess.raw)
            } else {
                finish(state)
            }
        }
        if (step == ShortOnboardingStep.GetAccess || step == ShortOnboardingStep.OneTimeOffer) return state
        var next = step.raw + 1
        if (next == ShortOnboardingStep.Profile.raw && !signedIn) next = ShortOnboardingStep.Permissions.raw
        return state.copy(onboardingStep = next)
    }

    fun back(state: SavedState): SavedState {
        if (state.onboardingCompleted || state.onboardingStep <= 0) return state
        if (state.onboardingStep == ShortOnboardingStep.OneTimeOffer.raw) {
            return state.copy(onboardingStep = ShortOnboardingStep.GetAccess.raw)
        }
        return state.copy(onboardingStep = state.onboardingStep - 1)
    }

    fun declineAccess(
        state: SavedState,
        paywallShows: Boolean = PaywallGate.shows,
        openScreenTwo: Boolean = true,
    ): SavedState {
        if (state.onboardingCompleted) return state
        if (!needsPaywall(state, paywallShows)) return finish(state)
        if (!openScreenTwo) {
            return finish(
                state.copy(
                    declinedGetAccess = true,
                    yearly70Dismissed = true,
                    skippedOneTimeOffer = true,
                ),
            )
        }
        return state.copy(
            declinedGetAccess = true,
            onboardingStep = ShortOnboardingStep.OneTimeOffer.raw,
        )
    }

    fun leaveOffer(state: SavedState): SavedState {
        if (state.onboardingCompleted) return state
        return finish(
            state.copy(
                yearly70Dismissed = true,
                skippedOneTimeOffer = true,
                declinedGetAccess = true,
            ),
        )
    }

    fun finish(state: SavedState): SavedState {
        val fresh = freshState()
        val hours = state.goalHours.coerceIn(1, 8)
        val lists = state.appLists.ifEmpty { fresh.appLists }
        val blockers = state.blockers.ifEmpty { fresh.blockers }
        return state.copy(
            onboardingCompleted = true,
            onboardingStep = ShortOnboardingStep.Ready.raw,
            goalHours = hours,
            brainHealth = BrainHealthLevel.matching(hours).label,
            estimatedDailyHours = state.estimatedDailyHours.coerceIn(0, 12),
            peakFocus = state.peakFocus.ifBlank { "Work Focus" },
            theme = state.theme.ifBlank { "Grassy" },
            appIcon = state.appIcon.ifBlank { "Default" },
            appLists = lists,
            blockers = blockers,
            standardDialogue = state.standardDialogue,
            quickCheck = state.quickCheck,
            breathingExercise = state.breathingExercise,
            mirrorMode = state.mirrorMode,
            brainCall = state.brainCall,
            friendCameo = state.friendCameo,
        )
    }
}
