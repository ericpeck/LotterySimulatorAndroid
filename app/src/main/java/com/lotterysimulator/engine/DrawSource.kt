package com.lotterysimulator.engine

import kotlin.random.Random

fun interface DrawSource {
    /**
     * Writes five distinct white-ball numbers into [whitesOut] and returns the bonus ball.
     * Implementations must reuse their own buffers. Callers reuse [whitesOut].
     */
    fun next(whitesOut: IntArray): Int
}

class RandomDrawSource(
    private val whiteMax: Int,
    private val bonusMax: Int,
    private val random: Random,
) : DrawSource {
    private val pool = IntArray(whiteMax) { index -> index + 1 }

    override fun next(whitesOut: IntArray): Int {
        for (index in 0 until whitesOut.size) {
            val swapIndex = index + random.nextInt(whiteMax - index)
            val held = pool[index]
            pool[index] = pool[swapIndex]
            pool[swapIndex] = held
            whitesOut[index] = pool[index]
        }
        return 1 + random.nextInt(bonusMax)
    }
}

class ScriptedDrawSource(
    private val draws: List<Pair<IntArray, Int>>,
) : DrawSource {
    private var cursor = 0

    override fun next(whitesOut: IntArray): Int {
        val (whites, bonus) = draws[cursor % draws.size]
        cursor += 1
        for (index in whitesOut.indices) {
            whitesOut[index] = whites[index]
        }
        return bonus
    }
}
