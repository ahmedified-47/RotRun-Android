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

/** One usage reading used to decide Brain Health and Hard Lockout. */
data class UsageReading(
    val day: String,
    val authorized: Boolean,
    val drainSeconds: Long,
    val todaySeconds: Long = drainSeconds,
)

/**
 * Keeps today's Brain Health from rolling backward or carrying yesterday forward.
 * A shorter same-day sample cannot lift a fresh 0% lockout.
 * A reading from another day is not used for today's lockout.
 */
object UsageGuard {
    fun merge(previous: UsageReading, next: UsageReading, today: String): UsageReading {
        if (!next.authorized) {
            if (previous.authorized && previous.day == today) return previous
            return UsageReading(today, authorized = false, drainSeconds = 0, todaySeconds = 0)
        }
        if (next.day.isNotBlank() && next.day != today) {
            return if (previous.authorized && previous.day == today) previous
            else UsageReading(today, authorized = false, drainSeconds = 0, todaySeconds = 0)
        }
        val incoming = next.copy(day = today, drainSeconds = next.drainSeconds.coerceAtLeast(0), todaySeconds = next.todaySeconds.coerceAtLeast(0))
        if (previous.authorized && previous.day == today) {
            return incoming.copy(
                drainSeconds = maxOf(previous.drainSeconds, incoming.drainSeconds),
                todaySeconds = maxOf(previous.todaySeconds, incoming.todaySeconds),
            )
        }
        return incoming
    }

    fun healthToday(reading: UsageReading, today: String, focusMinutes: Int, level: BrainHealthLevel): Int? {
        if (!reading.authorized || reading.day != today) return null
        return Scoring.shownHealth(true, reading.drainSeconds, focusMinutes, level)
    }
}

/** Shield after a Hard Lockout or Focus transition. Lockout outranks Focus. */
fun lockoutShield(
    lockoutEnabled: Boolean,
    health: Int?,
    focusActive: Boolean,
    snapshotDay: String,
    today: String,
): ShieldKind {
    val todayHealth = if (snapshotDay == today) health else null
    return shieldDecision(Lockout.active(lockoutEnabled, todayHealth), focusActive)
}
