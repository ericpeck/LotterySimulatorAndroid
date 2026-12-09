package com.lotterysimulator.ui

import com.lotterysimulator.domain.LotteryGame

fun LotteryGame.displayName(): String {
    return when (this) {
        LotteryGame.POWERBALL -> "Powerball"
        LotteryGame.MEGA_MILLIONS -> "Mega Millions"
        LotteryGame.SUPERLOTTO_PLUS -> "SuperLotto Plus"
    }
}

fun LotteryGame.bonusName(): String {
    return when (this) {
        LotteryGame.POWERBALL -> "Powerball"
        LotteryGame.MEGA_MILLIONS -> "Mega Ball"
        LotteryGame.SUPERLOTTO_PLUS -> "Mega"
    }
}

fun LotteryGame.rulesLine(): String {
    val bonus = bonusName()
    return "5 of 1–$whiteMax + $bonus 1–$bonusMax"
}

fun LotteryGame.mark(): String {
    return when (this) {
        LotteryGame.POWERBALL -> "PB"
        LotteryGame.MEGA_MILLIONS -> "MM"
        LotteryGame.SUPERLOTTO_PLUS -> "SL"
    }
}

fun LotteryGame.tierLabel(index: Int): String {
    val bonus = bonusName()
    return when (index) {
        0 -> "5 + $bonus"
        1 -> "5"
        2 -> "4 + $bonus"
        3 -> "4"
        4 -> "3 + $bonus"
        5 -> "3"
        6 -> "2 + $bonus"
        7 -> "1 + $bonus"
        8 -> "$bonus only"
        else -> ""
    }
}

fun LotteryGame.jackpotOddsLabel(): String {
    return when (this) {
        LotteryGame.POWERBALL -> "1 in 292.2 million"
        LotteryGame.MEGA_MILLIONS -> "1 in 290.5 million"
        LotteryGame.SUPERLOTTO_PLUS -> "1 in 41.4 million"
    }
}
