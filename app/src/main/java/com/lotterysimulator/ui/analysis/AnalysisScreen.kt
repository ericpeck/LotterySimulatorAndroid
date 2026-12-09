package com.lotterysimulator.ui.analysis

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.lotterysimulator.domain.LotteryGame
import com.lotterysimulator.domain.overallOdds
import com.lotterysimulator.domain.tierOdds
import com.lotterysimulator.engine.CurvePoint
import com.lotterysimulator.engine.RecordedDraw
import com.lotterysimulator.engine.RunSnapshot
import com.lotterysimulator.engine.RunTotals
import com.lotterysimulator.ui.BackChevronButton
import com.lotterysimulator.ui.formatCount
import com.lotterysimulator.ui.formatMoney
import com.lotterysimulator.ui.tierLabel
import com.lotterysimulator.ui.theme.Accent
import com.lotterysimulator.ui.theme.Background
import com.lotterysimulator.ui.theme.Border
import com.lotterysimulator.ui.theme.Caption
import com.lotterysimulator.ui.theme.Ink
import com.lotterysimulator.ui.theme.InkMuted
import com.lotterysimulator.ui.theme.InkSecondary
import com.lotterysimulator.ui.theme.InlineNumber
import com.lotterysimulator.ui.theme.Loss
import com.lotterysimulator.ui.theme.Meta
import com.lotterysimulator.ui.theme.MetaLabel
import com.lotterysimulator.ui.theme.Raised
import com.lotterysimulator.ui.theme.ResultStat
import com.lotterysimulator.ui.theme.ScreenTitle
import com.lotterysimulator.ui.theme.SectionTitle
import com.lotterysimulator.ui.theme.SuperLottoBlue
import com.lotterysimulator.ui.theme.Surface
import com.lotterysimulator.ui.theme.Win
import java.util.Locale
import kotlin.math.abs
import kotlin.math.floor
import kotlin.math.log10
import kotlin.math.max
import kotlin.math.pow
import kotlin.math.roundToInt
import kotlin.math.roundToLong

private val SpentLineColor = Color(0xFFD5DAE5)
private val GapFillColor = Color(0x24FF9A9D)
private val GapChipColor = Color(0x4DFF9A9D)
private val GapPillBg = Color(0xE6141B2B)
private val GridLineColor = Color(0xFF26304A)
private val AxisLineColor = Color(0xFF34405E)
private val BarTrackFill = Color(0xFF1A2234)

@Composable
fun AnalysisScreen(
    totals: RunTotals,
    samples: List<Long>,
    snapshot: RunSnapshot? = null,
    hallOfFameWins: List<RecordedDraw> = snapshot?.topWins.orEmpty(),
    title: String? = null,
    onSeeTopWins: (() -> Unit)? = null,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val perYear = if (totals.game == LotteryGame.POWERBALL) 156.0 else 104.0
    val years = totals.drawCount / perYear
    val net = totals.totalPayout - totals.spent
    val cents = if (totals.spent == 0L) 0.0 else totals.totalPayout * 100.0 / totals.spent
    val denom = totals.drawCount * totals.game.ticketPrice
    val playsPerDraw = if (denom > 0L) (totals.spent / denom).coerceAtLeast(1L) else 1L
    val jackpotHit = totals.tierWins[0] > 0L
    val periodText = formatSpan(totals.drawCount, perYear)
    val subPrefix = if (jackpotHit) "Until jackpot · " else ""
    val milestones = buildMilestones(totals, playsPerDraw, perYear, hallOfFameWins, snapshot?.firstReached)
    val tenthBuckets = rememberTenthBuckets(snapshot, samples)

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(Background),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(68.dp)
                .padding(horizontal = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            BackChevronButton(onClick = onBack, contentDescription = "Back to saved runs")
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    title ?: "Run analysis",
                    color = Ink,
                    style = ScreenTitle.copy(fontSize = 22.sp),
                    maxLines = 1,
                )
                Text(
                    "$subPrefix${formatCount(totals.drawCount)} draws · $playsPerDraw ${if (playsPerDraw == 1L) "play" else "plays"} per draw",
                    color = InkSecondary,
                    style = Meta.copy(fontSize = 14.sp),
                    maxLines = 1,
                )
            }
        }
        Column(
            modifier = Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState())
                .padding(start = 16.dp, end = 16.dp, bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(16.dp))
                    .background(Surface)
                    .border(1.dp, Border, RoundedCornerShape(16.dp))
                    .padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.Bottom,
                ) {
                    Text("Money over time", color = Ink, style = SectionTitle.copy(fontSize = 20.sp))
                    Text("over $periodText", color = InkMuted, style = Meta.copy(fontSize = 14.sp))
                }
                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    LegendCard("Spent", formatMoney(totals.spent), Ink, SpentLineColor, false, Modifier.weight(1f))
                    LegendCard("Won back", formatMoney(totals.totalPayout), Win, Win, false, Modifier.weight(1f))
                    LegendCard("Gap", formatMoney(net), if (net < 0L) Loss else Win, GapChipColor, true, Modifier.weight(1f))
                }
                if (jackpotHit) {
                    Text(
                        "Won back includes the ${formatMoney(totals.jackpot)} jackpot value saved with this run. Changing Settings later won't change it.",
                        color = Accent,
                        style = Meta.copy(fontSize = 14.sp, lineHeight = 20.sp),
                    )
                }
                MoneyOverTimeChart(
                    totals = totals,
                    samples = samples,
                    curvePoints = snapshot?.curve.orEmpty(),
                    bigWinPositions = snapshot?.bigWinPositions.orEmpty(),
                    hallOfFameWins = hallOfFameWins,
                    perYear = perYear,
                    jackpotHit = jackpotHit,
                )
                Text(
                    if (jackpotHit) {
                        "You got back ${"%.1f".format(cents)}¢ of every dollar. Even counting the ${formatMoney(totals.jackpot)} jackpot, you finish ${formatMoney(abs(net))} ${if (net < 0L) "behind" else "ahead"} after $periodText."
                    } else {
                        "You got back ${"%.1f".format(cents)}¢ of every dollar. Spending climbs ${formatMoney(playsPerDraw * totals.game.ticketPrice)} every draw while winnings creep up, so the gap keeps growing."
                    },
                    color = InkSecondary,
                    style = Meta.copy(fontSize = 15.sp, lineHeight = 22.sp),
                )
            }

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(16.dp))
                    .background(Surface)
                    .border(1.dp, Border, RoundedCornerShape(16.dp))
                    .padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.Bottom,
                ) {
                    Text("How long each prize took", color = Ink, style = SectionTitle.copy(fontSize = 20.sp))
                    Text("log scale", color = InkMuted, style = Meta.copy(fontSize = 14.sp))
                }
                milestones.forEach { milestone ->
                    MilestoneRow(milestone)
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Text("1 draw", color = InkMuted, style = Caption.copy(fontSize = 12.sp))
                    Text("${formatCount(totals.drawCount)} draws", color = InkMuted, style = Caption.copy(fontSize = 12.sp))
                }
            }

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(16.dp))
                    .background(Surface)
                    .border(1.dp, Border, RoundedCornerShape(16.dp))
                    .padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Text("Won back in each tenth of the run", color = Ink, style = SectionTitle.copy(fontSize = 20.sp))
                if (tenthBuckets.isNotEmpty()) {
                    TenthBars(
                        sums = tenthBuckets,
                        draws = totals.drawCount,
                        playsPerDraw = playsPerDraw,
                        ticketPrice = totals.game.ticketPrice,
                        perYear = perYear,
                    )
                } else {
                    Text(
                        "Saved runs before snapshots store aggregate totals only. Total won back across ${formatCount(totals.drawCount)} draws: ${formatMoney(totals.totalPayout)}.",
                        color = InkSecondary,
                        style = Meta.copy(fontSize = 14.sp, lineHeight = 20.sp),
                    )
                }
            }

            if (hallOfFameWins.isNotEmpty()) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(16.dp))
                        .background(Surface)
                        .border(1.dp, Border, RoundedCornerShape(16.dp))
                        .padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text("Biggest wins", color = Ink, style = SectionTitle.copy(fontSize = 20.sp))
                        if (onSeeTopWins != null) {
                            Text(
                                "See all (${hallOfFameWins.size})",
                                color = Accent,
                                style = MetaLabel.copy(fontSize = 14.sp),
                                modifier = Modifier.clickable(onClick = onSeeTopWins),
                            )
                        }
                    }
                    hallOfFameWins.take(3).forEach { win ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Column {
                                Text(totals.game.tierLabel(win.topTier), color = Ink, style = MetaLabel.copy(fontSize = 15.sp))
                                Text(
                                    "Draw ${formatCount(win.drawNumber)} · ${if (win.isQuickPick) "Quick pick" else "My line"}",
                                    color = InkMuted,
                                    style = Meta.copy(fontSize = 13.sp),
                                )
                            }
                            Text(
                                formatMoney(win.payout),
                                color = if (win.payout >= 100L) Accent else Win,
                                style = InlineNumber.copy(fontSize = 18.sp),
                            )
                        }
                    }
                }
            }

            val lossPerYear = if (years > 0.0) ((totals.spent - totals.totalPayout) / years).roundToLong() else (totals.spent - totals.totalPayout)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                KeyStatCard("Back per $1 played", "${"%.1f".format(cents)}¢", Ink, Modifier.weight(1f))
                KeyStatCard(
                    "Loss per year",
                    if (lossPerYear > 0L) "≈ ${formatMoney(lossPerYear)}" else formatMoney(abs(lossPerYear)),
                    if (lossPerYear > 0L) Loss else Win,
                    Modifier.weight(1f),
                )
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                if (jackpotHit) {
                    KeyStatCard(
                        match5StatLabel(totals.game),
                        formatCount(totals.tierWins[1]),
                        Ink,
                        Modifier.weight(1f),
                    )
                    KeyStatCard("Jackpot value used", formatMoney(totals.jackpot), Accent, Modifier.weight(1f))
                } else {
                    KeyStatCard(
                        "Draws with a win",
                        "${formatCount(totals.drawsWithAWin)} of ${formatCount(totals.drawCount)}",
                        Ink,
                        Modifier.weight(1f),
                    )
                    KeyStatCard("Longest dry spell", "${formatCount(totals.longestDrySpell)} draws", Ink, Modifier.weight(1f))
                }
            }
        }
    }
}

private data class PrizeMilestone(
    val label: String,
    val detail: String,
    val reached: Boolean,
    val isJackpot: Boolean,
    val barFraction: Float,
)

private fun rememberTenthBuckets(snapshot: RunSnapshot?, samples: List<Long>): List<Long> {
    if (snapshot != null && snapshot.tenths.isNotEmpty()) {
        return snapshot.tenths
    }
    if (samples.isEmpty()) {
        return emptyList()
    }
    val tenths = 10
    val slice = (samples.size / tenths).coerceAtLeast(1)
    return List(tenths) { index ->
        val start = index * slice
        if (start >= samples.size) 0L else samples.drop(start).take(slice).sum()
    }
}

private fun buildMilestones(
    totals: RunTotals,
    playsPerDraw: Long,
    perYear: Double,
    hallOfFameWins: List<RecordedDraw> = emptyList(),
    savedFirstReached: List<Long>? = null,
): List<PrizeMilestone> {
    val game = totals.game
    val odds = game.tierOdds()
    val jackpotVal = totals.jackpot
    val tierPayoutAtSettings = List(9) { tier -> game.payout(tier, jackpotVal) }

    fun expectedDraws(probabilityPerPlay: Double): Long {
        val p = probabilityPerPlay.coerceIn(1e-12, 1.0)
        val drawP = 1.0 - (1.0 - p).pow(playsPerDraw.toDouble())
        return (1.0 / drawP).roundToLong().coerceAtLeast(1L)
    }

    val defs = listOf(
        Triple("Any win", 0..8, 1.0 / game.overallOdds()),
        Triple(
            "First $100",
            tierPayoutAtSettings.indices.filter { tierPayoutAtSettings[it] >= 100L },
            tierPayoutAtSettings.indices.filter { tierPayoutAtSettings[it] >= 100L }.sumOf { 1.0 / odds[it] },
        ),
        Triple(
            if (game == LotteryGame.POWERBALL) "First $50,000" else if (game == LotteryGame.MEGA_MILLIONS) "First $10,000" else "First 4 + Mega",
            0..2,
            (0..2).sumOf { 1.0 / odds[it] },
        ),
        Triple(
            if (game == LotteryGame.SUPERLOTTO_PLUS) "First Match 5" else "First $1,000,000",
            0..1,
            (0..1).sumOf { 1.0 / odds[it] },
        ),
        Triple("Jackpot", 0..0, 1.0 / odds[0]),
    )

    val maxLog = log10(totals.drawCount.toDouble() + 1.0).coerceAtLeast(1.0)
    return defs.mapIndexed { idx, (label, tiers, prob) ->
        val savedFirst = savedFirstReached?.getOrNull(idx)?.takeIf { it > 0L }
        val hits = tiers.sumOf { totals.tierWins[it] }
        val reached = savedFirst != null || hits > 0L
        val isJackpot = idx == 4
        if (reached) {
            val tierSet = tiers.toSet()
            val earliestRecorded = savedFirst ?: hallOfFameWins
                .asSequence()
                .filter { it.topTier in tierSet }
                .minOfOrNull { it.drawNumber }
            val drawPos = earliestRecorded ?: if (isJackpot) totals.drawCount else expectedDraws(prob).coerceAtMost(totals.drawCount.coerceAtLeast(1L))
            val fraction = if (isJackpot) {
                1f
            } else {
                (log10(drawPos.toDouble() + 1.0) / maxLog).toFloat().coerceIn(0.06f, 0.92f)
            }
            val detail = when {
                earliestRecorded != null -> "draw ${formatCount(earliestRecorded)} · ${formatSpan(earliestRecorded, perYear)}"
                isJackpot -> "draw ${formatCount(totals.drawCount)} · ${formatSpan(totals.drawCount, perYear)}"
                else -> "${formatCount(hits)} ${if (hits == 1L) "hit" else "hits"} in this run"
            }
            PrizeMilestone(label, detail, reached = true, isJackpot = isJackpot, barFraction = fraction)
        } else {
            val typical = expectedDraws(prob)
            PrizeMilestone(
                label = label,
                detail = "Not reached · usually ${formatSpan(typical, perYear)}",
                reached = false,
                isJackpot = isJackpot,
                barFraction = 0f,
            )
        }
    }
}

@Composable
private fun MilestoneRow(milestone: PrizeMilestone) {
    val detailColor = when {
        !milestone.reached -> InkMuted
        milestone.isJackpot -> Accent
        else -> Ink
    }
    Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(milestone.label, color = Ink, style = MetaLabel.copy(fontSize = 15.sp))
            Text(
                milestone.detail,
                color = detailColor,
                style = Meta.copy(fontSize = 14.sp),
                textAlign = TextAlign.End,
            )
        }
        Canvas(modifier = Modifier.fillMaxWidth().height(9.dp)) {
            if (!milestone.reached) {
                drawRoundRect(
                    color = AxisLineColor,
                    cornerRadius = CornerRadius(4.5.dp.toPx(), 4.5.dp.toPx()),
                    size = Size(size.width, size.height),
                    style = Stroke(
                        width = 1.dp.toPx(),
                        pathEffect = PathEffect.dashPathEffect(floatArrayOf(6f, 6f), 0f),
                    ),
                )
            } else {
                drawRoundRect(
                    color = BarTrackFill,
                    cornerRadius = CornerRadius(4.5.dp.toPx(), 4.5.dp.toPx()),
                    size = Size(size.width, size.height),
                )
                drawRoundRect(
                    color = if (milestone.isJackpot) Accent else SuperLottoBlue,
                    cornerRadius = CornerRadius(4.5.dp.toPx(), 4.5.dp.toPx()),
                    size = Size(size.width * milestone.barFraction.coerceIn(0.04f, 1f), size.height),
                )
            }
        }
    }
}

@Composable
private fun LegendCard(
    label: String,
    value: String,
    valueColor: Color,
    swatchColor: Color,
    boxSwatch: Boolean,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(12.dp))
            .background(Raised)
            .padding(horizontal = 10.dp, vertical = 9.dp),
        verticalArrangement = Arrangement.spacedBy(3.dp),
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Box(
                modifier = Modifier
                    .size(width = 12.dp, height = if (boxSwatch) 10.dp else 2.5.dp)
                    .clip(RoundedCornerShape(2.dp))
                    .background(swatchColor),
            )
            Text(label, color = InkSecondary, style = Caption.copy(fontSize = 13.sp), maxLines = 1)
        }
        Text(
            value,
            color = valueColor,
            style = InlineNumber.copy(fontSize = 18.sp),
            maxLines = 1,
            softWrap = false,
        )
    }
}

@Composable
private fun MoneyOverTimeChart(
    totals: RunTotals,
    samples: List<Long>,
    curvePoints: List<CurvePoint>,
    bigWinPositions: List<Float>,
    hallOfFameWins: List<RecordedDraw>,
    perYear: Double,
    jackpotHit: Boolean,
) {
    val maxY = max(totals.spent, totals.totalPayout).coerceAtLeast(1L)
    val t2 = niceRound(maxY * 0.8)
    val t1 = niceRound(maxY * 0.4)
    val net = totals.totalPayout - totals.spent
    val years = totals.drawCount / perYear
    val xTicks = listOf(0.0, 0.2, 0.4, 0.6, 0.8, 1.0).mapIndexed { idx, frac ->
        formatAxisTime(totals.drawCount, perYear, frac, idx == 5)
    }
    val xCaption = if (years < 1.0) {
        "Weeks played (${(perYear / 52.0).roundToLong()} draws a week)"
    } else {
        "Years played (${perYear.roundToLong()} draws a year)"
    }

    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth().height(180.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Column(
                modifier = Modifier.width(52.dp).fillMaxHeight(),
                verticalArrangement = Arrangement.SpaceBetween,
                horizontalAlignment = Alignment.End,
            ) {
                Text(formatAxisMoney(maxY), color = InkMuted, fontSize = 12.sp, maxLines = 1)
                Text(formatAxisMoney(t2), color = InkMuted, fontSize = 12.sp, maxLines = 1)
                Text(formatAxisMoney(t1), color = InkMuted, fontSize = 12.sp, maxLines = 1)
                Text("$0", color = InkMuted, fontSize = 12.sp, maxLines = 1)
            }
            BoxWithConstraints(modifier = Modifier.weight(1f).fillMaxHeight()) {
                val boxW = constraints.maxWidth.toFloat().coerceAtLeast(1f)
                val boxH = constraints.maxHeight.toFloat().coerceAtLeast(1f)
                val xAnchorFrac = 0.72f
                val spentAtAnchor = (totals.spent.toDouble() * xAnchorFrac) / maxY.toDouble()
                val wonAtAnchor = if (jackpotHit && totals.totalPayout > totals.jackpot) {
                    ((totals.totalPayout - totals.jackpot).toDouble() * xAnchorFrac) / maxY.toDouble()
                } else {
                    (totals.totalPayout.toDouble() * xAnchorFrac) / maxY.toDouble()
                }
                // Position the gap pill inside the shaded gap pocket, cleanly below the white Spent line.
                val midValueFrac = ((spentAtAnchor * 0.44 + wonAtAnchor * 0.56)).coerceIn(0.14, 0.78)
                val pillY = (boxH * (1.0 - midValueFrac)).roundToInt()
                    .coerceIn((boxH * 0.22f).roundToInt(), (boxH * 0.72f).roundToInt())
                val pillX = (boxW * 0.48f).roundToInt()

                Canvas(modifier = Modifier.fillMaxSize()) {
                    val left = 2.dp.toPx()
                    val right = size.width - 8.dp.toPx()
                    val top = 10.dp.toPx()
                    val bottom = size.height - 10.dp.toPx()
                    val chartW = (right - left).coerceAtLeast(1f)
                    val chartH = (bottom - top).coerceAtLeast(1f)

                    fun yFor(value: Double): Float = bottom - (value / maxY.toDouble()).toFloat().coerceIn(0f, 1f) * chartH

                    drawLine(AxisLineColor, Offset(left, bottom), Offset(right, bottom), 1.dp.toPx())
                    drawLine(AxisLineColor, Offset(left, top), Offset(left, bottom), 1.dp.toPx())
                    val dash = PathEffect.dashPathEffect(floatArrayOf(6f, 8f), 0f)
                    listOf(t1, t2).forEach { tickVal ->
                        val y = yFor(tickVal.toDouble())
                        drawLine(GridLineColor, Offset(left, y), Offset(right, y), 1.dp.toPx(), pathEffect = dash)
                    }

                    val wonPoints = if (curvePoints.size >= 2 && totals.drawCount > 0L) {
                        curvePoints.map { pt ->
                            val f = (pt.draw.toDouble() / totals.drawCount.toDouble()).toFloat().coerceIn(0f, 1f)
                            Offset(left + f * chartW, yFor(pt.won.toDouble()))
                        }
                    } else if (samples.size >= 2) {
                        var running = 0.0
                        val cumulative = samples.map { value ->
                            running += value
                            running
                        }
                        val scale = if (running > 0.0) totals.totalPayout.toDouble() / running else 0.0
                        List(cumulative.size) { index ->
                            val f = index.toFloat() / (cumulative.size - 1)
                            Offset(left + f * chartW, yFor(cumulative[index] * scale))
                        }
                    } else if (jackpotHit && totals.totalPayout > totals.jackpot) {
                        val preJackpot = (totals.totalPayout - totals.jackpot).toDouble()
                        listOf(
                            Offset(left, yFor(0.0)),
                            Offset(right - 2.dp.toPx(), yFor(preJackpot)),
                            Offset(right, yFor(totals.totalPayout.toDouble())),
                        )
                    } else {
                        listOf(
                            Offset(left, yFor(0.0)),
                            Offset(right, yFor(totals.totalPayout.toDouble())),
                        )
                    }

                    val spentStart = Offset(left, yFor(0.0))
                    val spentEnd = Offset(right, yFor(totals.spent.toDouble()))

                    val gapPath = Path().apply {
                        moveTo(spentStart.x, spentStart.y)
                        lineTo(spentEnd.x, spentEnd.y)
                        wonPoints.asReversed().forEach { pt -> lineTo(pt.x, pt.y) }
                        close()
                    }
                    drawPath(gapPath, GapFillColor)
                    drawLine(SpentLineColor, spentStart, spentEnd, 2.dp.toPx(), StrokeCap.Round)

                    val wonPath = Path().apply {
                        wonPoints.forEachIndexed { index, pt ->
                            if (index == 0) moveTo(pt.x, pt.y) else lineTo(pt.x, pt.y)
                        }
                    }
                    drawPath(wonPath, Win, style = Stroke(width = 2.5.dp.toPx(), cap = StrokeCap.Round))

                    drawCircle(SpentLineColor, radius = 3.5.dp.toPx(), center = spentEnd)
                    drawCircle(
                        color = if (jackpotHit) Accent else Win,
                        radius = if (jackpotHit) 5.dp.toPx() else 3.5.dp.toPx(),
                        center = wonPoints.last(),
                    )
                    val tickTop = bottom + 1.dp.toPx()
                    val tickBottom = (bottom + 9.dp.toPx()).coerceAtMost(size.height)
                    if (bigWinPositions.isNotEmpty()) {
                        for (frac in bigWinPositions) {
                            val x = left + frac.coerceIn(0f, 1f) * chartW
                            drawLine(Accent, Offset(x, tickTop), Offset(x, tickBottom), 1.5.dp.toPx())
                        }
                    } else if (hallOfFameWins.isNotEmpty() && totals.drawCount > 0L) {
                        val tickThreshold = if (jackpotHit) 1_000_000L else 100L
                        var plotted = 0
                        for (win in hallOfFameWins) {
                            if (win.payout < tickThreshold) continue
                            val frac = (win.drawNumber.toDouble() / totals.drawCount.toDouble()).toFloat().coerceIn(0f, 1f)
                            val x = left + frac * chartW
                            drawLine(Accent, Offset(x, tickTop), Offset(x, tickBottom), 1.5.dp.toPx())
                            plotted += 1
                            if (plotted >= 120) break
                        }
                    }
                }

                Box(
                    modifier = Modifier
                        .offset { IntOffset(pillX, pillY) }
                        .clip(RoundedCornerShape(10.dp))
                        .background(GapPillBg)
                        .border(1.dp, Border, RoundedCornerShape(10.dp))
                        .padding(horizontal = 8.dp, vertical = 3.dp),
                ) {
                    Text(
                        formatMoney(net),
                        color = if (net < 0L) Loss else Win,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        softWrap = false,
                    )
                }
            }
        }
        Row(
            modifier = Modifier.fillMaxWidth().padding(start = 58.dp, end = 4.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            xTicks.forEach { label ->
                Text(label, color = InkMuted, fontSize = 12.sp, maxLines = 1)
            }
        }
        Row(
            modifier = Modifier.fillMaxWidth().padding(start = 58.dp, end = 2.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(xCaption, color = InkSecondary, fontSize = 13.sp)
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(5.dp),
            ) {
                Box(modifier = Modifier.size(width = 2.5.dp, height = 10.dp).background(Accent))
                Text(
                    if (jackpotHit) "$1M wins" else "$100+ wins",
                    color = InkSecondary,
                    fontSize = 13.sp,
                )
            }
        }
    }
}

@Composable
private fun TenthBars(
    sums: List<Long>,
    draws: Long,
    playsPerDraw: Long,
    ticketPrice: Long,
    perYear: Double,
) {
    val peak = sums.maxOrNull()?.coerceAtLeast(1L) ?: 1L
    val peakIndex = sums.indexOf(sums.maxOrNull() ?: 0L)
    Row(
        modifier = Modifier.fillMaxWidth().height(126.dp),
        horizontalArrangement = Arrangement.spacedBy(4.dp),
        verticalAlignment = Alignment.Bottom,
    ) {
        sums.forEachIndexed { index, sum ->
            val isPeak = index == peakIndex && sum > 0L
            val fraction = if (sum == 0L) 0.02f else (sum.toFloat() / peak.toFloat()).coerceIn(0.05f, 1f)
            Column(
                modifier = Modifier.weight(1f).fillMaxHeight(),
                verticalArrangement = Arrangement.Bottom,
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Text(
                    formatBarLabel(sum),
                    color = if (isPeak) Accent else InkSecondary,
                    fontSize = 11.sp,
                    maxLines = 1,
                )
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height((92f * fraction).dp)
                        .clip(RoundedCornerShape(topStart = 3.dp, topEnd = 3.dp))
                        .background(if (isPeak) Accent else SuperLottoBlue),
                )
            }
        }
    }
    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        for (i in 1..10) {
            Text(
                i.toString(),
                color = InkMuted,
                fontSize = 12.sp,
                textAlign = TextAlign.Center,
                modifier = Modifier.weight(1f),
            )
        }
    }
    val perBar = (draws / 10L).coerceAtLeast(1L)
    val spentPerBar = perBar * playsPerDraw * ticketPrice
    Text(
        "Each bar covers ${formatCount(perBar)} draws (about ${formatSpan(perBar, perYear)}), with ${formatMoney(spentPerBar)} spent per bar.",
        color = InkSecondary,
        style = Meta.copy(fontSize = 14.sp, lineHeight = 20.sp),
    )
}

@Composable
private fun KeyStatCard(
    label: String,
    value: String,
    valueColor: Color,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(14.dp))
            .background(Surface)
            .border(1.dp, Border, RoundedCornerShape(14.dp))
            .padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Text(label, color = InkSecondary, style = Meta.copy(fontSize = 14.sp))
        Text(
            value,
            color = valueColor,
            style = ResultStat.copy(fontSize = 22.sp),
            maxLines = 1,
            softWrap = false,
        )
    }
}

private fun match5StatLabel(game: LotteryGame): String {
    return when (game) {
        LotteryGame.SUPERLOTTO_PLUS -> "Match 5 wins on the way"
        else -> "$1M wins on the way"
    }
}

private fun niceRound(value: Double): Long {
    if (value <= 1.0) return 1L
    val exp = 10.0.pow(floor(log10(value)))
    return ((value / exp).roundToLong() * exp).roundToLong().coerceAtLeast(1L)
}

private fun formatAxisMoney(amount: Long): String {
    return when {
        amount >= 1_000_000_000L -> String.format(Locale.US, "$%.2fB", amount / 1_000_000_000.0)
        amount >= 1_000_000L -> String.format(Locale.US, "$%.0fM", amount / 1_000_000.0)
        amount >= 1_000L -> {
            val k = (amount / 100.0).roundToLong() / 10.0
            if (k == k.toLong().toDouble()) "$${k.toLong()}K" else String.format(Locale.US, "$%.1fK", k)
        }
        else -> "$$amount"
    }
}

private fun formatBarLabel(amount: Long): String {
    return when {
        amount >= 1_000_000L -> "${(amount / 1_000_000.0).roundToLong()}M"
        amount >= 10_000L -> "${(amount / 1_000.0).roundToLong()}K"
        else -> "$${formatCount(amount)}"
    }
}

private fun formatAxisTime(draws: Long, perYear: Double, fraction: Double, isLast: Boolean): String {
    val years = draws / perYear
    if (years < 1.0) {
        val weeks = (draws / (perYear / 52.0) * fraction).roundToLong()
        return if (isLast) "${weeks} wks" else weeks.toString()
    }
    val y = years * fraction
    val text = when {
        y >= 1000.0 -> "${(y / 1000.0).roundToLong()}K"
        y >= 20.0 || y == y.roundToLong().toDouble() -> y.roundToLong().toString()
        else -> String.format(Locale.US, "%.1f", y)
    }
    return if (isLast) "$text yrs" else text
}

private fun formatSpan(draws: Long, perYear: Double): String {
    val years = draws / perYear
    return when {
        years >= 100.0 -> "${formatCount(years.roundToLong())} years"
        years >= 1.0 -> {
            val rounded = (years * 10.0).roundToLong() / 10.0
            if (rounded == 1.0) "1 year" else "${"%.1f".format(rounded)} years"
        }
        else -> {
            val weeks = draws / (perYear / 52.0)
            if (weeks >= 1.5) "${weeks.roundToLong()} weeks" else "the first week"
        }
    }
}
