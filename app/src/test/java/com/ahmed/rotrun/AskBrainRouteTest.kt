package com.ahmed.rotrun

import com.ahmed.rotrun.logic.AskBrainRoute
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AskBrainRouteTest {
    @Test
    fun quickCheckStaysInThePoolWhenItsToggleIsOn() {
        val styles = AskBrainRoute.choices(
            standardDialogue = true,
            mirrorMode = false,
            quickCheck = true,
            breathingExercise = false,
            friendCameo = false,
        )
        assertEquals(listOf("standard", "quick"), styles)
        assertEquals("standard-dialogue", AskBrainRoute.screen("standard"))
        assertEquals("quick-check", AskBrainRoute.screen("quick"))
    }

    @Test
    fun standardDialogueIsTheDefaultWhenSpecialModesAreOff() {
        val styles = AskBrainRoute.choices(
            standardDialogue = true,
            mirrorMode = false,
            quickCheck = false,
            breathingExercise = false,
            friendCameo = false,
        )
        assertEquals("standard-dialogue", AskBrainRoute.screen(AskBrainRoute.choose(styles)))
        val none = AskBrainRoute.choices(false, false, false, false, false)
        assertEquals(listOf("standard"), none)
        assertEquals("standard-dialogue", AskBrainRoute.screen("style"))
        assertEquals("standard-dialogue", AskBrainRoute.screen("unknown"))
    }

    @Test
    fun quickCheckOpensWhenStandardDialogueIsOff() {
        val styles = AskBrainRoute.choices(
            standardDialogue = false,
            mirrorMode = false,
            quickCheck = true,
            breathingExercise = false,
            friendCameo = false,
        )
        assertEquals(listOf("quick"), styles)
        assertEquals("quick-check", AskBrainRoute.screen(AskBrainRoute.choose(styles)))
        assertTrue(AskBrainRoute.screen("quick") != AskBrainRoute.screen("standard"))
    }

    @Test
    fun askMyBrainIntentModeUsesTheSameRouteAsTheShieldButton() {
        // Accessibility and the watch service both put pickStyle() in EXTRA_MODE.
        // The activity then renders AskBrainRoute.screen(mode).
        val savedStandardOn = true
        val savedQuickOn = true
        val mode = AskBrainRoute.choose(
            AskBrainRoute.choices(savedStandardOn, mirrorMode = true, quickCheck = savedQuickOn, breathingExercise = true, friendCameo = true),
        ) { pool ->
            assertTrue(pool.contains("quick"))
            assertTrue(pool.contains("standard"))
            "standard"
        }
        assertEquals("standard", mode)
        assertEquals("standard-dialogue", AskBrainRoute.screen(mode))
    }
}
