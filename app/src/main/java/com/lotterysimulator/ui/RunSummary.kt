package com.lotterysimulator.ui

import com.lotterysimulator.data.runs.SavedRunEntity
import com.lotterysimulator.domain.LotteryGame
import com.lotterysimulator.engine.RunTotals

data class RunSummary(
    val game: LotteryGame,
    val jackpot: Long,
    val drawCount: Long,
    val spent: Long,
    val totalPayout: Long,
    val tierWins: List<Long>,
    val tierPayouts: List<Long>,
    val drawsWithAWin: Long,
    val longestDrySpell: Long,
    val savedName: String? = null,
)

fun RunTotals.toSummary(): RunSummary {
    return RunSummary(
        game = game,
        jackpot = jackpot,
        drawCount = drawCount,
        spent = spent,
        totalPayout = totalPayout,
        tierWins = tierWins,
        tierPayouts = tierPayouts,
        drawsWithAWin = drawsWithAWin,
        longestDrySpell = longestDrySpell,
    )
}

fun RunSummary.toTotals(): RunTotals {
    return RunTotals(
        game = game,
        jackpot = jackpot,
        drawCount = drawCount,
        spent = spent,
        totalPayout = totalPayout,
        tierWins = tierWins,
        tierPayouts = tierPayouts,
        drawsWithAWin = drawsWithAWin,
        longestDrySpell = longestDrySpell,
    )
}

fun SavedRunEntity.toSummary(): RunSummary {
    return RunSummary(
        game = LotteryGame.valueOf(game),
        jackpot = jackpotUsed,
        drawCount = drawCount,
        spent = spent,
        totalPayout = totalPayout,
        tierWins = listOf(
            winsJackpot,
            winsMatch5,
            winsMatch4Bonus,
            winsMatch4,
            winsMatch3Bonus,
            winsMatch3,
            winsMatch2Bonus,
            winsMatch1Bonus,
            winsBonusOnly,
        ),
        tierPayouts = listOf(
            payoutJackpot,
            payoutMatch5,
            payoutMatch4Bonus,
            payoutMatch4,
            payoutMatch3Bonus,
            payoutMatch3,
            payoutMatch2Bonus,
            payoutMatch1Bonus,
            payoutBonusOnly,
        ),
        drawsWithAWin = drawsWithAWin,
        longestDrySpell = longestDrySpell,
        savedName = name,
    )
}
