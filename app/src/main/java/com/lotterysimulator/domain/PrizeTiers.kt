package com.lotterysimulator.domain

const val PRIZE_TIER_COUNT = 9

const val NO_PRIZE_TIER = -1

val PRIZE_TIER_NAMES = listOf(
    "5 + bonus",
    "5",
    "4 + bonus",
    "4",
    "3 + bonus",
    "3",
    "2 + bonus",
    "1 + bonus",
    "Bonus only",
)

/**
 * Shared match order for Powerball, Mega Millions, and SuperLotto Plus.
 * Bonus hit maps 5..0 whites onto jackpot, 4+bonus, 3+bonus, 2+bonus, 1+bonus, bonus only.
 * No bonus pays only for 5, 4, or 3 whites.
 * Returns [NO_PRIZE_TIER] when the play wins nothing.
 */
fun prizeTierIndex(whiteMatches: Int, bonusMatch: Boolean): Int {
    if (bonusMatch) {
        return when (whiteMatches) {
            5 -> 0
            4 -> 2
            3 -> 4
            2 -> 6
            1 -> 7
            0 -> 8
            else -> NO_PRIZE_TIER
        }
    }
    return when (whiteMatches) {
        5 -> 1
        4 -> 3
        3 -> 5
        else -> NO_PRIZE_TIER
    }
}
