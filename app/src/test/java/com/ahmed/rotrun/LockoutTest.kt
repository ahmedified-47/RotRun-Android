package com.ahmed.rotrun

import com.ahmed.rotrun.logic.BlockRules
import com.ahmed.rotrun.logic.BrainHealthLevel
import com.ahmed.rotrun.logic.Lockout
import com.ahmed.rotrun.logic.UsageGuard
import com.ahmed.rotrun.logic.UsageReading
import com.ahmed.rotrun.logic.lockoutShield
import com.ahmed.rotrun.logic.RotRoutine
import com.ahmed.rotrun.logic.RotRoutineChat
import com.ahmed.rotrun.logic.RotRoutineRepeat
import com.ahmed.rotrun.logic.RotRoutineSchedule
import com.ahmed.rotrun.logic.Scoring
import com.ahmed.rotrun.logic.ShieldKind
import com.ahmed.rotrun.logic.ShieldMascotRotation
import com.ahmed.rotrun.logic.ShieldPresentation
import com.ahmed.rotrun.logic.StylePrefs
import com.ahmed.rotrun.logic.shieldDecision
import com.ahmed.rotrun.logic.FriendCameoCache
import com.ahmed.rotrun.logic.FriendCameoPayload
import com.ahmed.rotrun.logic.FriendCameoPick
import com.ahmed.rotrun.logic.FriendCameoSurface
import com.ahmed.rotrun.ui.shieldContent
import java.time.LocalDate
import java.time.LocalDateTime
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
    fun focusAndLockoutShieldsAreCloseOnly() {
        ShieldPresentation.clear()
        ShieldMascotRotation.reset()
        assertEquals(ShieldKind.Lockout, shieldDecision(lockedOut = true, focusActive = true))
        assertEquals(ShieldKind.Focus, shieldDecision(lockedOut = false, focusActive = true))
        assertEquals(ShieldKind.Blocked, shieldDecision(lockedOut = false, focusActive = false))
        val focus = shieldContent(ShieldKind.Focus, "com.instagram.android", "Instagram", recoveryOn = true, minutesLeft = 12)
        assertEquals("Close", focus.action)
        assertEquals("Focus Mode Active", focus.title)
        assertEquals(null, focus.secondary)
        val lockout = shieldContent(ShieldKind.Lockout, "com.instagram.android", "Instagram", recoveryOn = true)
        assertEquals("Close", lockout.action)
        assertEquals("Hard Lockout Active", lockout.title)
        assertEquals(null, lockout.secondary)
        assertFalse(lockout.action.contains("Ask my brain"))
        val blocked = shieldContent(ShieldKind.Blocked, "com.instagram.android", "Instagram", recoveryOn = false)
        assertEquals("Ask my brain", blocked.action)
    }

    @Test
    fun turningLockoutOffClearsTheCloseOnlyDecision() {
        assertTrue(Lockout.active(enabled = true, health = 0))
        assertEquals(ShieldKind.Lockout, shieldDecision(lockedOut = true, focusActive = false))
        assertFalse(Lockout.active(enabled = false, health = 0))
        assertEquals(ShieldKind.Blocked, shieldDecision(lockedOut = false, focusActive = false))
    }

    @Test
    fun turningLockoutOnAtZeroShowsCloseOnlyImmediately() {
        val today = "2026-12-26"
        assertEquals(
            ShieldKind.Lockout,
            lockoutShield(lockoutEnabled = true, health = 0, focusActive = false, snapshotDay = today, today = today),
        )
        val screen = shieldContent(ShieldKind.Lockout, "com.instagram.android", "Instagram", recoveryOn = false)
        assertEquals("Close", screen.action)
        assertEquals("Hard Lockout Active", screen.title)
    }

    @Test
    fun aShorterSameDayReadingCannotClearAFreshZeroLockout() {
        val today = "2026-12-26"
        val drained = UsageReading(today, authorized = true, drainSeconds = 20_000)
        val stale = UsageReading(today, authorized = true, drainSeconds = 60)
        val kept = UsageGuard.merge(drained, stale, today)
        assertEquals(20_000, kept.drainSeconds)
        val health = UsageGuard.healthToday(kept, today, 0, BrainHealthLevel.Hard)
        assertEquals(0, health)
        assertEquals(
            ShieldKind.Lockout,
            lockoutShield(true, health, focusActive = false, snapshotDay = kept.day, today = today),
        )
        val unauthorized = UsageGuard.merge(drained, UsageReading(today, authorized = false, drainSeconds = 0), today)
        assertEquals(20_000, unauthorized.drainSeconds)
        assertTrue(unauthorized.authorized)
    }

    @Test
    fun midnightClearsYesterdaysZeroLockout() {
        val yesterday = UsageReading("2026-12-26", authorized = true, drainSeconds = 20_000)
        val today = "2026-12-27"
        assertEquals(null, UsageGuard.healthToday(yesterday, today, 0, BrainHealthLevel.Hard))
        assertEquals(
            ShieldKind.Blocked,
            lockoutShield(true, health = 0, focusActive = false, snapshotDay = yesterday.day, today = today),
        )
        val fresh = UsageGuard.merge(yesterday, UsageReading(today, authorized = true, drainSeconds = 0), today)
        assertEquals(today, fresh.day)
        assertEquals(0, fresh.drainSeconds)
        val health = UsageGuard.healthToday(fresh, today, 0, BrainHealthLevel.Hard)
        assertTrue(health != null && health > 0)
        assertEquals(ShieldKind.Blocked, lockoutShield(true, health, false, fresh.day, today))
    }

    @Test
    fun focusCloseOnlyRestoresAskMyBrainUnlessLockoutHolds() {
        val today = "2026-12-26"
        assertEquals(ShieldKind.Focus, lockoutShield(false, 40, focusActive = true, today, today))
        assertEquals("Close", shieldContent(ShieldKind.Focus, "com.instagram.android", "Instagram", false, 12).action)
        assertEquals(ShieldKind.Blocked, lockoutShield(false, 40, focusActive = false, today, today))
        assertEquals("Ask my brain", shieldContent(ShieldKind.Blocked, "com.instagram.android", "Instagram", false).action)
        assertEquals(ShieldKind.Lockout, lockoutShield(true, 0, focusActive = false, today, today))
        assertEquals(ShieldKind.Lockout, lockoutShield(true, 0, focusActive = true, today, today))
    }

    @Test
    fun remindMeAtEightPmCreatesADailyRoutine() {
        val draft = RotRoutineChat.parse("remind me at 8pm to put the phone down", LocalDate.of(2026, 12, 26))
        assertEquals(20, draft!!.hour)
        assertEquals(0, draft.minute)
        assertEquals(RotRoutineRepeat.Daily, draft.repeatKind)
        assertEquals("put the phone down", draft.note)
        val routine = RotRoutine(
            title = draft.note,
            message = RotRoutineChat.rotLine(draft.note),
            hour = draft.hour,
            minute = draft.minute,
            repeatKind = draft.repeatKind,
        )
        val next = RotRoutineSchedule.nextTrigger(routine, LocalDateTime.of(2026, 12, 26, 19, 0))
        assertTrue(next != null && next > 0L)
        assertEquals(null, RotRoutineChat.parse("hello rot"))
        val bare = RotRoutineChat.parse("remind me 8pm to put the phone down", LocalDate.of(2026, 12, 26))
        assertEquals(20, bare!!.hour)
        assertEquals(0, bare.minute)
    }

    @Test
    fun mirrorAndBrainCallCollapseToOneSavedChoice() {
        assertTrue(StylePrefs.mirrorEnabled(mirrorMode = false, brainCall = true))
        assertTrue(StylePrefs.mirrorEnabled(mirrorMode = true, brainCall = false))
        assertFalse(StylePrefs.mirrorEnabled(mirrorMode = false, brainCall = false))
        assertTrue(StylePrefs.cameoEligible(friendCameo = true))
        assertFalse(StylePrefs.cameoEligible(friendCameo = false))
    }

    @Test
    fun shieldPresentationKeepsOneBeatUntilTheAppChanges() {
        ShieldMascotRotation.reset()
        ShieldPresentation.clear()
        val first = ShieldPresentation.beatFor("com.instagram.android", ShieldKind.Blocked, now = 1_000L)
        val again = ShieldPresentation.beatFor("com.instagram.android", ShieldKind.Blocked, now = 1_200L)
        assertEquals(first, again)
        assertTrue(ShieldPresentation.holds("com.instagram.android", ShieldKind.Blocked))
        val next = ShieldPresentation.beatFor("com.twitter.android", ShieldKind.Blocked, now = 20_000L)
        assertTrue(next != first)
        ShieldPresentation.clear()
        assertFalse(ShieldPresentation.holds("com.twitter.android", ShieldKind.Blocked))
    }

    @Test
    fun cameoLaunchUsesAFriendOrTheOfflineFallback() {
        val now = 1_700_000_000_000L
        val empty = FriendCameoCache.resolve(null, enabled = true, nowMillis = now)
        assertTrue(empty is FriendCameoSurface.Fallback)
        val stale = FriendCameoCache.resolve(
            FriendCameoPayload(now - FriendCameoCache.ttlMillis - 1, "me", 10, emptyList()),
            enabled = true,
            nowMillis = now,
        )
        assertTrue(stale is FriendCameoSurface.Fallback)
        val cached = FriendCameoCache.resolveForLaunch(
            FriendCameoPayload(now - FriendCameoCache.ttlMillis - 1, "me", 10, listOf(FriendCameoPick.Candidate("friend", "Sam K.", 40))),
            enabled = true,
        )
        assertTrue(cached is FriendCameoSurface.Friend)
        val friend = FriendCameoCache.resolve(
            FriendCameoPayload(
                now,
                "me",
                10,
                listOf(FriendCameoPick.Candidate("friend", "Sam K.", 40)),
            ),
            enabled = true,
            nowMillis = now,
        )
        assertTrue(friend is FriendCameoSurface.Friend)
        assertEquals("Sam K.", (friend as FriendCameoSurface.Friend).choice.name)
        assertEquals(FriendCameoSurface.Hidden, FriendCameoCache.resolve(null, enabled = false, nowMillis = now))
    }

    @Test
    fun cumulativeRunsNeverDip() {
        assertEquals(listOf(1f, 1f, 3f, 6f), cumulative(listOf(1f, -2f, 2f, 3f)))
        assertEquals(emptyList<Float>(), cumulative(emptyList()))
    }
}
