package com.ahmed.rotrun.logic

import java.time.ZonedDateTime

/** On-device block decisions. Android enforces Schedule and Daily Limit; iOS 105 stores them only. */
object BlockRules {
    const val FREE_APP_LIMIT = 1
    const val FREE_LIMIT_MESSAGE = "Free includes 1 blocked app. Premium blocks unlimited apps."

    data class Window(
        val packages: Set<String>,
        val mode: String,
        val days: Set<Int>,
        val startHour: Int,
        val endHour: Int,
        val limitMinutes: Int,
    )

    data class FocusGate(val allApps: Boolean, val brainrot: Set<String>)

    /** Sunday = 0 … Saturday = 6, matching the iOS day chips. */
    fun dayIndex(now: ZonedDateTime): Int = now.dayOfWeek.value % 7

    fun covers(mode: String, days: Set<Int>, startHour: Int, endHour: Int, now: ZonedDateTime): Boolean {
        if (dayIndex(now) !in days) return false
        if (mode != "schedule") return true
        val hour = now.hour
        return when {
            startHour == endHour -> true
            startHour < endHour -> hour in startHour until endHour
            else -> hour >= startHour || hour < endHour
        }
    }

    fun isBlocked(
        packageName: String,
        safety: Set<String>,
        excluded: Set<String>,
        focus: FocusGate?,
        unlockUntil: Long,
        nowMillis: Long,
        now: ZonedDateTime,
        usageSeconds: Long,
        windows: List<Window>,
        @Suppress("UNUSED_PARAMETER") chatPackage: String? = null,
    ): Boolean {
        // A chat hold used to uncover the blocked app. Recents and home then opened it with no shield.
        if (packageName in safety || packageName in excluded) return false
        if (focus != null) return if (focus.allApps) true else packageName in focus.brainrot
        if (nowMillis < unlockUntil) return false
        return windows.any { window ->
            if (packageName !in window.packages) return@any false
            when (window.mode) {
                "schedule" -> covers("schedule", window.days, window.startHour, window.endHour, now)
                "dailyLimit" -> covers("allDay", window.days, window.startHour, window.endHour, now) &&
                    usageSeconds >= window.limitMinutes * 60L
                else -> covers("allDay", window.days, window.startHour, window.endHour, now)
            }
        }
    }

    /**
     * Every package still stored on this blocker.
     * The free-tier cap trims the saved lists first, so what is stored is what is enforced.
     * An empty blocker uses the app list it points at. Apps stashed on other modes are not active.
     */
    fun enforcedPackages(activeApps: List<String>, linkedList: List<String>): Set<String> {
        val active = activeApps.filter { it.isNotBlank() }.distinct()
        val source = if (active.isNotEmpty()) active else linkedList
        return source.filter { it.isNotBlank() }.distinct().toSet()
    }

    /** Free tier keeps the first distinct package. Premium, or a paywall that is off, keeps all of them. */
    fun freeAllowed(ordered: List<String>, premium: Boolean, paywall: Boolean): Set<String> {
        val unique = ordered.filter { it.isNotBlank() }.distinct()
        if (!paywall || premium) return unique.toSet()
        return unique.take(FREE_APP_LIMIT).toSet()
    }

    fun overFreeCap(
        existing: Set<String>,
        proposed: Set<String>,
        excluded: Set<String>,
        premium: Boolean,
        paywall: Boolean,
    ): Boolean {
        if (!paywall || premium) return false
        return ((existing + proposed) - excluded).size > FREE_APP_LIMIT
    }

    /**
     * Packages this save may keep. Apps already stored on other blockers or lists use up
     * the one free slot. [replacing] is the selection being edited, including a mirrored
     * copy on the brick list, so swapping that one app does not count as a second app.
     * Excluded apps never count. Premium is unlimited.
     * The second value is true when the proposed set had to be cut.
     */
    fun cappedSelection(
        storedElsewhere: List<String>,
        proposed: List<String>,
        excluded: Set<String>,
        premium: Boolean,
        paywall: Boolean,
        replacing: List<String> = emptyList(),
    ): Pair<List<String>, Boolean> {
        val proposedUnique = proposed.filter { it.isNotBlank() }.distinct()
        if (!paywall || premium) return proposedUnique to false
        val replaced = replacing.filter { it.isNotBlank() }.toSet()
        val taken = storedElsewhere.filter { it.isNotBlank() && it !in excluded && it !in replaced }.distinct()
        val room = (FREE_APP_LIMIT - taken.size).coerceAtLeast(0)
        val counting = proposedUnique.filter { it !in excluded && it !in taken }
        val keptCounting = counting.take(room).toSet()
        val kept = proposedUnique.filter { it in excluded || it in taken || it in keptCounting }
        return kept to (kept.size != proposedUnique.size)
    }

    /** Null means keep every stored package. Otherwise only this set may stay blocked. */
    fun freeKeepSet(ordered: List<String>, excluded: Set<String>, premium: Boolean, paywall: Boolean): Set<String>? {
        if (!paywall || premium) return null
        return freeAllowed(ordered.filter { it !in excluded }, premium = false, paywall = true)
    }
}
