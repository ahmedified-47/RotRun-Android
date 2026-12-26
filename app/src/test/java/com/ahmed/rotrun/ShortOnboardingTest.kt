package com.ahmed.rotrun

import com.ahmed.rotrun.data.freshState
import com.ahmed.rotrun.logic.ShortOnboarding
import com.ahmed.rotrun.logic.ShortOnboardingStep
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ShortOnboardingTest {
    @Test
    fun shortFlowIsFourStepsAndFinishesWithDefaults() {
        assertEquals(4, ShortOnboardingStep.entries.size)
        var state = freshState()
        assertEquals(0, state.onboardingStep)
        assertFalse(state.onboardingCompleted)
        state = ShortOnboarding.advance(state)
        assertEquals(ShortOnboardingStep.Permissions.raw, state.onboardingStep)
        state = ShortOnboarding.advance(state)
        assertEquals(ShortOnboardingStep.Setup.raw, state.onboardingStep)
        state = ShortOnboarding.advance(state)
        assertEquals(ShortOnboardingStep.Ready.raw, state.onboardingStep)
        state = ShortOnboarding.advance(state)
        assertTrue(state.onboardingCompleted)
        assertEquals(4, state.goalHours)
        assertEquals("Medium", state.brainHealth)
        assertTrue(state.standardDialogue)
        assertTrue(state.quickCheck)
        assertTrue(state.appLists.any { it.id == "list.brainmelt" })
        assertTrue(state.blockers.any { it.id == "brick" })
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
    }

    @Test
    fun onboardingFreeLimitDoesNotOpenThePaywall() {
        assertFalse(ShortOnboarding.freeLimitOpensPaywall())
    }

    @Test
    fun backStaysInsideTheShortFlow() {
        val setup = freshState().copy(onboardingStep = ShortOnboardingStep.Setup.raw)
        assertEquals(ShortOnboardingStep.Permissions.raw, ShortOnboarding.back(setup).onboardingStep)
        assertEquals(0, ShortOnboarding.back(freshState()).onboardingStep)
    }
}
