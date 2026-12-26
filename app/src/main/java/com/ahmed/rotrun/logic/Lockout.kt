package com.ahmed.rotrun.logic

/** Optional 0% Brain Health hard lockout, with an optional Focus recovery path. Both are off by default. */
object Lockout {
    const val RECOVERY_MINUTES = 15
    const val RECOVERY_XP = 50

    /** Unknown health (usage access off) never locks anyone out. */
    fun active(enabled: Boolean, health: Int?): Boolean = enabled && health != null && health <= 0

    fun recoveryEarned(recoveryEnabled: Boolean, recoverySession: Boolean, creditedMinutes: Int): Boolean =
        recoveryEnabled && recoverySession && creditedMinutes >= RECOVERY_MINUTES

    /** Whether one finished recovery session is enough to lift a 0% brain above 0% at this level. */
    fun recoveryLifts(level: BrainHealthLevel): Boolean =
        Scoring.displayedHealth(0, RECOVERY_MINUTES, level.restoreMinutes) > 0
}

enum class ShieldKind { Blocked, Focus, Lockout, Recovering }
