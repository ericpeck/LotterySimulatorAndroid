package com.lotterysimulator.engine

import com.lotterysimulator.data.settings.SimSpeed

data class RevealStep(
    val delayBeforeMillis: Long,
    val visibleWhites: Int,
    val showBonus: Boolean,
    val status: String,
    val complete: Boolean,
)

/**
 * Handoff timing at Watch: mix for 3 seconds, then one ball each second,
 * bonus one second after the fifth white. Fast is ten times quicker.
 * Max shows the finished draw immediately.
 */
fun singleDrawReveal(speed: SimSpeed, bonusName: String): List<RevealStep> {
    if (speed == SimSpeed.MAX) {
        return listOf(RevealStep(0L, 5, true, "Draw complete", true))
    }
    val mixMillis = if (speed == SimSpeed.WATCH) 3_000L else 300L
    val ballMillis = if (speed == SimSpeed.WATCH) 1_000L else 100L
    val steps = ArrayList<RevealStep>(8)
    steps.add(RevealStep(0L, 0, false, "Mixing the balls…", false))
    for (ball in 1..5) {
        val wait = if (ball == 1) mixMillis else ballMillis
        steps.add(RevealStep(wait, ball, false, "White ball $ball of 5…", false))
    }
    steps.add(RevealStep(ballMillis, 5, true, "And the $bonusName is…", false))
    steps.add(RevealStep(ballMillis, 5, true, "Draw complete", true))
    return steps
}
