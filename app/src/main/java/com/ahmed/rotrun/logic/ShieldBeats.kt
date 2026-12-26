package com.ahmed.rotrun.logic

import com.ahmed.rotrun.ui.RotPose

/** One blocked-shield beat: mascot, Ask my brain button color, and matching copy. */
data class ShieldBeat(
    val pose: RotPose,
    val button: Long,
    val title: String,
    val subtitle: String,
)

/**
 * Rotates the blocked shield through bundled Rot poses.
 * A new blocked-app open advances the beat. Repeat draws for the same open reuse it.
 * Hard Lockout and Focus Mode do not use this rotation.
 */
object ShieldMascotRotation {
    val beats: List<ShieldBeat> = listOf(
        ShieldBeat(RotPose.Sick, 0xFFCC569A, "Feverish {app} scrolling", "Your brain is begging for a break.\n\nListen to it."),
        ShieldBeat(RotPose.PhoneSad, 0xFF6B7CB8, "{app} can wait", "Rot is sad on the phone.\n\nPut it down."),
        ShieldBeat(RotPose.Dizzy, 0xFFE08A3C, "{app} is spinning Rot out", "Sweaty, stressed, done.\n\nClose {app}."),
        ShieldBeat(RotPose.Sleeping, 0xFF5C6B8A, "Rot is drained", "Sleepy scrolling is not a break.\n\nLet {app} go."),
        ShieldBeat(RotPose.Watch, 0xFFC45C4A, "Rot checked the clock", "That {app} session ran long.\n\nTime to stop."),
        ShieldBeat(RotPose.Breathing, 0xFF3E9B78, "Breathe, then close {app}", "Rot is calm.\n\nYou can be too."),
        ShieldBeat(RotPose.Annoyed, 0xFFB85C8A, "Rot is over {app}", "Hands on hips.\n\nClose it."),
        ShieldBeat(RotPose.Pleading, 0xFF8A6BC4, "Rot is asking nicely", "Please close {app}.\n\nYour brain will thank you."),
    )

    private var index = 0
    private var lastSeed: String? = null
    private var lastAt = 0L

    fun next(seed: String?, now: Long = System.currentTimeMillis()): ShieldBeat {
        val count = beats.size
        val sameOpen = lastAt > 0L && now - lastAt < 8_000L && (seed == null || lastSeed == seed)
        index = when {
            sameOpen -> ((index % count) + count) % count
            lastAt == 0L -> 0
            else -> ((index + 1) % count + count) % count
        }
        lastSeed = seed
        lastAt = now
        return beats[index]
    }

    fun filled(text: String, appName: String): String = text.replace("{app}", appName)

    /** Test hook. */
    fun reset() {
        index = 0
        lastSeed = null
        lastAt = 0L
    }
}

/** Shield choice. Hard Lockout outranks Focus. Either one replaces Ask my brain. */
fun shieldDecision(lockedOut: Boolean, focusActive: Boolean): ShieldKind = when {
    lockedOut -> ShieldKind.Lockout
    focusActive -> ShieldKind.Focus
    else -> ShieldKind.Blocked
}
