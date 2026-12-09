package com.lotterysimulator

import com.lotterysimulator.data.runs.toEntity
import com.lotterysimulator.data.settings.RunLength
import com.lotterysimulator.data.settings.SimSpeed
import com.lotterysimulator.ui.run.LiveRunState
import com.lotterysimulator.ui.run.RunControl
import com.lotterysimulator.ui.run.SKIP_PUBLISH_INTERVAL_NANOS
import com.lotterysimulator.ui.run.liveBatchSize
import com.lotterysimulator.ui.run.shouldPublishBatch
import com.lotterysimulator.engine.singleDrawReveal
import com.lotterysimulator.data.settings.SimulatorSettings
import com.lotterysimulator.domain.LotteryGame
import com.lotterysimulator.domain.MEGA_MILLIONS_MEAN_MULTIPLIER
import com.lotterysimulator.domain.MEGA_MILLIONS_MULTIPLIERS
import com.lotterysimulator.domain.MEGA_MILLIONS_ROLL_SEED
import com.lotterysimulator.domain.duplicatePickMessage
import com.lotterysimulator.domain.TicketEntry
import com.lotterysimulator.domain.WinTarget
import com.lotterysimulator.domain.lineError
import com.lotterysimulator.domain.megaMillionsMultiplierSlot
import com.lotterysimulator.domain.ticketError
import com.lotterysimulator.domain.NO_PRIZE_TIER
import com.lotterysimulator.domain.SUPERLOTTO_JACKPOT_BASELINE
import com.lotterysimulator.domain.expectedValuePerPlay
import com.lotterysimulator.domain.overallOdds
import com.lotterysimulator.domain.prizeTierIndex
import com.lotterysimulator.domain.tierOdds
import com.lotterysimulator.engine.Benchmark
import com.lotterysimulator.engine.DrawSource
import com.lotterysimulator.engine.DrumBall
import com.lotterysimulator.engine.DrumSim
import com.lotterysimulator.engine.EngineConfig
import com.lotterysimulator.engine.RandomDrawSource
import com.lotterysimulator.engine.RecordedDraw
import com.lotterysimulator.engine.RunSession
import com.lotterysimulator.engine.RunSnapshot
import com.lotterysimulator.engine.RunSnapshotCodec
import com.lotterysimulator.engine.estimateJackpotHunt
import com.lotterysimulator.engine.ScriptedDrawSource
import com.lotterysimulator.ui.toSummary
import com.lotterysimulator.ui.settings.parseJackpotDollars
import com.lotterysimulator.ui.singledraw.GamePicksMap
import com.lotterysimulator.ui.singledraw.bowlShadowAlpha
import com.lotterysimulator.ui.singledraw.winningBalls
import com.lotterysimulator.ui.wins.WinSourceFilter
import com.lotterysimulator.ui.wins.buildWinRows
import com.lotterysimulator.ui.wins.highlightedWin
import kotlin.math.hypot
import kotlin.random.Random
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Assert.assertEquals
import org.junit.Test

class EngineTest {
    @Test
    fun prizeTiersMatchTheSharedTable() {
        assertEquals(0, prizeTierIndex(5, true))
        assertEquals(1, prizeTierIndex(5, false))
        assertEquals(2, prizeTierIndex(4, true))
        assertEquals(3, prizeTierIndex(4, false))
        assertEquals(4, prizeTierIndex(3, true))
        assertEquals(5, prizeTierIndex(3, false))
        assertEquals(6, prizeTierIndex(2, true))
        assertEquals(7, prizeTierIndex(1, true))
        assertEquals(8, prizeTierIndex(0, true))
        assertEquals(NO_PRIZE_TIER, prizeTierIndex(2, false))
        assertEquals(NO_PRIZE_TIER, prizeTierIndex(0, false))
    }

    @Test
    fun powerballUsesNationalSetPrizes() {
        val jackpot = 20_000_000L
        assertEquals(jackpot, LotteryGame.POWERBALL.payout(0, jackpot))
        assertEquals(1_000_000L, LotteryGame.POWERBALL.payout(1, jackpot))
        assertEquals(50_000L, LotteryGame.POWERBALL.payout(2, jackpot))
        assertEquals(100L, LotteryGame.POWERBALL.payout(3, jackpot))
        assertEquals(100L, LotteryGame.POWERBALL.payout(4, jackpot))
        assertEquals(7L, LotteryGame.POWERBALL.payout(5, jackpot))
        assertEquals(7L, LotteryGame.POWERBALL.payout(6, jackpot))
        assertEquals(4L, LotteryGame.POWERBALL.payout(7, jackpot))
        assertEquals(4L, LotteryGame.POWERBALL.payout(8, jackpot))
    }

    @Test
    fun superLottoScalesFromTheTwentyMillionBaseline() {
        val game = LotteryGame.SUPERLOTTO_PLUS
        assertEquals(15_537L, game.payout(1, SUPERLOTTO_JACKPOT_BASELINE))
        assertEquals(1_195L, game.payout(2, SUPERLOTTO_JACKPOT_BASELINE))
        assertEquals(104L, game.payout(3, SUPERLOTTO_JACKPOT_BASELINE))
        assertEquals(55L, game.payout(4, SUPERLOTTO_JACKPOT_BASELINE))
        assertEquals(11L, game.payout(5, SUPERLOTTO_JACKPOT_BASELINE))
        assertEquals(11L, game.payout(6, SUPERLOTTO_JACKPOT_BASELINE))
        assertEquals(2L, game.payout(7, SUPERLOTTO_JACKPOT_BASELINE))
        assertEquals(1L, game.payout(8, SUPERLOTTO_JACKPOT_BASELINE))
        assertEquals(31_074L, game.payout(1, 40_000_000L))
        assertEquals(5_437L, game.payout(1, 7_000_000L))
        assertEquals(36L, game.payout(3, 7_000_000L))
        assertEquals(1L, game.payout(8, 7_000_000L))
        assertEquals(7_000_000L, game.payout(0, 7_000_000L))
    }

    @Test
    fun sessionTotalsStayExactAfterTheWindowRolls() {
        val line = intArrayOf(1, 2, 3, 4, 5, 9)
        val winning = intArrayOf(1, 2, 3, 4, 5) to 9
        val losing = intArrayOf(10, 11, 12, 13, 14) to 8
        val session = RunSession(
            game = LotteryGame.POWERBALL,
            jackpot = 20_000_000L,
            lines = arrayOf(line),
            source = ScriptedDrawSource(listOf(winning, losing, winning, losing, winning)),
            windowSize = 3,
        )
        session.execute(5)
        assertEquals(5L, session.drawCount)
        assertEquals(10L, session.spent)
        assertEquals(60_000_000L, session.totalPayout)
        assertEquals(3, session.windowSize)
        assertEquals(3L, session.oldestBufferedDraw())
        assertEquals(5L, session.newestBufferedDraw())
        assertEquals(listOf(20_000_000L, 0L, 20_000_000L), session.recentPayouts().toList())
        val totals = session.totals()
        assertEquals(3L, totals.tierWins[0])
        assertEquals(60_000_000L, totals.tierPayouts[0])
        assertEquals(totals.totalPayout, totals.tierPayouts.sum())
    }

    @Test
    fun singleDrawReportsBallsBestTierAndKeepsRunningTotals() {
        val session = RunSession(
            game = LotteryGame.POWERBALL,
            jackpot = 20_000_000L,
            lines = arrayOf(
                intArrayOf(1, 2, 3, 4, 5, 9),
                intArrayOf(1, 2, 3, 4, 10, 8),
            ),
            source = ScriptedDrawSource(
                listOf(
                    intArrayOf(1, 2, 3, 4, 5) to 9,
                    intArrayOf(20, 21, 22, 23, 24) to 7,
                ),
            ),
        )
        assertEquals(null, session.latestDraw())
        session.execute(1)
        val first = session.latestDraw()
        assertEquals(listOf(1, 2, 3, 4, 5), first?.whites)
        assertEquals(9, first?.bonus)
        assertEquals(0, first?.topTier)
        assertEquals(20_000_100L, first?.payout)
        assertEquals(2, first?.winningLines)
        assertEquals(1L, session.drawCount)
        assertEquals(4L, session.spent)
        assertEquals(20_000_100L, session.totalPayout)
        assertEquals(1L, session.totals().tierWins[0])
        assertEquals(1L, session.totals().tierWins[3])
        session.execute(1)
        val second = session.latestDraw()
        assertEquals(listOf(20, 21, 22, 23, 24), second?.whites)
        assertEquals(7, second?.bonus)
        assertEquals(NO_PRIZE_TIER, second?.topTier)
        assertEquals(0L, second?.payout)
        assertEquals(2L, session.drawCount)
        assertEquals(8L, session.spent)
        assertEquals(20_000_100L, session.totalPayout)
        assertEquals(1L, session.drawsWithAWin)
    }

    @Test
    fun savedEntityKeepsAggregateCountersOnly() {
        val session = RunSession(
            game = LotteryGame.POWERBALL,
            jackpot = 20_000_000L,
            lines = arrayOf(intArrayOf(1, 2, 3, 4, 5, 6)),
            source = ScriptedDrawSource(listOf(intArrayOf(1, 2, 3, 10, 11) to 6)),
            windowSize = 2,
        )
        session.execute(1)
        val entity = session.totals().toEntity("test", 1L)
        assertEquals("POWERBALL", entity.game)
        assertEquals(1L, entity.drawCount)
        assertEquals(100L, entity.totalPayout)
        assertEquals(1L, entity.winsMatch3Bonus)
        assertEquals(100L, entity.payoutMatch3Bonus)
        assertEquals(0L, entity.winsJackpot)
    }

    @Test
    fun ticketNeedsACompleteLineAndTheDefaultRunStaysCapped() {
        val game = LotteryGame.POWERBALL
        assertEquals("Add at least one line.", emptyList<IntArray>().ticketError(game))
        val short = listOf(intArrayOf(1, 2, 3, 4, 5))
        assertEquals("Pick 1 Powerball.", short.ticketError(game))
        val ok = listOf(intArrayOf(1, 2, 3, 4, 5, 6))
        assertEquals(null, ok.ticketError(game))
        val settings = SimulatorSettings()
        assertEquals(1_000_000L, RunLength.ONE_MILLION.drawCount(game, settings))
        assertEquals(156L, RunLength.ONE_YEAR.drawCount(game, settings))
    }

    @Test
    fun untilWinStopsOnTheChosenTier() {
        val none = List(9) { 0L }
        val jackpot = listOf(1L, 0, 0, 0, 0, 0, 0, 0, 0)
        val match5 = listOf(0L, 1, 0, 0, 0, 0, 0, 0, 0)
        val small = listOf(0L, 0, 0, 0, 0, 0, 0, 0, 1)
        assertEquals(false, WinTarget.JACKPOT.reached(none))
        assertEquals(true, WinTarget.JACKPOT.reached(jackpot))
        assertEquals(false, WinTarget.JACKPOT.reached(match5))
        assertEquals(true, WinTarget.MATCH_5_OR_BETTER.reached(match5))
        assertEquals(true, WinTarget.MATCH_5_OR_BETTER.reached(jackpot))
        assertEquals(false, WinTarget.MATCH_5_OR_BETTER.reached(small))
        assertEquals(true, WinTarget.ANY_PRIZE.reached(small))
        assertEquals(false, WinTarget.ANY_PRIZE.reached(none))
    }

    @Test
    fun duplicatePickLinesAreRejected() {
        val first = listOf(1, 2, 3, 4, 5, 6)
        val sameSet = listOf(5, 4, 3, 2, 1, 6)
        val differentBonus = listOf(1, 2, 3, 4, 5, 7)
        assertEquals("That set is already picked", duplicatePickMessage(listOf(first), sameSet))
        assertEquals(null, duplicatePickMessage(listOf(first), differentBonus))
        assertEquals(null, duplicatePickMessage(listOf(first), sameSet, ignoreIndex = 0))
    }

    @Test
    fun liveRunBatchFollowsTheSpeed() {
        assertEquals(1L, liveBatchSize(SimSpeed.WATCH, 500L, skipping = false, chunk = 50_000L))
        assertEquals(100L, liveBatchSize(SimSpeed.FAST, 500L, skipping = false, chunk = 50_000L))
        assertEquals(50_000L, liveBatchSize(SimSpeed.MAX, 80_000L, skipping = false, chunk = 50_000L))
        assertEquals(40L, liveBatchSize(SimSpeed.FAST, 40L, skipping = false, chunk = 50_000L))
        assertEquals(50_000L, liveBatchSize(SimSpeed.WATCH, 90_000L, skipping = true, chunk = 50_000L))
    }

    @Test
    fun singleDrawRevealFollowsTheHandoffTiming() {
        val watch = singleDrawReveal(SimSpeed.WATCH, "Powerball")
        assertEquals(8, watch.size)
        assertEquals("Mixing the balls…", watch.first().status)
        assertEquals(0, watch.first().visibleWhites)
        assertEquals(3_000L, watch[1].delayBeforeMillis)
        assertEquals(5, watch.last().visibleWhites)
        assertEquals(true, watch.last().showBonus)
        assertEquals(true, watch.last().complete)
        assertEquals(9_000L, watch.sumOf { it.delayBeforeMillis })
        val fast = singleDrawReveal(SimSpeed.FAST, "Mega")
        assertEquals(900L, fast.sumOf { it.delayBeforeMillis })
        assertEquals("And the Mega is…", fast[6].status)
        val max = singleDrawReveal(SimSpeed.MAX, "Mega")
        assertEquals(1, max.size)
        assertEquals(5, max.single().visibleWhites)
        assertEquals(true, max.single().showBonus)
    }

    @Test
    fun powerballJackpotWarningUsesHalfAMillionDrawsPerSecond() {
        val estimate = estimateJackpotHunt(LotteryGame.POWERBALL, 1)
        assertEquals(292_201_338.0, estimate.draws, 1.0)
        assertEquals(584.4, estimate.seconds, 0.2)
        assertEquals(584_402_676.0, estimate.cost, 2.0)
    }

    @Test
    fun millionDrawBenchmarkStaysInsideTheWindow() {
        val session = Benchmark.session(LotteryGame.POWERBALL, 20_000_000L)
        val report = Benchmark.run(session, EngineConfig.BENCHMARK_DRAWS)
        assertEquals(EngineConfig.BENCHMARK_DRAWS, report.totals.drawCount)
        assertEquals(EngineConfig.DEFAULT_DRAW_WINDOW, session.windowSize)
        assertEquals(report.totals.drawCount - EngineConfig.DEFAULT_DRAW_WINDOW + 1, session.oldestBufferedDraw())
        assertEquals(report.totals.totalPayout, report.totals.tierPayouts.sum())
        assertEquals(report.draws * 2L, report.totals.spent)
        println(
            "benchmark draws=${report.draws} elapsedMs=${report.elapsedNanos / 1_000_000.0} " +
                "heapBefore=${report.heapBeforeBytes} heapAfter=${report.heapAfterBytes} " +
                "heapPeak=${report.heapPeakBytes} payout=${report.totals.totalPayout} " +
                "window=${session.windowSize}",
        )
    }

    @Test
    fun megaMillionsPaysTheDecember2026BasePrizes() {
        val game = LotteryGame.MEGA_MILLIONS
        val jackpot = 50_000_000L
        assertEquals(70, game.whiteMax)
        assertEquals(24, game.bonusMax)
        assertEquals(5L, game.ticketPrice)
        assertEquals(jackpot, game.defaultJackpot)
        assertEquals(jackpot, game.payout(0, jackpot))
        assertEquals(1_000_000L, game.payout(1, jackpot))
        assertEquals(10_000L, game.payout(2, jackpot))
        assertEquals(500L, game.payout(3, jackpot))
        assertEquals(200L, game.payout(4, jackpot))
        assertEquals(10L, game.payout(5, jackpot))
        assertEquals(10L, game.payout(6, jackpot))
        assertEquals(7L, game.payout(7, jackpot))
        assertEquals(5L, game.payout(8, jackpot))
        assertEquals(1_000_000L, game.payout(1, 400_000_000L))
        assertEquals(jackpot, game.payout(0, jackpot, 31))
        assertEquals(2_000_000L, game.payout(1, jackpot, 0))
        assertEquals(10_000_000L, game.payout(1, jackpot, 31))
        assertEquals(50_000L, game.payout(2, jackpot, 29))
        assertEquals(20L, game.payout(5, jackpot, 0))
        assertEquals(100L, game.payout(6, jackpot, 31))
        assertEquals(14L, game.payout(7, jackpot, 0))
        assertEquals(50L, game.payout(8, jackpot, 31))
        assertEquals(1_000_000L, LotteryGame.POWERBALL.payout(1, 20_000_000L, 31))
    }

    @Test
    fun megaMillionsMultiplierUsesTheWeightTable() {
        assertEquals(32, MEGA_MILLIONS_MULTIPLIERS.size)
        assertEquals(15, MEGA_MILLIONS_MULTIPLIERS.count { it == 2 })
        assertEquals(10, MEGA_MILLIONS_MULTIPLIERS.count { it == 3 })
        assertEquals(4, MEGA_MILLIONS_MULTIPLIERS.count { it == 4 })
        assertEquals(2, MEGA_MILLIONS_MULTIPLIERS.count { it == 5 })
        assertEquals(1, MEGA_MILLIONS_MULTIPLIERS.count { it == 10 })
        assertEquals(3.0, MEGA_MILLIONS_MULTIPLIERS.average(), 0.0)
        assertEquals(3.0, MEGA_MILLIONS_MEAN_MULTIPLIER, 0.0)
        assertEquals(23.1, LotteryGame.MEGA_MILLIONS.overallOdds(), 0.0)
        assertEquals(290_472_336.0, LotteryGame.MEGA_MILLIONS.tierOdds()[0], 0.0)
        assertEquals(35.0, LotteryGame.MEGA_MILLIONS.tierOdds()[8], 0.0)
        val bases = longArrayOf(50_000_000L, 1_000_000L, 10_000L, 500L, 200L, 10L, 10L, 7L, 5L)
        val odds = doubleArrayOf(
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
        var expected = 0.0
        for (index in bases.indices) {
            val prize = if (index == 0) bases[index].toDouble() else bases[index] * 3.0
            expected += prize / odds[index]
        }
        assertEquals(expected, LotteryGame.MEGA_MILLIONS.expectedValuePerPlay(50_000_000L), 1e-6)
    }

    @Test
    fun megaMillionsSessionMultipliesANonJackpotWin() {
        val line = intArrayOf(1, 2, 3, 4, 5, 9)
        val jackpotDraw = intArrayOf(1, 2, 3, 4, 5) to 9
        val matchFive = intArrayOf(1, 2, 3, 4, 5) to 8
        val session = RunSession(
            game = LotteryGame.MEGA_MILLIONS,
            jackpot = 50_000_000L,
            lines = arrayOf(line),
            source = ScriptedDrawSource(listOf(jackpotDraw, matchFive)),
        )
        session.execute(2)
        val multiplier = MEGA_MILLIONS_MULTIPLIERS[megaMillionsMultiplierSlot(MEGA_MILLIONS_ROLL_SEED)].toLong()
        val totals = session.totals()
        assertEquals(10L, session.spent)
        assertEquals(1L, totals.tierWins[0])
        assertEquals(50_000_000L, totals.tierPayouts[0])
        assertEquals(1L, totals.tierWins[1])
        assertEquals(1_000_000L * multiplier, totals.tierPayouts[1])
        assertEquals(50_000_000L + 1_000_000L * multiplier, session.totalPayout)
        assertEquals(session.totalPayout, totals.tierPayouts.sum())
    }

    @Test
    fun megaMillionsScheduleAndBonusNameFollowTheOfficialMatrix() {
        val estimate = estimateJackpotHunt(LotteryGame.MEGA_MILLIONS, 1)
        assertEquals(290_472_336.0, estimate.draws, 1.0)
        assertEquals(1_452_361_680.0, estimate.cost, 1.0)
        val settings = SimulatorSettings()
        assertEquals(50_000_000L, settings.megaMillionsJackpot)
        assertEquals(50_000_000L, settings.jackpot(LotteryGame.MEGA_MILLIONS))
        assertEquals(104L, RunLength.ONE_YEAR.drawCount(LotteryGame.MEGA_MILLIONS, settings))
        assertEquals(104L, RunLength.ONE_YEAR.drawCount(LotteryGame.SUPERLOTTO_PLUS, settings))
        assertEquals("Pick 1 Mega Ball.", lineError(LotteryGame.MEGA_MILLIONS, listOf(1, 2, 3, 4, 5), null))
        assertEquals("Pick 1 Mega Ball.", lineError(LotteryGame.MEGA_MILLIONS, listOf(1, 2, 3, 4, 5), 25))
        assertEquals("Pick 1 Mega.", lineError(LotteryGame.SUPERLOTTO_PLUS, listOf(1, 2, 3, 4, 5), null))
        val session = Benchmark.session(LotteryGame.MEGA_MILLIONS, 50_000_000L)
        session.execute(1)
        assertEquals(5L, session.spent)
    }

    @Test
    fun winningDrawHighlightsOnlyTheMatchedBalls() {
        val line = intArrayOf(7, 13, 37, 59, 67, 25)
        val draw = RecordedDraw(
            drawNumber = 19_974L,
            whites = listOf(7, 13, 37, 40, 50),
            bonus = 25,
            payout = 100L,
            topTier = 4,
        )
        val play = highlightedWin(draw, listOf(line))
        assertEquals(listOf(7, 13, 37, 59, 67), play.whites)
        assertEquals(listOf(true, true, true, false, false), play.whiteHits)
        assertEquals(25, play.bonus)
        assertTrue(play.bonusHit)
        val miss = highlightedWin(draw.copy(bonus = 9, topTier = 5), listOf(line))
        assertFalse(miss.bonusHit)
        assertEquals(listOf(true, true, true, false, false), miss.whiteHits)
    }

    @Test
    fun singleDrawHighlightsOnlyTheWinningCombination() {
        val drawn = setOf(7, 13, 37, 40, 50)
        val threePlusBonus = winningBalls(listOf(listOf(7, 13, 37, 59, 67, 25)), drawn, 25)
        assertEquals(setOf(7, 13, 37), threePlusBonus.whites)
        assertTrue(threePlusBonus.bonus)
        val fourWhites = winningBalls(listOf(listOf(7, 13, 37, 40, 1, 9)), drawn, 25)
        assertEquals(setOf(7, 13, 37, 40), fourWhites.whites)
        assertFalse(fourWhites.bonus)
        val noPrize = winningBalls(listOf(listOf(7, 13, 1, 2, 3, 9)), drawn, 25)
        assertTrue(noPrize.whites.isEmpty())
        assertFalse(noPrize.bonus)
    }

    @Test
    fun pausedLiveRunStatePreservesProgressAndResumes() {
        val line = intArrayOf(1, 2, 3, 4, 5, 6)
        val source = ScriptedDrawSource(
            listOf(
                intArrayOf(1, 2, 3, 40, 50) to 6,
                intArrayOf(10, 20, 30, 40, 50) to 9,
                intArrayOf(1, 2, 3, 4, 50) to 6,
                intArrayOf(11, 22, 33, 44, 55) to 7,
            ),
        )
        val state = LiveRunState(
            game = LotteryGame.POWERBALL,
            lines = listOf(line),
            jackpot = 20_000_000L,
            maxDraws = 4L,
            source = source,
        )
        state.started = true
        state.setSpeed(SimSpeed.FAST)
        state.session.execute(2L)
        state.syncFromSession()
        state.pause()

        val snapshot = state.snapshotWins()
        assertEquals(2L, state.stats.drawCount)
        assertEquals(2L, snapshot.totals.drawCount)
        assertEquals(1, snapshot.recentWins.size)
        assertEquals(1, snapshot.hallOfFame.size)
        assertEquals(listOf(10, 20, 30, 40, 50), state.lastDraw?.whites)
        assertEquals(9, state.lastDraw?.bonus)
        assertEquals(100L, state.stats.totalPayout)
        assertEquals(1, state.best.size)
        assertEquals(2L, state.remainingDraws())
        assertTrue(state.pausedUi)
        assertEquals(SimSpeed.FAST, state.runSpeed)

        // Simulating return from WinsScreen and tapping Resume:
        state.resumeFlag()
        state.session.execute(state.remainingDraws())
        state.syncFromSession()
        assertEquals(4L, state.stats.drawCount)
        assertEquals(0L, state.remainingDraws())
        assertEquals(50_100L, state.stats.totalPayout)
        assertEquals(2, state.best.size)
        assertEquals(50_000L, state.best[0].payout)
        assertEquals(100L, state.best[1].payout)
    }

    @Test
    fun bowlShadowOnlyRendersOnUnobstructedBottomBalls() {
        val r = DrumSim.WHITE_RADIUS
        val br = DrumSim.WHITE_BALL
        val limit = r - br - 1f
        val bottomBall = DrumBall(r, r + limit, 0f, 0f, 0f, 1, r, r + limit, 0f)
        val stackedAbove = DrumBall(r + 2f, r + limit - br * 2f, 0f, 0f, 0f, 2, r, r, 0f)
        val midAir = DrumBall(r, r * 0.7f, 0f, 0f, 0f, 3, r, r, 0f)
        val all = listOf(bottomBall, stackedAbove, midAir)

        assertTrue(bowlShadowAlpha(bottomBall, all, r, br) > 0.3f)
        assertEquals(0f, bowlShadowAlpha(stackedAbove, all, r, br), 0.0001f)
        assertEquals(0f, bowlShadowAlpha(midAir, all, r, br), 0.0001f)
    }

    @Test
    fun drumMixingResolvesBallCollisionsAndUsesUpdatedPhysics() {
        assertEquals(0.55f, DrumSim.GRAVITY, 0.001f)
        assertEquals(9.25f, DrumSim.SPEED_CAP, 0.001f)
        assertEquals(14, DrumSim.WHITE_COUNT)
        assertEquals(7, DrumSim.BONUS_COUNT)
        val drum = DrumSim.settled(DrumSim.WHITE_RADIUS, DrumSim.WHITE_BALL, 2, 69, Random(42))
        drum.balls[0].x = DrumSim.WHITE_RADIUS - 2f
        drum.balls[0].y = DrumSim.WHITE_RADIUS
        drum.balls[0].z = 0f
        drum.balls[0].vx = 3f
        drum.balls[0].vy = 0f
        drum.balls[0].vz = 0f
        drum.balls[1].x = DrumSim.WHITE_RADIUS + 2f
        drum.balls[1].y = DrumSim.WHITE_RADIUS
        drum.balls[1].z = 0f
        drum.balls[1].vx = -3f
        drum.balls[1].vy = 0f
        drum.balls[1].vz = 0f
        drum.setMixing(true)
        drum.step()
        val dx = drum.balls[1].x - drum.balls[0].x
        val dy = drum.balls[1].y - drum.balls[0].y
        val dz = drum.balls[1].z - drum.balls[0].z
        val separation3D = kotlin.math.sqrt(dx * dx + dy * dy + dz * dz)
        assertTrue(separation3D >= DrumSim.WHITE_BALL * 1.9f)
    }

    @Test
    fun singleDrawSelectionIsUniformAcrossFullRangeIndependentOfDrumBalls() {
        val source = RandomDrawSource(LotteryGame.POWERBALL.whiteMax, LotteryGame.POWERBALL.bonusMax, Random(1234))
        val whiteCounts = IntArray(70)
        val bonusCounts = IntArray(27)
        val out = IntArray(5)
        val draws = 50_000
        repeat(draws) {
            val bonus = source.next(out)
            assertEquals(5, out.toSet().size)
            for (w in out) {
                assertTrue(w in 1..69)
                whiteCounts[w] += 1
            }
            assertTrue(bonus in 1..26)
            bonusCounts[bonus] += 1
        }
        val expectedWhite = draws * 5.0 / 69.0
        for (n in 1..69) {
            assertTrue("White $n skewed: ${whiteCounts[n]}", whiteCounts[n] > expectedWhite * 0.85 && whiteCounts[n] < expectedWhite * 1.15)
        }
        val expectedBonus = draws / 26.0
        for (n in 1..26) {
            assertTrue("Bonus $n skewed: ${bonusCounts[n]}", bonusCounts[n] > expectedBonus * 0.85 && bonusCounts[n] < expectedBonus * 1.15)
        }
        // Refill always includes independently drawn winners in the cosmetic drum and take removes them.
        val drum = DrumSim.settled(DrumSim.WHITE_RADIUS, DrumSim.WHITE_BALL, DrumSim.WHITE_COUNT, 69, Random(7))
        val winners = listOf(1, 22, 45, 58, 69)
        drum.refill(69, winners)
        assertEquals(DrumSim.WHITE_COUNT, drum.balls.size)
        val shown = drum.balls.map { it.n }.toSet()
        assertTrue(winners.all { it in shown })
        winners.forEach { drum.take(it) }
        assertEquals(DrumSim.WHITE_COUNT - 5, drum.balls.size)
        assertTrue(drum.balls.none { it.n in winners })
    }

    @Test
    fun parseJackpotDollarsHandlesFormattingAndCaps() {
        assertEquals(20_000_000L, parseJackpotDollars("20,000,000"))
        assertEquals(500_000_000L, parseJackpotDollars("$500,000,000"))
        assertEquals(0L, parseJackpotDollars(""))
    }

    @Test
    fun winsScreenSeparatesMyLinesAndQuickPicksIncludingHundredPlus() {
        val manual = TicketEntry(intArrayOf(1, 2, 3, 4, 5, 6), isQuickPick = false)
        val quick = TicketEntry(intArrayOf(10, 20, 30, 40, 50, 12), isQuickPick = true)
        val entries = listOf(manual, quick)
        // Draw 1: manual hits 3 + PB ($100); Draw 2: quick pick hits 4 whites ($100); Draw 3: quick pick hits PB only ($4)
        val source = ScriptedDrawSource(
            listOf(
                intArrayOf(1, 2, 3, 60, 61) to 6,
                intArrayOf(10, 20, 30, 40, 62) to 9,
                intArrayOf(61, 62, 63, 64, 65) to 12,
            ),
        )
        val session = RunSession(
            game = LotteryGame.POWERBALL,
            jackpot = 20_000_000L,
            lines = entries.map { it.numbers }.toTypedArray(),
            source = source,
            lineIsQuickPick = booleanArrayOf(false, true),
        )
        session.execute(3L)
        val draws = session.recentDraws()
        assertFalse(draws[0].isQuickPick)
        assertTrue(draws[1].isQuickPick)
        assertTrue(draws[2].isQuickPick)

        val allHundred = buildWinRows(draws, entries, LotteryGame.POWERBALL, 20_000_000L, WinSourceFilter.ALL, minHundred = true)
        assertEquals(2, allHundred.size)
        assertEquals("Line 1", allHundred[0].sourceLabel)
        assertFalse(allHundred[0].isQuickPick)
        assertEquals("Quick pick", allHundred[1].sourceLabel)
        assertTrue(allHundred[1].isQuickPick)

        val myLinesAll = buildWinRows(draws, entries, LotteryGame.POWERBALL, 20_000_000L, WinSourceFilter.MY_LINES, minHundred = false)
        assertEquals(1, myLinesAll.size)
        assertEquals("Line 1", myLinesAll[0].sourceLabel)

        val quickAll = buildWinRows(draws, entries, LotteryGame.POWERBALL, 20_000_000L, WinSourceFilter.QUICK_PICKS, minHundred = false)
        assertEquals(2, quickAll.size)
        assertTrue(quickAll.all { it.isQuickPick && it.sourceLabel == "Quick pick" })

        val quickHundred = buildWinRows(draws, entries, LotteryGame.POWERBALL, 20_000_000L, WinSourceFilter.QUICK_PICKS, minHundred = true)
        assertEquals(1, quickHundred.size)
        assertEquals(2L, quickHundred[0].drawNumber)
    }

    @Test
    fun runControlGateAndSkipThrottleWorkWithoutBusyPolling() {
        // 1. Throttle during Skip to result until interval elapses or run finishes/hits target
        assertFalse(shouldPublishBatch(skipping = true, targetHit = false, remaining = 100_000L, elapsedSincePublishNanos = 50_000_000L))
        assertTrue(shouldPublishBatch(skipping = true, targetHit = false, remaining = 100_000L, elapsedSincePublishNanos = SKIP_PUBLISH_INTERVAL_NANOS))
        assertTrue(shouldPublishBatch(skipping = true, targetHit = true, remaining = 100_000L, elapsedSincePublishNanos = 0L))
        assertTrue(shouldPublishBatch(skipping = true, targetHit = false, remaining = 0L, elapsedSincePublishNanos = 0L))
        assertTrue(shouldPublishBatch(skipping = false, targetHit = false, remaining = 100_000L, elapsedSincePublishNanos = 0L))

        // 2. Suspending RunControl gate pauses on user pause or app backgrounding (even while skipping)
        assertTrue(RunControl().canProceed)
        assertFalse(RunControl(userPaused = true).canProceed)
        assertFalse(RunControl(backgroundPaused = true).canProceed)
        assertFalse(RunControl(backgroundPaused = true, skipping = true).canProceed)
        assertTrue(RunControl(userPaused = true, skipping = true).canProceed)
        assertTrue(RunControl(userPaused = true, backgroundPaused = true, stopped = true).canProceed)

        // 3. Backgrounding preserves user pause on foreground return
        val line = intArrayOf(1, 2, 3, 4, 5, 6)
        val state = LiveRunState(LotteryGame.POWERBALL, listOf(line), 20_000_000L, 1_000L)
        state.setBackgrounded(true)
        assertFalse(state.control.value.canProceed)
        state.setBackgrounded(false)
        assertTrue(state.control.value.canProceed)

        state.pause()
        state.setBackgrounded(true)
        state.setBackgrounded(false)
        assertFalse(state.control.value.canProceed)
        assertTrue(state.pausedUi)

        // 4. Zero-alloc hasReachedTarget matches WinTarget
        val hitSession = RunSession(
            LotteryGame.POWERBALL,
            20_000_000L,
            arrayOf(line),
            ScriptedDrawSource(listOf(intArrayOf(1, 2, 3, 4, 5) to 9)),
        )
        assertFalse(hitSession.hasReachedTarget(WinTarget.ANY_PRIZE))
        hitSession.execute(1L)
        assertTrue(hitSession.hasReachedTarget(WinTarget.ANY_PRIZE))
        assertTrue(hitSession.hasReachedTarget(WinTarget.MATCH_5_OR_BETTER))
        assertFalse(hitSession.hasReachedTarget(WinTarget.JACKPOT))
    }

    @Test
    fun singleDrawPreservesPicksPerGameAcrossSwitches() {
        val store = GamePicksMap()
        val pbPicks = store.picksFor(LotteryGame.POWERBALL)
        assertEquals(2, pbPicks.size)
        val customPb = listOf(3, 12, 24, 41, 68, 19)
        pbPicks.add(customPb)

        val mmPicks = store.picksFor(LotteryGame.MEGA_MILLIONS)
        assertEquals(2, mmPicks.size)
        val customMm = listOf(5, 18, 33, 52, 70, 24)
        mmPicks[0] = customMm

        val slPicks = store.picksFor(LotteryGame.SUPERLOTTO_PLUS)
        assertEquals(2, slPicks.size)
        slPicks.clear()

        // Returning to each game restores its exact lines without overwriting or re-seeding.
        val pbRestored = store.picksFor(LotteryGame.POWERBALL)
        assertEquals(3, pbRestored.size)
        assertEquals(customPb, pbRestored.last())

        val mmRestored = store.picksFor(LotteryGame.MEGA_MILLIONS)
        assertEquals(2, mmRestored.size)
        assertEquals(customMm, mmRestored[0])

        val slRestored = store.picksFor(LotteryGame.SUPERLOTTO_PLUS)
        assertTrue(slRestored.isEmpty())
    }

    @Test
    fun hallOfFamePreservesOldMatchFiveWinBeyondDrawWindowAndMatchesLiveTopWins() {
        val expectedCapacity = EngineConfig.HALL_OF_FAME_BUDGET_BYTES / EngineConfig.BEST_WIN_SLOT_ESTIMATED_BYTES
        assertEquals(10 * 1024 * 1024, EngineConfig.HALL_OF_FAME_BUDGET_BYTES)
        assertEquals(expectedCapacity, EngineConfig.DEFAULT_HALL_OF_FAME_CAPACITY)
        assertTrue(expectedCapacity > 120_000)

        val line = intArrayOf(5, 18, 33, 52, 67, 9)
        val entry = TicketEntry(line, isQuickPick = false)
        // Draw 1: Match 5 without Mega Ball (tier 1, $1M x multiplier = $2M-$10M)
        // Draws 2..10_050: losing draws, except Draw 10_020 hits 4 white balls (tier 3, $500 x multiplier)
        var drawIndex = 0
        val source = DrawSource { whitesOut ->
            drawIndex += 1
            when (drawIndex) {
                1 -> {
                    whitesOut[0] = 5; whitesOut[1] = 18; whitesOut[2] = 33; whitesOut[3] = 52; whitesOut[4] = 67
                    20 // Misses Mega Ball 9 -> Match 5 without Mega Ball
                }
                10_020 -> {
                    whitesOut[0] = 5; whitesOut[1] = 18; whitesOut[2] = 33; whitesOut[3] = 52; whitesOut[4] = 68
                    20 // 4 white balls
                }
                else -> {
                    whitesOut[0] = 1; whitesOut[1] = 2; whitesOut[2] = 3; whitesOut[3] = 4; whitesOut[4] = 6
                    21 // No prize
                }
            }
        }
        val state = LiveRunState(
            game = LotteryGame.MEGA_MILLIONS,
            lines = listOf(line),
            jackpot = 50_000_000L,
            maxDraws = 10_050L,
            source = source,
            lineIsQuickPick = booleanArrayOf(false),
        )
        assertEquals(expectedCapacity, state.session.hallOfFameCapacity)
        state.session.execute(10_050L)
        state.syncFromSession()

        // Confirm Draw 1 has rolled completely out of the 10,000-draw DrawWindow
        assertTrue(state.session.oldestBufferedDraw() > 1L)
        assertTrue(state.session.recentDraws().none { it.drawNumber == 1L })

        // LiveRunScreen "Biggest wins so far" has Draw 1 (Match 5) first and Draw 10_020 (4 whites) second
        val liveBest = state.best
        assertEquals(2, liveBest.size)
        assertEquals(1L, liveBest[0].drawNumber)
        assertEquals(1, liveBest[0].topTier)
        assertTrue(liveBest[0].payout >= 2_000_000L)
        assertEquals(10_020L, liveBest[1].drawNumber)
        assertEquals(3, liveBest[1].topTier)

        // WinsScreen "Biggest payout" mode uses hallOfFame (contains Match 5 Draw 1 and matches liveBest);
        // "Latest first" mode uses recentWins from DrawWindow (contains only recent Draw 10_020).
        val snapshot = state.snapshotWins()
        assertEquals(2, snapshot.hallOfFame.size)
        assertEquals(liveBest.map { it.drawNumber }, snapshot.hallOfFame.map { it.drawNumber })
        assertEquals(liveBest.map { it.payout }, snapshot.hallOfFame.map { it.payout })
        assertEquals(listOf(10_020L), snapshot.recentWins.map { it.drawNumber })

        val biggestRows = buildWinRows(
            draws = snapshot.hallOfFame,
            entries = listOf(entry),
            game = LotteryGame.MEGA_MILLIONS,
            jackpot = snapshot.totals.jackpot,
            sourceFilter = WinSourceFilter.ALL,
            minHundred = false,
        )
        assertEquals(2, biggestRows.size)
        assertEquals(1L, biggestRows[0].drawNumber)
        assertEquals(1, biggestRows[0].tier)
        assertEquals(liveBest[0].payout, biggestRows[0].payout)
        assertEquals(listOf(true, true, true, true, true), biggestRows[0].play.whiteHits)
        assertFalse(biggestRows[0].play.bonusHit)
        assertEquals(10_020L, biggestRows[1].drawNumber)
    }

    @Test
    fun hallOfFameEvictsLowestAndOldestWinsAtByteBudget() {
        val line = intArrayOf(1, 2, 3, 4, 5, 6)
        // Byte budget for exactly 3 slots: 3 * BEST_WIN_SLOT_ESTIMATED_BYTES
        val source = ScriptedDrawSource(
            listOf(
                intArrayOf(10, 20, 30, 40, 50) to 6, // d1: PB only ($4)
                intArrayOf(1, 2, 3, 40, 50) to 9,    // d2: 3 whites ($7)
                intArrayOf(1, 2, 3, 40, 50) to 6,    // d3: 3 + PB ($100)
                intArrayOf(1, 2, 3, 41, 51) to 9,    // d4: 3 whites ($7, newer than d2)
                intArrayOf(1, 2, 3, 4, 50) to 6,     // d5: 4 + PB ($50,000)
            ),
        )
        val session = RunSession(
            game = LotteryGame.POWERBALL,
            jackpot = 20_000_000L,
            lines = arrayOf(line),
            source = source,
            windowSize = 2,
            hallOfFameBudgetBytes = 3 * EngineConfig.BEST_WIN_SLOT_ESTIMATED_BYTES,
        )
        assertEquals(3, session.hallOfFameCapacity)
        session.execute(5L)
        assertEquals(3, session.hallOfFameCount)
        val top = session.hallOfFameWins()
        assertEquals(listOf(5L, 3L, 4L), top.map { it.drawNumber })
        assertEquals(listOf(50_000L, 100L, 7L), top.map { it.payout })
        // bestWins() matches hallOfFameWins() top 3 identically
        assertEquals(top, session.bestWins())
        // recentWins() returns newest winning draws from the 2-draw rolling window
        assertEquals(listOf(5L, 4L), session.recentWins().map { it.drawNumber })
        // allRecordedWins() merges and deduplicates without duplicate draw numbers
        assertEquals(listOf(5L, 3L, 4L), session.allRecordedWins().map { it.drawNumber })
    }

    @Test
    fun runSnapshotRoundTripsAccuratelyWithinCompactBudgetForLargeRun() {
        val manualLine = intArrayOf(7, 19, 23, 41, 58, 11)
        val quickLine = intArrayOf(3, 12, 27, 35, 66, 4)
        var drawNum = 0
        // 12,000 draws (> 10,000 DrawWindow) with known milestones and random draws in between:
        // Draw 1: manualLine hits Match 5 without PB ($1,000,000) -> rolls out of 10,000 DrawWindow!
        // Draw 500: quickLine hits 4 + PB ($50,000)
        // Draw 1_200: manualLine hits 3 + PB ($100)
        // Remaining draws: uniform random draws over full Powerball range.
        val rng = Random(2026)
        val randSource = RandomDrawSource(LotteryGame.POWERBALL.whiteMax, LotteryGame.POWERBALL.bonusMax, rng)
        val source = DrawSource { whitesOut ->
            drawNum += 1
            when (drawNum) {
                1 -> {
                    whitesOut[0] = 7; whitesOut[1] = 19; whitesOut[2] = 23; whitesOut[3] = 41; whitesOut[4] = 58
                    20 // Match 5 ($1M) on manualLine
                }
                500 -> {
                    whitesOut[0] = 3; whitesOut[1] = 12; whitesOut[2] = 27; whitesOut[3] = 35; whitesOut[4] = 69
                    4 // 4 + PB ($50K) on quickLine
                }
                1_200 -> {
                    whitesOut[0] = 7; whitesOut[1] = 19; whitesOut[2] = 23; whitesOut[3] = 68; whitesOut[4] = 69
                    11 // 3 + PB ($100) on manualLine
                }
                else -> randSource.next(whitesOut)
            }
        }
        val session = RunSession(
            game = LotteryGame.POWERBALL,
            jackpot = 20_000_000L,
            lines = arrayOf(manualLine, quickLine),
            source = source,
            lineIsQuickPick = booleanArrayOf(false, true),
        )
        session.execute(12_000L)
        val totals = session.totals()
        val snapshot = session.buildSnapshot()

        // Persist into SavedRunEntity and read back via toSummary() (exact Room round-trip codec).
        val entity = totals.toEntity("Dec 8, 2026 · 6:35 PM", 1_700_000_000_000L, snapshot)
        val encodedBytes = entity.snapshotBlob.toByteArray(Charsets.UTF_8).size
        assertTrue("Snapshot exceeded 6 KB budget: $encodedBytes bytes", encodedBytes in 500..6_144)

        val restoredSummary = entity.toSummary()
        val restored = restoredSummary.snapshot
        assertTrue(restored != null)
        restored!!

        // 1. Ticket lines & manual/quick-pick flags preserved accurately
        assertEquals(2, restored.entries.size)
        assertEquals(manualLine.toList(), restored.entries[0].numbers.toList())
        assertFalse(restored.entries[0].isQuickPick)
        assertEquals(quickLine.toList(), restored.entries[1].numbers.toList())
        assertTrue(restored.entries[1].isQuickPick)

        // 2. ~60 cumulative (spent, won) curve points starting at (0,0,0) and ending at exact run totals
        assertEquals(RunSnapshot.TARGET_CURVE_POINTS, restored.curve.size)
        assertEquals(0L, restored.curve.first().draw)
        assertEquals(0L, restored.curve.first().spent)
        assertEquals(0L, restored.curve.first().won)
        assertEquals(12_000L, restored.curve.last().draw)
        assertEquals(totals.spent, restored.curve.last().spent)
        assertEquals(totals.totalPayout, restored.curve.last().won)

        // 3. 10 tenth-of-run buckets summing exactly to totalPayout
        assertEquals(RunSnapshot.TENTH_COUNT, restored.tenths.size)
        assertEquals(totals.totalPayout, restored.tenths.sum())
        assertTrue(restored.tenths[0] >= 1_050_000L) // First tenth (draws 1..1200) includes $1M + $50K + $100

        // 4. Exact 5 first-reached prize draw numbers
        assertEquals(5, restored.firstReached.size)
        assertEquals(1L, restored.firstReached[0]) // Any win hit on draw 1
        assertEquals(1L, restored.firstReached[1]) // $100+ hit on draw 1
        assertEquals(1L, restored.firstReached[2]) // 4+PB or better hit on draw 1
        assertEquals(1L, restored.firstReached[3]) // Match 5 or better hit on draw 1
        assertEquals(-1L, restored.firstReached[4]) // Jackpot not reached

        // 5. Top 30 biggest wins preserved from hall of fame (including Draw 1 beyond 10k DrawWindow!)
        assertEquals(RunSnapshot.TOP_WINS_LIMIT, restored.topWins.size)
        assertEquals(1L, restored.topWins[0].drawNumber)
        assertEquals(1_000_000L, restored.topWins[0].payout)
        assertEquals(1, restored.topWins[0].topTier)
        assertFalse(restored.topWins[0].isQuickPick)
        assertEquals(500L, restored.topWins[1].drawNumber)
        assertEquals(50_000L, restored.topWins[1].payout)
        assertEquals(2, restored.topWins[1].topTier)
        assertTrue(restored.topWins[1].isQuickPick)

        // 6. Big-win chart X-positions preserved in [0..1]
        assertTrue(restored.bigWinPositions.isNotEmpty())
        assertTrue(restored.bigWinPositions.all { it in 0f..1f })

        // 7. Backward compatibility: legacy v1 rows with empty snapshotBlob decode safely to null
        val legacy = totals.toEntity("Legacy run", 1L, snapshot = null).toSummary()
        assertEquals(null, legacy.snapshot)
        assertEquals(null, RunSnapshotCodec.decode("corrupt|data"))
    }

    @Test
    fun fluctuatingJackpotTracksContributionsPayoutsResetsAndFinalSummary() {
        val line = intArrayOf(1, 2, 3, 4, 5, 9)
        // Powerball: $2/play, starting jackpot $20,000,000
        // Draw 1: no prize -> +$2 => $20,000,002
        // Draw 2: 3 + PB ($100) -> +$2 - $100 => $19,999,904
        // Draw 3: Jackpot hit! -> +$2 => $19,999,906 paid out in full, then resets to $20,000,000
        // Draw 4: no prize -> +$2 => $20,000,002
        val source = ScriptedDrawSource(
            listOf(
                intArrayOf(10, 20, 30, 40, 50) to 8, // Draw 1: miss
                intArrayOf(1, 2, 3, 40, 50) to 9,    // Draw 2: 3 + PB ($100)
                intArrayOf(1, 2, 3, 4, 5) to 9,      // Draw 3: Jackpot!
                intArrayOf(10, 20, 30, 40, 50) to 8, // Draw 4: miss
            ),
        )
        val state = LiveRunState(
            game = LotteryGame.POWERBALL,
            lines = listOf(line),
            jackpot = LotteryGame.POWERBALL.defaultJackpot,
            maxDraws = 4L,
            source = source,
            fluctuatingJackpot = true,
        )
        // Initial displayed value matches starting jackpot
        assertEquals(20_000_000L, state.stats.currentJackpot)
        assertEquals(20_000_000L, state.session.currentJackpot)

        // Draw 1: ticket cost ($2) added to jackpot
        state.session.execute(1L)
        state.syncFromSession()
        assertEquals(20_000_002L, state.session.currentJackpot)
        assertEquals(20_000_002L, state.stats.currentJackpot)

        // Draw 2: +$2 contribution, -$100 non-jackpot payout
        state.session.execute(1L)
        state.syncFromSession()
        assertEquals(19_999_904L, state.session.currentJackpot)
        assertEquals(19_999_904L, state.stats.currentJackpot)
        assertEquals(100L, state.stats.totalPayout)

        // Draw 3: +$2 => $19,999,906 paid out in full to player, then resets to starting $20,000,000
        state.session.execute(1L)
        state.syncFromSession()
        assertEquals(19_999_906L + 100L, state.stats.totalPayout)
        assertEquals(19_999_906L, state.session.totals().tierPayouts[0])
        assertEquals(20_000_000L, state.session.currentJackpot)
        assertEquals(20_000_000L, state.stats.currentJackpot)

        // Draw 4: next cycle grows again by $2; final summary & saved snapshot preserve $20,000,002
        state.session.execute(1L)
        state.syncFromSession()
        assertEquals(20_000_002L, state.session.currentJackpot)
        assertEquals(20_000_002L, state.stats.currentJackpot)

        val totals = state.snapshotTotals()
        val snapshot = state.buildRunSnapshot()
        assertEquals(20_000_002L, totals.finalJackpot)
        assertEquals(20_000_002L, snapshot.finalJackpot)

        val summary = totals.toSummary(snapshot)
        assertEquals(20_000_002L, summary.finalJackpot)

        // Round-trip through SavedRunEntity also restores finalJackpot
        val restored = totals.toEntity("Fluctuating test", 1_700_000_000_000L, snapshot).toSummary()
        assertEquals(20_000_002L, restored.finalJackpot)
    }
}
