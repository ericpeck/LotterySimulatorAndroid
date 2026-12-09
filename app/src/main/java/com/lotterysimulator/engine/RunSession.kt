package com.lotterysimulator.engine

import com.lotterysimulator.domain.LotteryGame
import com.lotterysimulator.domain.MEGA_MILLIONS_ROLL_SEED
import com.lotterysimulator.domain.NO_PRIZE_TIER
import com.lotterysimulator.domain.PRIZE_TIER_COUNT
import com.lotterysimulator.domain.TicketEntry
import com.lotterysimulator.domain.WinTarget
import com.lotterysimulator.domain.megaMillionsMultiplierSlot
import com.lotterysimulator.domain.nextMegaMillionsRoll
import com.lotterysimulator.domain.prizeTierIndex
import kotlin.math.roundToLong

class RunSession(
    val game: LotteryGame,
    val jackpot: Long,
    lines: Array<IntArray>,
    private val source: DrawSource,
    windowSize: Int = EngineConfig.DEFAULT_DRAW_WINDOW,
    lineIsQuickPick: BooleanArray = BooleanArray(lines.size) { false },
    val hallOfFameBudgetBytes: Int = EngineConfig.HALL_OF_FAME_BUDGET_BYTES,
    val hallOfFameCapacity: Int =
        (hallOfFameBudgetBytes / EngineConfig.BEST_WIN_SLOT_ESTIMATED_BYTES).coerceAtLeast(0),
    val fluctuatingJackpot: Boolean = false,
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

    // Min-heap of up to [hallOfFameCapacity] highest-payout wins across the entire run.
    // heap[0] is always the lowest-payout (and oldest on tie) win so O(1) rejection and
    // O(log N) in-place replacement keep hot-loop overhead minimal with bounded memory.
    private val hallOfFameHeap = arrayOfNulls<BestWinSlot>(hallOfFameCapacity.coerceAtLeast(0))
    private var hallOfFameSize = 0
    private val topThree = arrayOfNulls<BestWinSlot>(3)
    private var topThreeSize = 0

    // Zero-allocation doubling-stride sampler: holds 60..119 evenly spaced cumulative points
    // regardless of run length (1 draw to 300M+ draws).
    private val sampleCapacity = RunSnapshot.TARGET_CURVE_POINTS * 2
    private val sampleDraw = LongArray(sampleCapacity)
    private val sampleSpent = LongArray(sampleCapacity)
    private val sampleWon = LongArray(sampleCapacity)
    private var sampleCount = 0
    private var sampleStride = 1L
    private var nextSampleDraw = 1L

    // Exact draw number each of the 5 analysis milestones was first reached (-1 = not yet reached):
    // 0: Any win, 1: First $100+, 2: 4+bonus (or better), 3: Match 5 (or better), 4: Jackpot.
    private val firstReached = LongArray(RunSnapshot.MILESTONE_COUNT) { -1L }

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
    var currentJackpot: Long = jackpot
        private set

    val windowSize: Int get() = window.size
    val hallOfFameCount: Int get() = hallOfFameSize

    init {
        require(jackpot >= 0L)
        require(hallOfFameCapacity >= 0)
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
            finalJackpot = currentJackpot,
        )
    }

    fun oldestBufferedDraw(): Long = window.oldestDrawNumber()

    fun newestBufferedDraw(): Long = window.newestDrawNumber()

    fun recentPayouts(): LongArray = window.recentPayouts()

    fun recentDraws(): List<RecordedDraw> = window.snapshot()

    /** Winning draws from the rolling [DrawWindow], newest draw first. */
    fun recentWins(): List<RecordedDraw> {
        val snap = window.snapshot()
        val wins = ArrayList<RecordedDraw>()
        for (index in snap.lastIndex downTo 0) {
            val draw = snap[index]
            if (draw.payout > 0L) {
                wins.add(draw)
            }
        }
        return wins
    }

    /** Top 3 highest-payout wins across the entire run, directly from the hall of fame. */
    fun bestWins(): List<RecordedDraw> {
        if (topThreeSize == 0) {
            return emptyList()
        }
        val out = ArrayList<RecordedDraw>(topThreeSize)
        for (index in 0 until topThreeSize) {
            val slot = topThree[index] ?: continue
            out.add(slot.toRecordedDraw())
        }
        return out
    }

    /** All wins currently in the hall-of-fame buffer, sorted by payout descending (newest first on ties). */
    fun hallOfFameWins(): List<RecordedDraw> {
        if (hallOfFameSize == 0) {
            return emptyList()
        }
        val out = ArrayList<RecordedDraw>(hallOfFameSize)
        for (index in 0 until hallOfFameSize) {
            val slot = hallOfFameHeap[index] ?: continue
            out.add(slot.toRecordedDraw())
        }
        out.sortWith(compareByDescending<RecordedDraw> { it.payout }.thenByDescending { it.drawNumber })
        return out
    }

    /**
     * Merges the permanent hall-of-fame buffer with winning draws still in [DrawWindow],
     * deduplicated by drawNumber and sorted by payout descending (newest first on ties).
     */
    fun allRecordedWins(): List<RecordedDraw> {
        val seenDraws = HashSet<Long>(hallOfFameSize + 256)
        val merged = ArrayList<RecordedDraw>(hallOfFameSize + 256)
        for (index in 0 until hallOfFameSize) {
            val slot = hallOfFameHeap[index] ?: continue
            if (seenDraws.add(slot.drawNumber)) {
                merged.add(slot.toRecordedDraw())
            }
        }
        for (draw in window.snapshot()) {
            if (draw.payout > 0L && seenDraws.add(draw.drawNumber)) {
                merged.add(draw)
            }
        }
        merged.sortWith(compareByDescending<RecordedDraw> { it.payout }.thenByDescending { it.drawNumber })
        return merged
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

    /**
     * Builds a compact (~2–6 KB) immutable snapshot for Room persistence:
     * ~60 cumulative (spent, won) points, 10 tenth-of-run totals, 5 exact first-reached draws,
     * top 30 biggest wins from the hall of fame, big-win chart positions, and the ticket lines.
     */
    fun buildSnapshot(): RunSnapshot {
        val savedEntries = List(lines.size) { index ->
            TicketEntry(lines[index].copyOf(), quickPickFlags[index])
        }
        val rawDraws = ArrayList<Long>(sampleCount + 2)
        val rawSpent = ArrayList<Long>(sampleCount + 2)
        val rawWon = ArrayList<Long>(sampleCount + 2)
        rawDraws.add(0L)
        rawSpent.add(0L)
        rawWon.add(0L)
        for (i in 0 until sampleCount) {
            rawDraws.add(sampleDraw[i])
            rawSpent.add(sampleSpent[i])
            rawWon.add(sampleWon[i])
        }
        if (drawCount > 0L && rawDraws.last() != drawCount) {
            rawDraws.add(drawCount)
            rawSpent.add(spent)
            rawWon.add(totalPayout)
        }

        val curve = downsampleCurve(rawDraws, rawSpent, rawWon, RunSnapshot.TARGET_CURVE_POINTS)
        val tenths = computeTenthBuckets(rawDraws, rawWon, drawCount, totalPayout, RunSnapshot.TENTH_COUNT)
        val allHall = hallOfFameWins()
        val topWins = allHall.take(RunSnapshot.TOP_WINS_LIMIT)
        val tickThreshold = if (tierWins[0] > 0L) 1_000_000L else 100L
        val bigWinPositions = if (drawCount <= 0L) {
            emptyList()
        } else {
            allHall
                .asSequence()
                .filter { it.payout >= tickThreshold }
                .take(RunSnapshot.BIG_WIN_POSITIONS_LIMIT)
                .map { (it.drawNumber.toDouble() / drawCount.toDouble()).toFloat().coerceIn(0f, 1f) }
                .sorted()
                .toList()
        }
        return RunSnapshot(
            entries = savedEntries,
            curve = curve,
            tenths = tenths,
            firstReached = firstReached.toList(),
            topWins = topWins,
            bigWinPositions = bigWinPositions,
            finalJackpot = currentJackpot,
        )
    }

    private fun noteFirstReached(recordedTier: Int, drawPayout: Long) {
        if (firstReached[0] < 0L) firstReached[0] = drawCount
        if (firstReached[1] < 0L && drawPayout >= 100L) firstReached[1] = drawCount
        if (firstReached[2] < 0L && recordedTier in 0..2) firstReached[2] = drawCount
        if (firstReached[3] < 0L && recordedTier in 0..1) firstReached[3] = drawCount
        if (firstReached[4] < 0L && recordedTier == 0) firstReached[4] = drawCount
    }

    private fun recordCurveSample() {
        sampleDraw[sampleCount] = drawCount
        sampleSpent[sampleCount] = spent
        sampleWon[sampleCount] = totalPayout
        sampleCount += 1
        if (sampleCount == sampleCapacity) {
            val half = RunSnapshot.TARGET_CURVE_POINTS
            for (i in 0 until half) {
                val src = i * 2 + 1
                sampleDraw[i] = sampleDraw[src]
                sampleSpent[i] = sampleSpent[src]
                sampleWon[i] = sampleWon[src]
            }
            sampleCount = half
            sampleStride *= 2L
        }
        nextSampleDraw = sampleDraw[sampleCount - 1] + sampleStride
    }

    private fun downsampleCurve(
        draws: List<Long>,
        spents: List<Long>,
        wons: List<Long>,
        targetCount: Int,
    ): List<CurvePoint> {
        val n = draws.size
        if (n <= targetCount) {
            return List(n) { i -> CurvePoint(draws[i], spents[i], wons[i]) }
        }
        val out = ArrayList<CurvePoint>(targetCount)
        val last = n - 1
        for (i in 0 until targetCount) {
            val idx = ((i.toLong() * last) / (targetCount - 1)).toInt()
            out.add(CurvePoint(draws[idx], spents[idx], wons[idx]))
        }
        return out
    }

    private fun computeTenthBuckets(
        draws: List<Long>,
        wons: List<Long>,
        totalDraws: Long,
        finalWon: Long,
        buckets: Int,
    ): List<Long> {
        if (totalDraws <= 0L || draws.size < 2) {
            return List(buckets) { 0L }
        }
        fun cumulativeWonAt(targetDraw: Double): Long {
            if (targetDraw <= 0.0) return 0L
            if (targetDraw >= totalDraws.toDouble()) return finalWon
            var lo = 0
            var hi = draws.lastIndex
            while (lo + 1 < hi) {
                val mid = (lo + hi) ushr 1
                if (draws[mid].toDouble() <= targetDraw) lo = mid else hi = mid
            }
            val d0 = draws[lo].toDouble()
            val d1 = draws[hi].toDouble()
            if (d1 <= d0) return wons[hi]
            val t = ((targetDraw - d0) / (d1 - d0)).coerceIn(0.0, 1.0)
            return (wons[lo] + (wons[hi] - wons[lo]) * t).roundToLong()
        }
        val out = ArrayList<Long>(buckets)
        var prev = 0L
        for (i in 1..buckets) {
            val cum = if (i == buckets) finalWon else cumulativeWonAt(totalDraws.toDouble() * i / buckets)
            val clamped = cum.coerceIn(prev, finalWon)
            out.add(clamped - prev)
            prev = clamped
        }
        return out
    }

    private fun playOneDraw() {
        val bonus = source.next(whites)
        for (index in 0 until 5) {
            seen[whites[index]] = true
        }
        if (fluctuatingJackpot) {
            currentJackpot += costPerDraw
        }
        var payout = 0L
        var topTier = PRIZE_TIER_COUNT
        var topLineIndex = -1
        var topLineQuickPick = false
        var hasManualWin = false
        var hasQuickPickWin = false
        var winningLines = 0
        var jackpotHitThisDraw = false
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
                val activeJackpot = if (fluctuatingJackpot) currentJackpot else jackpot
                val prize = if (tier == 0) {
                    jackpotHitThisDraw = true
                    activeJackpot
                } else if (game == LotteryGame.MEGA_MILLIONS) {
                    game.payout(tier, activeJackpot, nextMultiplierSlot())
                } else {
                    game.payout(tier, activeJackpot)
                }
                if (fluctuatingJackpot && tier != 0) {
                    currentJackpot = (currentJackpot - prize).coerceAtLeast(0L)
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
        if (fluctuatingJackpot && jackpotHitThisDraw) {
            currentJackpot = jackpot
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
            noteFirstReached(recordedTier, payout)
            noteBestWin(payout, recordedTier, bonus, topLineIndex, topLineQuickPick, hasManualWin, hasQuickPickWin)
        }
        if (drawCount == nextSampleDraw) {
            recordCurveSample()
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
        if (hallOfFameCapacity == 0) {
            return
        }
        val slot: BestWinSlot
        if (hallOfFameSize < hallOfFameCapacity) {
            slot = BestWinSlot()
            writeSlot(slot, payout, tier, bonus, winningLineIndex, isQuickPick, hasManualWin, hasQuickPickWin)
            val insertIndex = hallOfFameSize
            hallOfFameHeap[insertIndex] = slot
            hallOfFameSize += 1
            siftUp(insertIndex)
        } else {
            val minSlot = hallOfFameHeap[0] ?: return
            if (!isBetter(payout, drawCount, minSlot)) {
                return
            }
            slot = minSlot
            writeSlot(slot, payout, tier, bonus, winningLineIndex, isQuickPick, hasManualWin, hasQuickPickWin)
            siftDown(0)
        }
        updateTopThree(slot)
    }

    private fun writeSlot(
        slot: BestWinSlot,
        payout: Long,
        tier: Int,
        bonus: Int,
        winningLineIndex: Int,
        isQuickPick: Boolean,
        hasManualWin: Boolean,
        hasQuickPickWin: Boolean,
    ) {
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

    private fun updateTopThree(candidate: BestWinSlot) {
        var existing = -1
        for (i in 0 until topThreeSize) {
            if (topThree[i] === candidate) {
                existing = i
                break
            }
        }
        if (existing < 0) {
            val limit = minOf(3, hallOfFameCapacity)
            if (topThreeSize < limit) {
                topThree[topThreeSize] = candidate
                topThreeSize += 1
            } else {
                val worst = topThree[topThreeSize - 1] ?: return
                if (!isBetter(candidate.payout, candidate.drawNumber, worst)) {
                    return
                }
                topThree[topThreeSize - 1] = candidate
            }
        }
        // Keep the 1..3 slots sorted descending by payout, then newest drawNumber.
        for (i in 1 until topThreeSize) {
            val item = topThree[i] ?: continue
            var j = i - 1
            while (j >= 0) {
                val prev = topThree[j] ?: break
                if (isBetter(item.payout, item.drawNumber, prev)) {
                    topThree[j + 1] = prev
                    j -= 1
                } else {
                    break
                }
            }
            topThree[j + 1] = item
        }
    }

    private fun siftUp(startIndex: Int) {
        var index = startIndex
        val moving = hallOfFameHeap[index] ?: return
        while (index > 0) {
            val parentIndex = (index - 1) ushr 1
            val parent = hallOfFameHeap[parentIndex] ?: break
            if (isWorse(moving, parent)) {
                hallOfFameHeap[index] = parent
                index = parentIndex
            } else {
                break
            }
        }
        hallOfFameHeap[index] = moving
    }

    private fun siftDown(startIndex: Int) {
        var index = startIndex
        val moving = hallOfFameHeap[index] ?: return
        val half = hallOfFameSize ushr 1
        while (index < half) {
            var childIndex = (index shl 1) + 1
            var child = hallOfFameHeap[childIndex] ?: break
            val rightIndex = childIndex + 1
            if (rightIndex < hallOfFameSize) {
                val right = hallOfFameHeap[rightIndex]
                if (right != null && isWorse(right, child)) {
                    childIndex = rightIndex
                    child = right
                }
            }
            if (!isWorse(child, moving)) {
                break
            }
            hallOfFameHeap[index] = child
            index = childIndex
        }
        hallOfFameHeap[index] = moving
    }

    private fun isBetter(payout: Long, drawNumber: Long, other: BestWinSlot): Boolean {
        return payout > other.payout || (payout == other.payout && drawNumber > other.drawNumber)
    }

    private fun isWorse(a: BestWinSlot, b: BestWinSlot): Boolean {
        return a.payout < b.payout || (a.payout == b.payout && a.drawNumber < b.drawNumber)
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

    fun toRecordedDraw(): RecordedDraw {
        return RecordedDraw(
            drawNumber = drawNumber,
            whites = whites.toList(),
            bonus = bonus,
            payout = payout,
            topTier = tier,
            winningLineIndex = winningLineIndex,
            isQuickPick = isQuickPick,
            hasManualWin = hasManualWin,
            hasQuickPickWin = hasQuickPickWin,
        )
    }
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
    val finalJackpot: Long = jackpot,
)
