package com.ahmed.rotrun.logic

/**
 * Ask my brain routing.
 * Standard Dialogue stays available whenever its toggle is on.
 * Quick Check is offered only when Standard Dialogue is off, so it cannot replace the dialogue.
 * If every style is off, Standard Dialogue is the default.
 */
object AskBrainRoute {
    fun choices(
        standardDialogue: Boolean,
        mirrorMode: Boolean,
        quickCheck: Boolean,
        breathingExercise: Boolean,
        friendCameo: Boolean,
    ): List<String> {
        val styles = buildList {
            if (standardDialogue) add("standard")
            if (mirrorMode) add("mirror")
            if (quickCheck && !standardDialogue) add("quick")
            if (breathingExercise) add("breathing")
            if (friendCameo) add("cameo")
        }
        return styles.ifEmpty { listOf("standard") }
    }

    fun choose(styles: List<String>, pick: (List<String>) -> String = { it.random() }): String {
        val pool = styles.ifEmpty { listOf("standard") }
        val chosen = pick(pool)
        return if (chosen in pool) chosen else "standard"
    }

    /** Screen identity used by the intervention host. Quick Check and Standard Dialogue are different screens. */
    fun screen(mode: String): String = when (mode) {
        "quick" -> "quick-check"
        "standard" -> "standard-dialogue"
        "mirror", "call" -> "mirror"
        "breathing" -> "breathing"
        "cameo" -> "cameo"
        else -> "standard-dialogue"
    }
}
