package com.lotterysimulator.data.settings

import com.lotterysimulator.domain.LotteryGame

enum class SimSpeed {
    WATCH,
    FAST,
    MAX,
}

enum class RunLength {
    ONE_DRAW,
    ONE_YEAR,
    TEN_YEARS,
    FIFTY_YEARS,
    ONE_MILLION,
    ;

    fun label(): String {
        return when (this) {
            ONE_DRAW -> "1 draw"
            ONE_YEAR -> "1 year"
            TEN_YEARS -> "10 years"
            FIFTY_YEARS -> "50 years"
            ONE_MILLION -> "1,000,000 draws"
        }
    }

    fun shortLabel(): String {
        return when (this) {
            ONE_DRAW -> "1"
            ONE_YEAR -> "1 yr"
            TEN_YEARS -> "10 yrs"
            FIFTY_YEARS -> "50 yrs"
            ONE_MILLION -> "1M"
        }
    }

    fun drawCount(game: LotteryGame, settings: SimulatorSettings): Long {
        val perYear = if (settings.realSchedule) {
            when (game) {
                LotteryGame.POWERBALL -> 156
                LotteryGame.MEGA_MILLIONS -> 104
                LotteryGame.SUPERLOTTO_PLUS -> 104
            }
        } else {
            settings.drawsPerWeek * 52
        }
        val count = when (this) {
            ONE_DRAW -> 1L
            ONE_YEAR -> perYear.toLong()
            TEN_YEARS -> perYear * 10L
            FIFTY_YEARS -> perYear * 50L
            ONE_MILLION -> 1_000_000L
        }
        return count.coerceAtMost(1_000_000L)
    }
}

data class SimulatorSettings(
    val defaultGame: LotteryGame = LotteryGame.POWERBALL,
    val runLength: RunLength = RunLength.ONE_MILLION,
    val soundEnabled: Boolean = false,
    val speed: SimSpeed = SimSpeed.WATCH,
    val quickPicksPerDraw: Int = 5,
    val realSchedule: Boolean = true,
    val drawsPerWeek: Int = 3,
    val powerballJackpot: Long = LotteryGame.POWERBALL.defaultJackpot,
    val megaMillionsJackpot: Long = LotteryGame.MEGA_MILLIONS.defaultJackpot,
    val superLottoJackpot: Long = LotteryGame.SUPERLOTTO_PLUS.defaultJackpot,
) {
    fun jackpot(game: LotteryGame): Long {
        return when (game) {
            LotteryGame.POWERBALL -> powerballJackpot
            LotteryGame.MEGA_MILLIONS -> megaMillionsJackpot
            LotteryGame.SUPERLOTTO_PLUS -> superLottoJackpot
        }
    }
}
