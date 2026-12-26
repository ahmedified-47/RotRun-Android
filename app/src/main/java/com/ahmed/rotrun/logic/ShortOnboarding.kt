package com.ahmed.rotrun.logic

import com.ahmed.rotrun.data.SavedState
import com.ahmed.rotrun.data.freshState

/** The short beta signup. Four screens, no quiz, no onboarding paywall. */
enum class ShortOnboardingStep(val raw: Int) {
    Welcome(0),
    Permissions(1),
    Setup(2),
    Ready(3),
    ;

    fun progress(): Float = (raw + 1) / entries.size.toFloat()

    companion object {
        fun fromRaw(raw: Int): ShortOnboardingStep = entries.firstOrNull { it.raw == raw } ?: Welcome

        /** An unfinished old signup restarts on the short flow. A finished signup stays finished. */
        fun migrate(state: SavedState): SavedState {
            if (state.onboardingCompleted) return state
            val step = if (state.onboardingStep in 0..Ready.raw) state.onboardingStep else 0
            return state.copy(onboardingStep = step)
        }
    }
}

object ShortOnboarding {
    /** Beta onboarding shows the free-limit message and does not open the paywall. */
    fun freeLimitOpensPaywall(): Boolean = false

    fun advance(state: SavedState): SavedState {
        if (state.onboardingCompleted) return state
        val step = ShortOnboardingStep.fromRaw(state.onboardingStep)
        if (step == ShortOnboardingStep.Ready) return finish(state)
        return state.copy(onboardingStep = step.raw + 1)
    }

    fun back(state: SavedState): SavedState {
        if (state.onboardingCompleted || state.onboardingStep <= 0) return state
        return state.copy(onboardingStep = state.onboardingStep - 1)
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
