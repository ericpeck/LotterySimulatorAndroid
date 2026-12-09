package com.lotterysimulator.ui.odds

import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.lotterysimulator.data.settings.SettingsStore
import com.lotterysimulator.domain.LotteryGame
import com.lotterysimulator.domain.PRIZE_TIER_COUNT
import com.lotterysimulator.domain.expectedPrize
import com.lotterysimulator.domain.expectedValuePerPlay
import com.lotterysimulator.domain.overallOdds
import com.lotterysimulator.domain.tierOdds
import com.lotterysimulator.ui.MainBottomBar
import com.lotterysimulator.ui.MainTab
import com.lotterysimulator.ui.SecondaryButton
import com.lotterysimulator.ui.displayName
import com.lotterysimulator.ui.formatMoney
import com.lotterysimulator.ui.rulesLine
import com.lotterysimulator.ui.theme.Accent
import com.lotterysimulator.ui.theme.Background
import com.lotterysimulator.ui.theme.BodyCopy
import com.lotterysimulator.ui.theme.Border
import com.lotterysimulator.ui.theme.Caption
import com.lotterysimulator.ui.theme.Ink
import com.lotterysimulator.ui.theme.InkMuted
import com.lotterysimulator.ui.theme.InkSecondary
import com.lotterysimulator.ui.theme.Meta
import com.lotterysimulator.ui.theme.ScreenTitle
import com.lotterysimulator.ui.theme.TableText
import com.lotterysimulator.ui.theme.Segment
import com.lotterysimulator.ui.theme.Surface
import com.lotterysimulator.ui.tierLabel
import java.util.Locale

@Composable
fun OddsScreen(
    onPlay: () -> Unit,
    onHistory: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    var game by remember { mutableStateOf(LotteryGame.POWERBALL) }
    var jackpot by remember { mutableStateOf(game.defaultJackpot) }
    LaunchedEffect(game) {
        jackpot = SettingsStore(context).jackpot(game)
    }
    val odds = game.tierOdds()
    val expected = game.expectedValuePerPlay(jackpot)
    Column(
        modifier = modifier
            .fillMaxSize()
            .background(Background),
    ) {
        Column(
            modifier = Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text("Odds", color = Ink, style = ScreenTitle)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
            LotteryGame.entries.forEach { option ->
                val selected = option == game
                SecondaryButton(
                    text = option.displayName(),
                    onClick = { game = option },
                    modifier = Modifier
                        .weight(1f)
                        .background(if (selected) Segment else Background, RoundedCornerShape(20.dp)),
                )
            }
        }
        Text("${game.rulesLine()} · ${formatMoney(game.ticketPrice)} per play", color = InkSecondary, style = Meta)
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(Surface, RoundedCornerShape(16.dp))
                .border(1.dp, Border, RoundedCornerShape(16.dp))
                .padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Row(modifier = Modifier.fillMaxWidth()) {
                Text("Match", color = InkMuted, modifier = Modifier.weight(1.1f), style = Caption)
                Text("Odds, 1 in", color = InkMuted, modifier = Modifier.weight(1.1f), style = Caption)
                Text("Prize", color = InkMuted, modifier = Modifier.weight(0.9f), style = Caption)
                Text("EV", color = InkMuted, modifier = Modifier.weight(0.8f), style = Caption)
            }
            repeat(PRIZE_TIER_COUNT) { index ->
                val prize = game.payout(index, jackpot)
                val averagePrize = game.expectedPrize(index, jackpot)
                val tierOdds = odds[index]
                Row(modifier = Modifier.fillMaxWidth()) {
                    Text(game.tierLabel(index), color = Ink, modifier = Modifier.weight(1.1f), style = TableText)
                    Text(formatOdds(tierOdds), color = InkSecondary, modifier = Modifier.weight(1.1f), style = TableText)
                    Text(
                        if (index == 0) "Jackpot" else formatMoney(prize),
                        color = if (index == 0) Accent else Ink,
                        modifier = Modifier.weight(0.9f),
                        style = TableText,
                    )
                    Text(formatMoney((averagePrize / tierOdds).toLong()), color = InkSecondary, modifier = Modifier.weight(0.8f), style = TableText)
                }
            }
        }
        Text(
            "Any prize: 1 in ${game.overallOdds()}. Expected value of one play at this jackpot: ${formatMoney(expected.toLong())} back on ${formatMoney(game.ticketPrice)}.",
            color = InkSecondary,
            style = BodyCopy,
        )
        Text(
            "Expected value adds each tier's average prize divided by its odds, using the jackpot saved in Settings. Mega Millions non-jackpot prizes include the average multiplier. It is the average return of one play, not a promise.",
            color = InkMuted,
            style = Caption,
        )
        }
        MainBottomBar(
            selected = MainTab.ODDS,
            onPlay = onPlay,
            onHistory = onHistory,
            onOdds = {},
        )
    }
}

private fun formatOdds(odds: Double): String {
    return if (odds >= 1000) {
        String.format(Locale.US, "%,.0f", odds)
    } else {
        String.format(Locale.US, "%,.2f", odds)
    }
}
