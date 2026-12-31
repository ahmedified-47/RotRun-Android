package com.ahmed.rotrun.logic

/**
 * One shield presentation keeps one mascot beat.
 * Recomposition and repeat window events reuse it. A new blocked-app open advances.
 */
object ShieldPresentation {
    private var packageName: String? = null
    private var beat: ShieldBeat? = null
    private var kind: ShieldKind? = null

    @Synchronized
    fun beatFor(packageName: String, kind: ShieldKind, now: Long = System.currentTimeMillis()): ShieldBeat? {
        if (this.packageName == packageName && this.kind == kind) return beat
        val next = if (kind == ShieldKind.Blocked) ShieldMascotRotation.next(packageName, now) else null
        this.packageName = packageName
        this.kind = kind
        beat = next
        return next
    }

    @Synchronized
    fun clear() {
        packageName = null
        beat = null
        kind = null
    }

    /** True when this package already has a visible shield of the same kind. */
    @Synchronized
    fun holds(packageName: String, kind: ShieldKind): Boolean =
        this.packageName == packageName && this.kind == kind
}
