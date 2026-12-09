package com.lotterysimulator.domain

fun LotteryGame.tierOdds(): List<Double> {
    return when (this) {
        LotteryGame.POWERBALL -> listOf(
            292_201_338.0,
            11_688_053.52,
            913_129.18,
            36_525.17,
            14_494.11,
            579.76,
            701.33,
            91.98,
            38.32,
        )
        LotteryGame.MEGA_MILLIONS -> listOf(
            290_472_336.0,
            12_629_232.0,
            893_761.0,
            38_859.0,
            13_965.0,
            607.0,
            665.0,
            86.0,
            35.0,
        )
        LotteryGame.SUPERLOTTO_PLUS -> listOf(
            41_416_353.0,
            1_592_937.0,
            197_221.0,
            7_585.0,
            4_810.0,
            185.0,
            361.0,
            74.0,
            49.0,
        )
    }
}

fun LotteryGame.overallOdds(): Double {
    return when (this) {
        LotteryGame.POWERBALL -> 24.87
        LotteryGame.MEGA_MILLIONS -> 23.1
        LotteryGame.SUPERLOTTO_PLUS -> 23.0
    }
}

fun LotteryGame.expectedPrize(tier: Int, jackpot: Long): Double {
    val base = payout(tier, jackpot).toDouble()
    if (this == LotteryGame.MEGA_MILLIONS && tier != 0) {
        return base * MEGA_MILLIONS_MEAN_MULTIPLIER
    }
    return base
}

fun LotteryGame.expectedValuePerPlay(jackpot: Long): Double {
    return tierOdds().indices.sumOf { index ->
        expectedPrize(index, jackpot) / tierOdds()[index]
    }
}
