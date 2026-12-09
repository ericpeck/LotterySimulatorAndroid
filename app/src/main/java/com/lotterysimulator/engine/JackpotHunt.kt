package com.lotterysimulator.engine

import com.lotterysimulator.domain.LotteryGame
import com.lotterysimulator.domain.tierOdds
import kotlin.math.pow

const val WARNING_DRAWS_PER_SECOND = 500_000.0

data class JackpotHuntEstimate(
    val draws: Double,
    val seconds: Double,
    val cost: Double,
)

fun estimateJackpotHunt(
    game: LotteryGame,
    lines: Int,
    odds: Double = game.tierOdds()[0],
): JackpotHuntEstimate {
    require(lines > 0)
    val draws = if (lines == 1) {
        odds
    } else {
        val probability = 1.0 / odds
        val hitChance = 1.0 - (1.0 - probability).pow(lines)
        1.0 / hitChance
    }
    return JackpotHuntEstimate(
        draws = draws,
        seconds = draws / WARNING_DRAWS_PER_SECOND,
        cost = draws * lines * game.ticketPrice,
    )
}
