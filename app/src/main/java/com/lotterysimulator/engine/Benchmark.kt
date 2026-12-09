package com.lotterysimulator.engine

import com.lotterysimulator.domain.LotteryGame
import kotlin.random.Random

data class BenchmarkReport(
    val game: LotteryGame,
    val jackpot: Long,
    val draws: Long,
    val lineCount: Int,
    val elapsedNanos: Long,
    val heapBeforeBytes: Long,
    val heapAfterBytes: Long,
    val heapPeakBytes: Long,
    val windowCapacity: Int,
    val totals: RunTotals,
)

object Benchmark {
    const val SAMPLE_LINE_SEED = 20261208L

    fun session(game: LotteryGame, jackpot: Long, seed: Long = SAMPLE_LINE_SEED): RunSession {
        return RunSession(
            game = game,
            jackpot = jackpot,
            lines = arrayOf(sampleLine(game)),
            source = RandomDrawSource(game.whiteMax, game.bonusMax, Random(seed)),
        )
    }

    fun run(session: RunSession, draws: Long = EngineConfig.BENCHMARK_DRAWS): BenchmarkReport {
        System.gc()
        val before = heapUsedBytes()
        var peak = before
        val started = System.nanoTime()
        var remaining = draws
        val chunk = 100_000L
        while (remaining > 0L) {
            val step = if (remaining < chunk) remaining else chunk
            session.execute(step)
            val used = heapUsedBytes()
            if (used > peak) {
                peak = used
            }
            remaining -= step
        }
        val elapsed = System.nanoTime() - started
        val after = heapUsedBytes()
        if (after > peak) {
            peak = after
        }
        return BenchmarkReport(
            game = session.game,
            jackpot = session.jackpot,
            draws = draws,
            lineCount = session.lineCount,
            elapsedNanos = elapsed,
            heapBeforeBytes = before,
            heapAfterBytes = after,
            heapPeakBytes = peak,
            windowCapacity = EngineConfig.DEFAULT_DRAW_WINDOW,
            totals = session.totals(),
        )
    }

    private fun sampleLine(game: LotteryGame): IntArray {
        return when (game) {
            LotteryGame.POWERBALL -> intArrayOf(7, 19, 23, 41, 58, 11)
            LotteryGame.MEGA_MILLIONS -> intArrayOf(3, 14, 28, 45, 67, 18)
            LotteryGame.SUPERLOTTO_PLUS -> intArrayOf(4, 15, 22, 36, 44, 19)
        }
    }

    private fun heapUsedBytes(): Long {
        val runtime = Runtime.getRuntime()
        return runtime.totalMemory() - runtime.freeMemory()
    }
}
