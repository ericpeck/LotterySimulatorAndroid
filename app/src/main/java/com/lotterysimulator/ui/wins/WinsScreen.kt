package com.lotterysimulator.ui.wins

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.lotterysimulator.domain.LotteryGame
import com.lotterysimulator.domain.NO_PRIZE_TIER
import com.lotterysimulator.domain.TicketEntry
import com.lotterysimulator.domain.prizeTierIndex
import com.lotterysimulator.engine.RecordedDraw
import com.lotterysimulator.engine.RunTotals
import com.lotterysimulator.ui.BackChevronButton
import com.lotterysimulator.ui.SecondaryButton
import com.lotterysimulator.ui.formatCount
import com.lotterysimulator.ui.formatMoney
import com.lotterysimulator.ui.theme.Accent
import com.lotterysimulator.ui.theme.Background
import com.lotterysimulator.ui.theme.Border
import com.lotterysimulator.ui.theme.BorderStrong
import com.lotterysimulator.ui.theme.Caption
import com.lotterysimulator.ui.theme.Ink
import com.lotterysimulator.ui.theme.InkMuted
import com.lotterysimulator.ui.theme.InkSecondary
import com.lotterysimulator.ui.theme.MegaMillionsGold
import com.lotterysimulator.ui.theme.Meta
import com.lotterysimulator.ui.theme.MetaLabel
import com.lotterysimulator.ui.theme.OnAccent
import com.lotterysimulator.ui.theme.PowerballRed
import com.lotterysimulator.ui.theme.ScreenTitle
import com.lotterysimulator.ui.theme.Segment
import com.lotterysimulator.ui.theme.SuperLottoBlue
import com.lotterysimulator.ui.theme.Surface
import com.lotterysimulator.ui.theme.Win
import com.lotterysimulator.ui.tierLabel

private enum class WinSort { BIGGEST, LATEST }

internal enum class WinSourceFilter { ALL, MY_LINES, QUICK_PICKS }

private val MissedBonusBorder = Color(0xFF4A2A33)

@Composable
fun WinsScreen(
    game: LotteryGame,
    hallOfFameDraws: List<RecordedDraw>,
    recentDraws: List<RecordedDraw>,
    totals: RunTotals,
    entries: List<TicketEntry>,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var sort by remember { mutableStateOf(WinSort.BIGGEST) }
    var minHundred by remember { mutableStateOf(false) }
    var sourceFilter by remember { mutableStateOf(WinSourceFilter.ALL) }
    var shown by remember { mutableIntStateOf(40) }

    val activeSource = if (sort == WinSort.BIGGEST) {
        hallOfFameDraws
    } else {
        recentDraws.ifEmpty { hallOfFameDraws }
    }

    val (myLineCount, quickPickCount) = remember(activeSource, entries, minHundred, game, totals.jackpot) {
        countWinSources(activeSource, entries, game, totals.jackpot, minHundred)
    }
    val rows = remember(activeSource, entries, sort, minHundred, sourceFilter, game, totals.jackpot) {
        val matched = buildWinRows(activeSource, entries, game, totals.jackpot, sourceFilter, minHundred)
        if (sort == WinSort.BIGGEST) {
            matched.sortedWith(compareByDescending<WinRow> { it.payout }.thenByDescending { it.drawNumber })
        } else {
            matched.sortedByDescending { it.drawNumber }
        }
    }

    val bonusColor = when (game) {
        LotteryGame.POWERBALL -> PowerballRed
        LotteryGame.MEGA_MILLIONS -> MegaMillionsGold
        LotteryGame.SUPERLOTTO_PLUS -> SuperLottoBlue
    }
    val bonusInk = if (game == LotteryGame.MEGA_MILLIONS) OnAccent else Ink

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(Background)
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            BackChevronButton(onClick = onBack, contentDescription = "Back")
            Column {
                Text("Winning draws", color = Ink, style = ScreenTitle)
                Text(
                    "${formatCount(totals.drawsWithAWin)} wins in ${formatCount(totals.drawCount)} draws · ${formatMoney(totals.totalPayout)} won",
                    color = InkSecondary,
                    style = Meta,
                )
            }
        }
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(24.dp))
                .background(Surface)
                .padding(4.dp),
            horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            SortChip("Biggest payout", sort == WinSort.BIGGEST, Modifier.weight(1f)) { sort = WinSort.BIGGEST }
            SortChip("Latest first", sort == WinSort.LATEST, Modifier.weight(1f)) { sort = WinSort.LATEST }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
            FilterChip(
                label = "All",
                selected = !minHundred && sourceFilter == WinSourceFilter.ALL,
                onClick = {
                    minHundred = false
                    sourceFilter = WinSourceFilter.ALL
                    shown = 40
                },
            )
            FilterChip(
                label = "$100+",
                selected = minHundred,
                onClick = {
                    minHundred = !minHundred
                    shown = 40
                },
            )
            FilterChip(
                label = "My lines",
                selected = sourceFilter == WinSourceFilter.MY_LINES,
                onClick = {
                    sourceFilter = if (sourceFilter == WinSourceFilter.MY_LINES) WinSourceFilter.ALL else WinSourceFilter.MY_LINES
                    shown = 40
                },
            )
            FilterChip(
                label = "Quick picks",
                selected = sourceFilter == WinSourceFilter.QUICK_PICKS,
                onClick = {
                    sourceFilter = if (sourceFilter == WinSourceFilter.QUICK_PICKS) WinSourceFilter.ALL else WinSourceFilter.QUICK_PICKS
                    shown = 40
                },
            )
        }
        Text(
            valPrefix(sort, minHundred) +
                "${formatCount(myLineCount.toLong())} My lines · ${formatCount(quickPickCount.toLong())} Quick picks",
            color = InkMuted,
            style = Caption,
        )
        rows.take(shown).forEach { row ->
            val play = row.play
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(16.dp))
                    .background(Surface)
                    .border(1.dp, Border, RoundedCornerShape(16.dp))
                    .padding(12.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp), modifier = Modifier.weight(1f)) {
                    play.whites.forEachIndexed { index, ball ->
                        MiniBall(
                            text = ball.toString(),
                            highlighted = play.whiteHits[index],
                            bonus = false,
                            bonusFill = bonusColor,
                            bonusInk = bonusInk,
                        )
                    }
                    MiniBall(
                        text = play.bonus.toString(),
                        highlighted = play.bonusHit,
                        bonus = true,
                        bonusFill = bonusColor,
                        bonusInk = bonusInk,
                    )
                }
                Column(horizontalAlignment = Alignment.End) {
                    Text(
                        formatMoney(row.payout),
                        color = if (row.tier <= 4 || row.payout >= 100L) Accent else Win,
                        style = MetaLabel,
                    )
                    Text(game.tierLabel(row.tier), color = InkSecondary, style = Caption, textAlign = TextAlign.End)
                    Text(
                        "Draw ${formatCount(row.drawNumber)} · ${row.sourceLabel}",
                        color = InkMuted,
                        style = Caption,
                        textAlign = TextAlign.End,
                    )
                }
            }
        }
        if (rows.isEmpty()) {
            val hasManual = entries.any { !it.isQuickPick }
            val hasQuickPick = entries.any { it.isQuickPick }
            Text(
                when {
                    sourceFilter == WinSourceFilter.QUICK_PICKS && !hasQuickPick ->
                        "This ticket has no quick-pick lines."
                    sourceFilter == WinSourceFilter.MY_LINES && !hasManual ->
                        "This ticket has no manually chosen lines."
                    else ->
                        "No winning draws match this filter."
                },
                color = InkSecondary,
                style = Meta,
            )
        } else if (shown < rows.size) {
            SecondaryButton(
                text = "Show more (${formatCount((rows.size - shown).toLong())} left)",
                onClick = { shown += 40 },
            )
        }
    }
}

@Composable
private fun FilterChip(label: String, selected: Boolean, onClick: () -> Unit) {
    Text(
        label,
        color = if (selected) OnAccent else Ink,
        style = MetaLabel,
        maxLines = 1,
        modifier = Modifier
            .clip(RoundedCornerShape(18.dp))
            .background(if (selected) Accent else Color.Transparent)
            .border(1.dp, if (selected) Accent else BorderStrong, RoundedCornerShape(18.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 8.dp),
    )
}

@Composable
private fun SortChip(label: String, selected: Boolean, modifier: Modifier, onClick: () -> Unit) {
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(20.dp))
            .background(if (selected) Segment else Color.Transparent)
            .clickable(onClick = onClick)
            .padding(vertical = 10.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(label, color = if (selected) Ink else InkSecondary, style = MetaLabel, maxLines = 1)
    }
}

@Composable
private fun MiniBall(
    text: String,
    highlighted: Boolean,
    bonus: Boolean,
    bonusFill: Color,
    bonusInk: Color,
) {
    val fill = when {
        highlighted && bonus -> bonusFill
        highlighted -> Ink
        else -> Color.Transparent
    }
    val ink = when {
        highlighted && bonus -> bonusInk
        highlighted -> Background
        else -> InkMuted
    }
    val borderColor = when {
        highlighted -> Color.Transparent
        bonus -> MissedBonusBorder
        else -> Border
    }
    Box(
        modifier = Modifier
            .size(28.dp)
            .clip(CircleShape)
            .background(fill)
            .border(1.dp, borderColor, CircleShape),
        contentAlignment = Alignment.Center,
    ) {
        Text(text, color = ink, style = Caption, maxLines = 1)
    }
}

private fun valPrefix(sort: WinSort, minHundred: Boolean): String {
    return when {
        sort == WinSort.BIGGEST && minHundred -> "Top $100+ wins: "
        sort == WinSort.BIGGEST -> "Top wins: "
        minHundred -> "Recent $100+ wins: "
        else -> "Latest wins: "
    }
}

private fun countWinSources(
    draws: List<RecordedDraw>,
    entries: List<TicketEntry>,
    game: LotteryGame,
    jackpot: Long,
    minHundred: Boolean,
): Pair<Int, Int> {
    var manual = 0
    var quick = 0
    if (entries.isEmpty()) {
        for (draw in draws) {
            if (draw.payout <= 0L) continue
            if (minHundred && draw.payout < 100L) continue
            if (draw.isQuickPick) quick += 1 else manual += 1
        }
        return manual to quick
    }
    for (draw in draws) {
        if (draw.payout <= 0L) continue
        val drawnWhites = draw.whites
        var bestManualTier = Int.MAX_VALUE
        var bestQuickTier = Int.MAX_VALUE
        for (index in entries.indices) {
            val entry = entries[index]
            val nums = entry.numbers
            if (nums.size < 6) continue
            var matches = 0
            for (k in 0 until 5) {
                val target = nums[k]
                if (drawnWhites[0] == target ||
                    drawnWhites[1] == target ||
                    drawnWhites[2] == target ||
                    drawnWhites[3] == target ||
                    drawnWhites[4] == target
                ) {
                    matches += 1
                }
            }
            val tier = prizeTierIndex(matches, nums[5] == draw.bonus)
            if (tier != NO_PRIZE_TIER) {
                if (entry.isQuickPick) {
                    if (tier < bestQuickTier) bestQuickTier = tier
                } else {
                    if (tier < bestManualTier) bestManualTier = tier
                }
            }
        }
        if (bestManualTier != Int.MAX_VALUE) {
            val isTop = bestManualTier == draw.topTier && !draw.isQuickPick
            val eff = if (isTop) draw.payout else game.payout(bestManualTier, jackpot)
            if (!minHundred || eff >= 100L) manual += 1
        }
        if (bestQuickTier != Int.MAX_VALUE) {
            val isTop = bestQuickTier == draw.topTier && draw.isQuickPick
            val eff = if (isTop) draw.payout else game.payout(bestQuickTier, jackpot)
            if (!minHundred || eff >= 100L) quick += 1
        }
    }
    return manual to quick
}

internal data class HighlightedWin(
    val whites: List<Int>,
    val whiteHits: List<Boolean>,
    val bonus: Int,
    val bonusHit: Boolean,
)

internal data class WinRow(
    val drawNumber: Long,
    val payout: Long,
    val tier: Int,
    val isQuickPick: Boolean,
    val sourceLabel: String,
    val play: HighlightedWin,
)

internal fun buildWinRows(
    draws: List<RecordedDraw>,
    entries: List<TicketEntry>,
    game: LotteryGame,
    jackpot: Long,
    sourceFilter: WinSourceFilter,
    minHundred: Boolean,
): List<WinRow> {
    val manualOrder = IntArray(entries.size)
    var manualCounter = 0
    for (index in entries.indices) {
        if (!entries[index].isQuickPick) {
            manualCounter += 1
            manualOrder[index] = manualCounter
        }
    }
    val out = ArrayList<WinRow>()
    for (draw in draws) {
        if (draw.payout <= 0L) continue
        val drawnWhites = draw.whites
        var bestIndex = -1
        var bestTier = Int.MAX_VALUE
        for (index in entries.indices) {
            val entry = entries[index]
            if (sourceFilter == WinSourceFilter.MY_LINES && entry.isQuickPick) continue
            if (sourceFilter == WinSourceFilter.QUICK_PICKS && !entry.isQuickPick) continue
            val nums = entry.numbers
            if (nums.size < 6) continue
            var matches = 0
            for (k in 0 until 5) {
                val target = nums[k]
                if (drawnWhites[0] == target ||
                    drawnWhites[1] == target ||
                    drawnWhites[2] == target ||
                    drawnWhites[3] == target ||
                    drawnWhites[4] == target
                ) {
                    matches += 1
                }
            }
            val tier = prizeTierIndex(matches, nums[5] == draw.bonus)
            if (tier != NO_PRIZE_TIER && tier < bestTier) {
                bestTier = tier
                bestIndex = index
            }
        }
        if (bestIndex < 0) {
            // Fallback for draws without entry metadata (e.g., unit tests or legacy snapshots).
            if (entries.isEmpty()) {
                val matchesSource = when (sourceFilter) {
                    WinSourceFilter.ALL -> true
                    WinSourceFilter.MY_LINES -> !draw.isQuickPick
                    WinSourceFilter.QUICK_PICKS -> draw.isQuickPick
                }
                if (matchesSource && (!minHundred || draw.payout >= 100L)) {
                    out.add(
                        WinRow(
                            drawNumber = draw.drawNumber,
                            payout = draw.payout,
                            tier = draw.topTier,
                            isQuickPick = draw.isQuickPick,
                            sourceLabel = if (draw.isQuickPick) "Quick pick" else "Line",
                            play = highlightedWin(draw, emptyList()),
                        ),
                    )
                }
            }
            continue
        }
        val bestEntry = entries[bestIndex]
        val isDrawTopLine = bestTier == draw.topTier && bestEntry.isQuickPick == draw.isQuickPick
        val effectivePayout = if (isDrawTopLine) draw.payout else game.payout(bestTier, jackpot)
        if (minHundred && effectivePayout < 100L) {
            continue
        }
        val ordered = bestEntry.numbers.copyOfRange(0, 5).sorted()
        val label = if (bestEntry.isQuickPick) {
            "Quick pick"
        } else {
            "Line ${manualOrder[bestIndex]}"
        }
        out.add(
            WinRow(
                drawNumber = draw.drawNumber,
                payout = effectivePayout,
                tier = bestTier,
                isQuickPick = bestEntry.isQuickPick,
                sourceLabel = label,
                play = HighlightedWin(
                    whites = ordered,
                    whiteHits = ordered.map { ball ->
                        drawnWhites[0] == ball ||
                            drawnWhites[1] == ball ||
                            drawnWhites[2] == ball ||
                            drawnWhites[3] == ball ||
                            drawnWhites[4] == ball
                    },
                    bonus = bestEntry.numbers[5],
                    bonusHit = bestEntry.numbers[5] == draw.bonus,
                ),
            ),
        )
    }
    return out
}

internal fun highlightedWin(draw: RecordedDraw, lines: List<IntArray>): HighlightedWin {
    val drawnWhites = draw.whites.toSet()
    var best: IntArray? = null
    var bestTier = Int.MAX_VALUE
    for (line in lines) {
        if (line.size < 6) {
            continue
        }
        var matches = 0
        for (index in 0 until 5) {
            if (line[index] in drawnWhites) {
                matches += 1
            }
        }
        val tier = prizeTierIndex(matches, line[5] == draw.bonus)
        if (tier != NO_PRIZE_TIER && tier < bestTier) {
            bestTier = tier
            best = line
        }
    }
    val line = best
    if (line == null) {
        return HighlightedWin(
            whites = draw.whites,
            whiteHits = List(draw.whites.size) { false },
            bonus = draw.bonus,
            bonusHit = false,
        )
    }
    val ordered = line.copyOfRange(0, 5).sorted()
    return HighlightedWin(
        whites = ordered,
        whiteHits = ordered.map { it in drawnWhites },
        bonus = line[5],
        bonusHit = line[5] == draw.bonus,
    )
}
