package com.lotterysimulator.domain

/**
 * Stop condition for an until-win run. Lower tier indexes are better prizes.
 * Jackpot is tier 0. Match 5 or better is tiers 0 and 1. Any prize is any tier.
 */
enum class WinTarget {
    JACKPOT,
    MATCH_5_OR_BETTER,
    ANY_PRIZE,
    ;

    fun label(): String = when (this) {
        JACKPOT -> "Jackpot"
        MATCH_5_OR_BETTER -> "Match 5"
        ANY_PRIZE -> "Any prize"
    }

    fun reached(tierWins: List<Long>): Boolean = when (this) {
        JACKPOT -> tierWins.firstOrNull() ?: 0L > 0L
        MATCH_5_OR_BETTER -> tierWins.take(2).any { it > 0L }
        ANY_PRIZE -> tierWins.any { it > 0L }
    }

    fun odds(game: LotteryGame): Double = when (this) {
        JACKPOT -> game.tierOdds()[0]
        MATCH_5_OR_BETTER -> {
            val odds = game.tierOdds()
            1.0 / (1.0 / odds[0] + 1.0 / odds[1])
        }
        ANY_PRIZE -> game.overallOdds()
    }
}
