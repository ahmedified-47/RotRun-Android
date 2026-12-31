package com.ahmed.rotrun.logic

/**
 * Mirror Mode and Brain Call were the same video-call intervention listed twice.
 * A saved choice stays on when either old key was on.
 */
object StylePrefs {
    fun mirrorEnabled(mirrorMode: Boolean, brainCall: Boolean): Boolean = mirrorMode || brainCall

    fun cameoEligible(friendCameo: Boolean): Boolean = friendCameo
}
