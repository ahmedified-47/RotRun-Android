package com.ahmed.rotrun.watch

/**
 * Choosing not to open the blocked app has to leave that app.
 * The shield stays down until the foreground is no longer that package,
 * so the next poll cannot paint the same cover over it.
 */
object ShieldExit {
    /**
     * A decline is not an unlock. While the blocked app is in front the cover stays up,
     * including the moment after Back, Home, recents, or a swipe that removed the window.
     * A blank foreground is the only case that stays quiet, so the home transition does not
     * paint a second cover before we know which app is there.
     */
    fun suppress(declinedPackage: String?, foreground: String?): Boolean {
        if (declinedPackage.isNullOrBlank()) return false
        if (foreground == declinedPackage) return false
        return foreground.isNullOrBlank()
    }

    /** Only the explicit duration choice unlocks. Losing the screen does not. */
    fun grantsUnlock(approved: Boolean): Boolean = approved

    /** The blocked app in front is covered again unless that unlock was approved. */
    fun coverAgain(appInFront: Boolean, approved: Boolean): Boolean = appInFront && !approved

    /**
     * Home, the launcher, or a different real app means the walk-away finished.
     * RotRun itself and overlay chrome do not: those show up while home is still on the way.
     */
    fun finishedLeaving(
        declinedPackage: String?,
        foreground: String?,
        ownPackage: String,
        safety: Set<String>,
    ): Boolean {
        if (declinedPackage.isNullOrBlank() || foreground.isNullOrBlank()) return false
        if (foreground == declinedPackage || foreground == ownPackage) return false
        if (ForegroundGate.userWentElsewhere(foreground, ownPackage, safety)) return true
        return ForegroundGate.realApp(foreground, ownPackage, safety)
    }
}
