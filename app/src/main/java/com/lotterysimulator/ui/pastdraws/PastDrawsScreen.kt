package com.lotterysimulator.ui.pastdraws

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.unit.dp
import com.lotterysimulator.domain.LotteryGame
import com.lotterysimulator.engine.RecordedDraw
import com.lotterysimulator.ui.SecondaryButton
import com.lotterysimulator.ui.displayName
import com.lotterysimulator.ui.formatCount
import com.lotterysimulator.ui.formatMoney
import com.lotterysimulator.ui.theme.Accent
import com.lotterysimulator.ui.theme.Background
import com.lotterysimulator.ui.theme.Border
import com.lotterysimulator.ui.theme.Caption
import com.lotterysimulator.ui.theme.Ink
import com.lotterysimulator.ui.theme.InkMuted
import com.lotterysimulator.ui.theme.InkSecondary
import com.lotterysimulator.ui.theme.Meta
import com.lotterysimulator.ui.theme.MetaLabel
import com.lotterysimulator.ui.theme.ScreenTitle
import com.lotterysimulator.ui.theme.Segment
import com.lotterysimulator.ui.theme.Surface
import com.lotterysimulator.ui.theme.Win
import com.lotterysimulator.ui.tierLabel

private enum class PastRange(val label: String) { YEAR("Last year"), FIVE("5 years"), SINCE_2015("Since 2015") }

@Composable
fun PastDrawsScreen(
    game: LotteryGame,
    lineCount: Int,
    simulatedWins: List<RecordedDraw>,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var range by remember { mutableStateOf(PastRange.YEAR) }
    val wins = simulatedWins.filter { it.payout > 0L }.sortedByDescending { it.drawNumber }
    Column(
        modifier = modifier.fillMaxSize().background(Background).verticalScroll(rememberScrollState()).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        SecondaryButton(text = "Back", onClick = onBack)
        Text("Check past draws", color = Ink, style = ScreenTitle)
        Text("${game.displayName()} · your $lineCount saved lines", color = InkSecondary, style = Meta)
        Text(
            "Real Powerball and Mega Millions results from New York's open data are not cached on this device yet. No placeholder draws are shown.",
            color = InkSecondary,
            style = Caption,
            modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(Surface).padding(12.dp),
        )
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            PastRange.entries.forEach { option ->
                val selected = option == range
                Text(
                    option.label,
                    color = if (selected) Ink else InkSecondary,
                    style = MetaLabel,
                    modifier = Modifier
                        .clip(RoundedCornerShape(16.dp))
                        .background(if (selected) Segment else Surface)
                        .clickable { range = option }
                        .padding(horizontal = 12.dp, vertical = 8.dp),
                )
            }
        }
        Text(
            "Range: ${range.label}. Historical totals will appear here once a results feed is loaded.",
            color = InkMuted,
            style = Caption,
        )
        Text("Wins from this simulation", color = Ink, style = MetaLabel)
        if (wins.isEmpty()) {
            Text("No winning draws are in the recent window.", color = InkSecondary, style = Meta)
        }
        wins.take(40).forEach { draw ->
            Column(
                modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(Surface).border(1.dp, Border, RoundedCornerShape(16.dp)).padding(12.dp),
            ) {
                Text("Draw ${formatCount(draw.drawNumber)}", color = InkMuted, style = Caption)
                Text(draw.whites.joinToString(" ") + "  " + draw.bonus, color = Ink, style = Meta)
                Text(
                    "${game.tierLabel(draw.topTier)} · ${formatMoney(draw.payout)}",
                    color = Win,
                    style = MetaLabel,
                )
            }
        }
    }
}
