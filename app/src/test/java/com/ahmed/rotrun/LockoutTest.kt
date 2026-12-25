package com.ahmed.rotrun

import com.ahmed.rotrun.logic.BlockRules
import com.ahmed.rotrun.logic.BrainHealthLevel
import com.ahmed.rotrun.logic.Lockout
import com.ahmed.rotrun.logic.Scoring
import com.ahmed.rotrun.ui.cumulative
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.ZoneOffset
import java.time.ZonedDateTime

class LockoutTest {
    private val now = ZonedDateTime.of(2026, 10, 31, 10, 0, 0, 0, ZoneOffset.UTC)

    @Test
    fun lockoutNeedsTheToggleAndAKnownZero() {
        assertFalse(Lockout.active(enabled = false, health = 0))
        assertFalse(Lockout.active(enabled = true, health = null))
        assertFalse(Lockout.active(enabled = true, health = 1))
        assertTrue(Lockout.active(enabled = true, health = 0))
    }

    @Test
    fun recoveryNeedsTheToggleARecoverySessionAndFifteenMinutes() {
        assertFalse(Lockout.recoveryEarned(recoveryEnabled = false, recoverySession = true, creditedMinutes = 15))
        assertFalse(Lockout.recoveryEarned(recoveryEnabled = true, recoverySession = false, creditedMinutes = 15))
        assertFalse(Lockout.recoveryEarned(recoveryEnabled = true, recoverySession = true, creditedMinutes = 14))
        assertTrue(Lockout.recoveryEarned(recoveryEnabled = true, recoverySession = true, creditedMinutes = 15))
    }

    @Test
    fun fifteenFocusMinutesLiftEveryLevelAboveZero() {
        BrainHealthLevel.entries.forEach { level ->
            assertTrue(level.label, Lockout.recoveryLifts(level))
            val drained = Scoring.shownHealth(true, Long.MAX_VALUE / 4, Lockout.RECOVERY_MINUTES, level)!!
            assertTrue(level.label, drained > 0)
            assertEquals(level.label, 0, Scoring.shownHealth(true, Long.MAX_VALUE / 4, 0, level))
        }
    }

    @Test
    fun lockoutIgnoresTemporaryUnlocksAndSchedules() {
        val ig = "com.instagram.android"
        fun blocked(lockout: Set<String>?, pkg: String = ig, safety: Set<String> = emptySet()) = BlockRules.isBlocked(
            packageName = pkg,
            safety = safety,
            excluded = emptySet(),
            focus = null,
            unlockUntil = Long.MAX_VALUE,
            nowMillis = 0,
            now = now,
            usageSeconds = 0,
            windows = emptyList(),
            lockout = lockout,
        )
        assertFalse(blocked(null))
        assertTrue(blocked(setOf(ig)))
        assertFalse(blocked(setOf(ig), pkg = "com.google.android.apps.maps"))
        assertFalse(blocked(setOf(ig), safety = setOf(ig)))
    }

    @Test
    fun recoveryXpIsAddedAfterTheClamp() {
        assertEquals(0, Scoring.dailyXp(260, 240, 0))
        assertEquals(Lockout.RECOVERY_XP, Scoring.dailyXp(260, 240, 0, 0, Lockout.RECOVERY_XP))
        assertEquals(Scoring.dailyXp(100, 240, 0) + 50, Scoring.dailyXp(100, 240, 0, 0, 50))
        assertEquals(Scoring.dailyXp(100, 240, 0), Scoring.dailyXp(100, 240, 0, 0, -20))
    }

    @Test
    fun cumulativeRunsNeverDip() {
        assertEquals(listOf(1f, 1f, 3f, 6f), cumulative(listOf(1f, -2f, 2f, 3f)))
        assertEquals(emptyList<Float>(), cumulative(emptyList()))
    }
}
