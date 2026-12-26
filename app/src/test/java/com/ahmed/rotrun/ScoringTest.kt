package com.ahmed.rotrun

import com.ahmed.rotrun.logic.BrainHealthLevel
import com.ahmed.rotrun.logic.BrainRank
import com.ahmed.rotrun.logic.Products
import com.ahmed.rotrun.logic.Scoring
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class ScoringTest {
    @Test
    fun drainHitsFiftyAtTheDailyGoal() {
        val goalSeconds = BrainHealthLevel.Medium.goalMinutes * 60L
        assertEquals(100, Scoring.drainHealth(0, BrainHealthLevel.Medium))
        assertEquals(50, Scoring.drainHealth(goalSeconds, BrainHealthLevel.Medium))
        assertEquals(0, Scoring.drainHealth(goalSeconds * 2, BrainHealthLevel.Medium))
    }

    @Test
    fun focusRestoresOnePointPerInterval() {
        assertEquals(58, Scoring.displayedHealth(50, 48, 6))
        assertEquals(100, Scoring.displayedHealth(99, 30, 4))
    }

    @Test
    fun captionsMatchBands() {
        assertEquals("Looking sharp today", Scoring.caption(89))
        assertEquals("Holding steady", Scoring.caption(70))
        assertEquals("A little fried", Scoring.caption(50))
        assertEquals("Time to unplug", Scoring.caption(20))
    }

    @Test
    fun dailyXpAndRank() {
        assertEquals(2400, Scoring.dailyXp(0, 240, 0))
        assertEquals(BrainRank.Active, Scoring.rank(2400))
        assertEquals(80, Scoring.dailyXp(230, 240, 1))
        assertEquals(0, Scoring.dailyXp(260, 240, 0))
        assertEquals(BrainRank.Rotter, Scoring.rank(0))
        assertEquals(BrainRank.CosmicMind, Scoring.rank(3000))
    }

    @Test
    fun thursdayWeekStartsOnThursday() {
        assertEquals(LocalDate.of(2026, 10, 22), Scoring.thursdayStart(LocalDate.of(2026, 10, 27)))
    }

    @Test
    fun savePercentUsesTwelveMonthsOfTheMonthlyPrice() {
        assertEquals(50, Scoring.savePercent(1_000_000L, 6_000_000L))
        assertEquals(0, Scoring.savePercent(1_000_000L, 12_000_000L))
        assertEquals(70, Scoring.discountPercent(10_000_000L, 3_000_000L))
    }

    @Test
    fun oneAndAHalfHoursAtMediumIsSeventyFive() {
        assertEquals(75, Scoring.drainHealth((1.5 * 3600).toLong(), BrainHealthLevel.Medium))
        assertEquals("Holding steady", Scoring.caption(75))
    }

    @Test
    fun healthIsUnknownUntilUsageIsConnected() {
        assertEquals(null, Scoring.shownHealth(false, 0, 0, BrainHealthLevel.Medium))
        assertEquals(null, Scoring.shownHealth(false, 3 * 3600, 40, BrainHealthLevel.Medium))
    }

    @Test
    fun healthShowsBelowOneMinuteOfUsage() {
        assertEquals(100, Scoring.shownHealth(true, 30, 0, BrainHealthLevel.Medium))
        assertEquals(75, Scoring.shownHealth(true, (1.5 * 3600).toLong(), 0, BrainHealthLevel.Medium))
    }

    @Test
    fun streakAdvancesOnlyOnTheNextDay() {
        assertEquals(5, Scoring.nextOpenStreak("2026-10-31", 4, "2026-11-01", "2026-10-31"))
        assertEquals(4, Scoring.nextOpenStreak("2026-11-01", 4, "2026-11-01", "2026-10-31"))
        assertEquals(1, Scoring.nextOpenStreak("2026-10-30", 9, "2026-11-01", "2026-10-31"))
        assertEquals(1, Scoring.nextOpenStreak("", 0, "2026-11-01", "2026-10-31"))
    }

    @Test
    fun durationFormat() {
        assertEquals("5m", Scoring.formatDuration(5 * 60L))
        assertEquals("2h", Scoring.formatDuration(2 * 3600L))
        assertEquals("2h 1m", Scoring.formatDuration(2 * 3600L + 60L))
    }

    @Test
    fun screenTimeComparisonPercentUsesFloatMath() {
        val today = 2 * 3600L + 60L
        val average = 4 * 3600L
        assertEquals(50, Scoring.diffPercent(today, average))
        assertEquals(
            "Today you’ve spent 50% less screen time than your 7-day average.",
            Scoring.comparisonLine(today, average),
        )
        assertEquals(25, Scoring.diffPercent(5 * 3600L, 4 * 3600L))
        assertEquals(
            "Today you’ve spent 25% more screen time than your 7-day average.",
            Scoring.comparisonLine(5 * 3600L, 4 * 3600L),
        )
        assertEquals(0, Scoring.diffPercent(average, average))
        assertEquals(
            "Today you’ve spent 0% less screen time than your 7-day average.",
            Scoring.comparisonLine(average, average),
        )
        assertEquals(66, Scoring.diffPercent(today, 5 * 3600L + 58 * 60L))
    }

    @Test
    fun dailyXpUpsertWritesMinutesAndGoalColumns() {
        val body = Scoring.dailyXpUpsert(
            userId = "user-1",
            day = "2026-12-26",
            xp = 330,
            displayName = "You",
            minutes = 120,
            level = BrainHealthLevel.Medium,
        )
        assertEquals("user-1", body.getString("user_id"))
        assertEquals("2026-12-26", body.getString("day"))
        assertEquals(330, body.getInt("xp"))
        assertEquals("You", body.getString("display_name"))
        assertEquals(120, body.getInt("minutes"))
        assertEquals(180, body.getInt("goal_minutes"))
        assertEquals("medium", body.getString("difficulty"))
        assertTrue(body.getBoolean("met_goal"))
        assertFalse(body.has("avatar_url"))
        assertFalse(body.has("updated_at"))

        val over = Scoring.dailyXpUpsert("user-1", "2026-12-26", 10, "You", 200, BrainHealthLevel.Hard)
        assertEquals(60, over.getInt("goal_minutes"))
        assertEquals("hard", over.getString("difficulty"))
        assertFalse(over.getBoolean("met_goal"))

        val zero = Scoring.dailyXpUpsert("user-1", "2026-12-26", 10, "You", 0, BrainHealthLevel.Easy)
        assertEquals(0, zero.getInt("minutes"))
        assertEquals(300, zero.getInt("goal_minutes"))
        assertEquals("easy", zero.getString("difficulty"))
        assertFalse(zero.getBoolean("met_goal"))

        val missing = Scoring.dailyXpUpsert("user-1", "2026-12-26", 10, "You", null, BrainHealthLevel.Medium)
        assertEquals("You", missing.getString("display_name"))
        assertFalse(missing.has("minutes"))
        assertFalse(missing.has("goal_minutes"))
        assertFalse(missing.has("difficulty"))
        assertFalse(missing.has("met_goal"))
    }
}
