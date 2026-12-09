package com.lotterysimulator.engine

import com.lotterysimulator.domain.LotteryGame
import com.lotterysimulator.domain.MEGA_MILLIONS_ROLL_SEED
import com.lotterysimulator.domain.NO_PRIZE_TIER
import com.lotterysimulator.domain.PRIZE_TIER_COUNT
import com.lotterysimulator.domain.WinTarget
import com.lotterysimulator.domain.megaMillionsMultiplierSlot
import com.lotterysimulator.domain.nextMegaMillionsRoll
import com.lotterysimulator.domain.prizeTierIndex

class RunSession(
    val game: LotteryGame,
    val jackpot: Long,
    lines: Array<IntArray>,
    private val source: DrawSource,
    windowSize: Int = EngineConfig.DEFAULT_DRAW_WINDOW,
    lineIsQuickPick: BooleanArray = BooleanArray(lines.size) { false },
) {
    val lineCount: Int = lines.size
    private val lines = Array(lines.size) { index -> lines[index].copyOf() }
    private val quickPickFlags = BooleanArray(lines.size) { index ->
        if (index < lineIsQuickPick.size) lineIsQuickPick[index] else false
    }
    private val window = DrawWindow(windowSize)
    private val whites = IntArray(5)
    private val seen = BooleanArray(game.whiteMax + 1)
    private val tierWins = LongArray(PRIZE_TIER_COUNT)
    private val tierPayouts = LongArray(PRIZE_TIER_COUNT)
    private val costPerDraw = lineCount.toLong() * game.ticketPrice
    private var currentDrySpell = 0L
    private var multiplierState = MEGA_MILLIONS_ROLL_SEED
    private val lastWhites = IntArray(5)
    private var lastBonus = 0
    private var lastPayout = 0L
    private var lastTopTier = NO_PRIZE_TIER
    private var lastWinningLines = 0
    private val bestWins = Array(3) { BestWinSlot() }

    var drawCount: Long = 0L
        private set
    var spent: Long = 0L
        private set
    var totalPayout: Long = 0L
        private set
    var drawsWithAWin: Long = 0L
        private set
    var longestDrySpell: Long = 0L
        private set

    val windowSize: Int get() = window.size

    init {
        require(jackpot >= 0L)
        require(lineCount > 0) { "A run needs at least one line." }
        for (line in this.lines) {
            require(line.size == 6) { "A line is five white balls and one bonus ball." }
            require(line[5] in 1..game.bonusMax)
            val uniqueWhites = HashSet<Int>(5)
            for (index in 0 until 5) {
                val ball = line[index]
                require(ball in 1..game.whiteMax)
                require(uniqueWhites.add(ball)) { "White balls must be distinct." }
            }
        }
    }

    fun execute(count: Long) {
        require(count >= 0L)
        var remaining = count
        while (remaining > 0L) {
            playOneDraw()
            remaining -= 1L
        }
    }

    /** Zero-allocation check for whether [target] has been reached. */
    fun hasReachedTarget(target: WinTarget): Boolean {
        return when (target) {
            WinTarget.JACKPOT -> tierWins[0] > 0L
            WinTarget.MATCH_5_OR_BETTER -> tierWins[0] > 0L || tierWins[1] > 0L
            WinTarget.ANY_PRIZE -> drawsWithAWin > 0L
        }
    }

    fun totals(): RunTotals {
        return RunTotals(
            game = game,
            jackpot = jackpot,
            drawCount = drawCount,
            spent = spent,
            totalPayout = totalPayout,
            tierWins = tierWins.toList(),
            tierPayouts = tierPayouts.toList(),
            drawsWithAWin = drawsWithAWin,
            longestDrySpell = longestDrySpell,
        )
    }

    fun oldestBufferedDraw(): Long = window.oldestDrawNumber()

    fun newestBufferedDraw(): Long = window.newestDrawNumber()

    fun recentPayouts(): LongArray = window.recentPayouts()

    fun recentDraws(): List<RecordedDraw> = window.snapshot()

    fun bestWins(): List<RecordedDraw> {
        return bestWins
            .filter { it.payout >= 0L }
            .sortedWith(compareByDescending<BestWinSlot> { it.payout }.thenByDescending { it.drawNumber })
            .map { slot ->
                RecordedDraw(
                    drawNumber = slot.drawNumber,
                    whites = slot.whites.toList(),
                    bonus = slot.bonus,
                    payout = slot.payout,
                    topTier = slot.tier,
                    winningLineIndex = slot.winningLineIndex,
                    isQuickPick = slot.isQuickPick,
                    hasManualWin = slot.hasManualWin,
                    hasQuickPickWin = slot.hasQuickPickWin,
                )
            }
    }

    fun latestDraw(): DrawnResult? {
        if (drawCount == 0L) {
            return null
        }
        return DrawnResult(
            whites = lastWhites.toList(),
            bonus = lastBonus,
            payout = lastPayout,
            topTier = lastTopTier,
            winningLines = lastWinningLines,
        )
    }

    private fun playOneDraw() {
        val bonus = source.next(whites)
        for (index in 0 until 5) {
            seen[whites[index]] = true
        }
        var payout = 0L
        var topTier = PRIZE_TIER_COUNT
        var topLineIndex = -1
        var topLineQuickPick = false
        var hasManualWin = false
        var hasQuickPickWin = false
        var winningLines = 0
        for (lineIndex in lines.indices) {
            val line = lines[lineIndex]
            var matches = 0
            if (seen[line[0]]) matches += 1
            if (seen[line[1]]) matches += 1
            if (seen[line[2]]) matches += 1
            if (seen[line[3]]) matches += 1
            if (seen[line[4]]) matches += 1
            val tier = prizeTierIndex(matches, line[5] == bonus)
            if (tier != NO_PRIZE_TIER) {
                winningLines += 1
                val qp = quickPickFlags[lineIndex]
                if (qp) hasQuickPickWin = true else hasManualWin = true
                val prize = if (game == LotteryGame.MEGA_MILLIONS && tier != 0) {
                    game.payout(tier, jackpot, nextMultiplierSlot())
                } else {
                    game.payout(tier, jackpot)
                }
                payout += prize
                tierWins[tier] += 1L
                tierPayouts[tier] += prize
                if (tier < topTier) {
                    topTier = tier
                    topLineIndex = lineIndex
                    topLineQuickPick = qp
                }
            }
        }
        for (index in 0 until 5) {
            seen[whites[index]] = false
        }
        drawCount += 1L
        spent += costPerDraw
        totalPayout += payout
        if (payout > 0L) {
            drawsWithAWin += 1L
            currentDrySpell = 0L
        } else {
            currentDrySpell += 1L
            if (currentDrySpell > longestDrySpell) {
                longestDrySpell = currentDrySpell
            }
        }
        val recordedTier = if (topTier == PRIZE_TIER_COUNT) NO_PRIZE_TIER else topTier
        if (payout > 0L) {
            noteBestWin(payout, recordedTier, bonus, topLineIndex, topLineQuickPick, hasManualWin, hasQuickPickWin)
        }
        window.add(
            drawCount,
            whites,
            bonus,
            payout,
            recordedTier,
            topLineIndex,
            topLineQuickPick,
            hasManualWin,
            hasQuickPickWin,
        )
        for (index in 0 until 5) {
            lastWhites[index] = whites[index]
        }
        lastBonus = bonus
        lastPayout = payout
        lastTopTier = recordedTier
        lastWinningLines = winningLines
    }

    private fun noteBestWin(
        payout: Long,
        tier: Int,
        bonus: Int,
        winningLineIndex: Int,
        isQuickPick: Boolean,
        hasManualWin: Boolean,
        hasQuickPickWin: Boolean,
    ) {
        var replace = -1
        var lowestPayout = Long.MAX_VALUE
        var lowestIndex = 0
        for (index in bestWins.indices) {
            val slot = bestWins[index]
            if (slot.payout < 0L) {
                replace = index
                break
            }
            if (slot.payout < lowestPayout) {
                lowestPayout = slot.payout
                lowestIndex = index
            }
        }
        if (replace < 0) {
            val current = bestWins[lowestIndex]
            val better = payout > current.payout || (payout == current.payout && drawCount > current.drawNumber)
            if (!better) {
                return
            }
            replace = lowestIndex
        }
        val slot = bestWins[replace]
        slot.payout = payout
        slot.drawNumber = drawCount
        slot.tier = tier
        slot.bonus = bonus
        slot.winningLineIndex = winningLineIndex
        slot.isQuickPick = isQuickPick
        slot.hasManualWin = hasManualWin
        slot.hasQuickPickWin = hasQuickPickWin
        for (index in 0 until 5) {
            slot.whites[index] = whites[index]
        }
    }

    private fun nextMultiplierSlot(): Int {
        val slot = megaMillionsMultiplierSlot(multiplierState)
        multiplierState = nextMegaMillionsRoll(multiplierState)
        return slot
    }
}

private class BestWinSlot {
    var payout: Long = -1L
    var drawNumber: Long = 0L
    var tier: Int = NO_PRIZE_TIER
    val whites = IntArray(5)
    var bonus: Int = 0
    var winningLineIndex: Int = -1
    var isQuickPick: Boolean = false
    var hasManualWin: Boolean = false
    var hasQuickPickWin: Boolean = false
}

data class RecordedDraw(
    val drawNumber: Long,
    val whites: List<Int>,
    val bonus: Int,
    val payout: Long,
    val topTier: Int,
    val winningLineIndex: Int = -1,
    val isQuickPick: Boolean = false,
    val hasManualWin: Boolean = false,
    val hasQuickPickWin: Boolean = false,
)

data class DrawnResult(
    val whites: List<Int>,
    val bonus: Int,
    val payout: Long,
    val topTier: Int,
    val winningLines: Int,
)

data class RunTotals(
    val game: LotteryGame,
    val jackpot: Long,
    val drawCount: Long,
    val spent: Long,
    val totalPayout: Long,
    val tierWins: List<Long>,
    val tierPayouts: List<Long>,
    val drawsWithAWin: Long,
    val longestDrySpell: Long,
)
