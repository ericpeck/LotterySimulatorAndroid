package com.lotterysimulator.domain

import kotlin.random.Random

fun quickPick(game: LotteryGame, random: Random = Random): IntArray {
    val pool = IntArray(game.whiteMax) { index -> index + 1 }
    val line = IntArray(6)
    for (index in 0 until 5) {
        val swapIndex = index + random.nextInt(game.whiteMax - index)
        val held = pool[index]
        pool[index] = pool[swapIndex]
        pool[swapIndex] = held
        line[index] = pool[index]
    }
    line.sort(0, 5)
    line[5] = 1 + random.nextInt(game.bonusMax)
    return line
}
