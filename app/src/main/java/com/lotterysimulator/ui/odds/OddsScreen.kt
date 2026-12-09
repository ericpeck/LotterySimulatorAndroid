package com.lotterysimulator.ui.odds

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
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
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.lotterysimulator.data.settings.SettingsStore
import com.lotterysimulator.domain.LotteryGame
import com.lotterysimulator.domain.PRIZE_TIER_COUNT
import com.lotterysimulator.domain.overallOdds
import com.lotterysimulator.domain.tierOdds
import com.lotterysimulator.ui.MainBottomBar
import com.lotterysimulator.ui.MainTab
import com.lotterysimulator.ui.drawDays
import com.lotterysimulator.ui.drawsPerYear
import com.lotterysimulator.ui.formatExactDollars
import com.lotterysimulator.ui.formatMoney
import com.lotterysimulator.ui.rulesLine
import com.lotterysimulator.ui.theme.Accent
import com.lotterysimulator.ui.theme.Background
import com.lotterysimulator.ui.theme.Border
import com.lotterysimulator.ui.theme.Caption
import com.lotterysimulator.ui.theme.Ink
import com.lotterysimulator.ui.theme.InkMuted
import com.lotterysimulator.ui.theme.InkSecondary
import com.lotterysimulator.ui.theme.Meta
import com.lotterysimulator.ui.theme.MetaLabel
import com.lotterysimulator.ui.theme.NavDivider
import com.lotterysimulator.ui.theme.Raised
import com.lotterysimulator.ui.theme.ScreenTitle
import com.lotterysimulator.ui.theme.Segment
import com.lotterysimulator.ui.theme.Surface
import com.lotterysimulator.ui.theme.TableText
import com.lotterysimulator.ui.theme.Win
import java.util.Locale
import kotlin.math.roundToLong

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

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(Background),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(64.dp)
                .padding(horizontal = 20.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text("Odds", color = Ink, style = ScreenTitle)
        }
        Column(
            modifier = Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState())
                .padding(start = 16.dp, end = 16.dp, bottom = 16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(24.dp))
                    .background(Surface)
                    .padding(4.dp),
                horizontalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                LotteryGame.entries.forEach { option ->
                    val selected = option == game
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .height(40.dp)
                            .clip(RoundedCornerShape(20.dp))
                            .background(if (selected) Segment else Color.Transparent)
                            .clickable { game = option },
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            tabLabel(option),
                            color = if (selected) Ink else InkSecondary,
                            style = MetaLabel,
                            maxLines = 1,
                            softWrap = false,
                        )
                    }
                }
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 4.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Top,
            ) {
                Text(
                    "${game.rulesLine()} · ${game.drawDays()}",
                    color = InkSecondary,
                    style = Meta,
                    lineHeight = 18.sp,
                    modifier = Modifier.weight(1f).padding(end = 12.dp),
                )
                Text(
                    "$${game.ticketPrice} per play",
                    color = Ink,
                    style = MetaLabel,
                    maxLines = 1,
                    softWrap = false,
                )
            }

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(16.dp))
                    .background(Surface)
                    .border(1.dp, Border, RoundedCornerShape(16.dp))
                    .padding(horizontal = 14.dp, vertical = 10.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth().height(28.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text("Match", color = InkMuted, style = Caption, modifier = Modifier.weight(1.05f))
                    Text(
                        "Odds, 1 in",
                        color = InkMuted,
                        style = Caption,
                        textAlign = TextAlign.End,
                        modifier = Modifier.weight(1.1f),
                    )
                    Text(
                        "Prize",
                        color = InkMuted,
                        style = Caption,
                        textAlign = TextAlign.End,
                        modifier = Modifier.weight(0.95f),
                    )
                }
                repeat(PRIZE_TIER_COUNT) { index ->
                    Box(modifier = Modifier.fillMaxWidth().height(1.dp).background(NavDivider))
                    val prizeColor = when {
                        index == 0 -> Accent
                        index < 5 -> Ink
                        else -> Win
                    }
                    val prizeText = if (index == 0) {
                        "Jackpot"
                    } else {
                        formatExactDollars(game.payout(index, jackpot))
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth().height(34.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            shortMatchLabel(game, index),
                            color = Ink,
                            style = TableText,
                            maxLines = 1,
                            modifier = Modifier.weight(1.05f),
                        )
                        Text(
                            formatWholeOdds(odds[index]),
                            color = InkSecondary,
                            style = TableText.copy(fontFeatureSettings = "tnum"),
                            textAlign = TextAlign.End,
                            maxLines = 1,
                            modifier = Modifier.weight(1.1f),
                        )
                        Text(
                            prizeText,
                            color = prizeColor,
                            style = TableText.copy(fontWeight = FontWeight.SemiBold, fontFeatureSettings = "tnum"),
                            textAlign = TextAlign.End,
                            maxLines = 1,
                            modifier = Modifier.weight(0.95f),
                        )
                    }
                }
            }

            Text(
                prizeFootnote(game, jackpot),
                color = InkMuted,
                style = Caption,
                modifier = Modifier.padding(horizontal = 4.dp),
            )

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(16.dp))
                    .background(Raised)
                    .padding(horizontal = 16.dp, vertical = 14.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Text(
                    buildAnnotatedString {
                        withStyle(SpanStyle(color = InkSecondary)) {
                            append("Odds of winning any prize: ")
                        }
                        withStyle(SpanStyle(color = Ink, fontWeight = FontWeight.Bold)) {
                            append("1 in ${formatOverallOdds(game.overallOdds())}")
                        }
                    },
                    style = Caption,
                )
                Text(
                    jackpotPerspective(game),
                    color = Ink,
                    style = TableText,
                    lineHeight = 20.sp,
                )
            }
        }
        MainBottomBar(
            selected = MainTab.ODDS,
            onPlay = onPlay,
            onHistory = onHistory,
            onOdds = {},
        )
    }
}

private fun tabLabel(game: LotteryGame): String {
    return when (game) {
        LotteryGame.POWERBALL -> "Powerball"
        LotteryGame.MEGA_MILLIONS -> "Mega Millions"
        LotteryGame.SUPERLOTTO_PLUS -> "SuperLotto"
    }
}

private fun shortMatchLabel(game: LotteryGame, index: Int): String {
    val bonus = when (game) {
        LotteryGame.POWERBALL -> "PB"
        LotteryGame.MEGA_MILLIONS -> "MB"
        LotteryGame.SUPERLOTTO_PLUS -> "Mega"
    }
    return when (index) {
        0 -> "5 + $bonus"
        1 -> "5"
        2 -> "4 + $bonus"
        3 -> "4"
        4 -> "3 + $bonus"
        5 -> "3"
        6 -> "2 + $bonus"
        7 -> "1 + $bonus"
        else -> "$bonus only"
    }
}

private fun formatWholeOdds(odds: Double): String {
    return String.format(Locale.US, "%,.0f", odds)
}

private fun formatOverallOdds(odds: Double): String {
    return if (odds == odds.roundToLong().toDouble()) {
        odds.roundToLong().toString()
    } else {
        String.format(Locale.US, "%.1f", odds)
    }
}

private fun prizeFootnote(game: LotteryGame, jackpot: Long): String {
    return when (game) {
        LotteryGame.POWERBALL -> "Prizes shown are the standard national amounts."
        LotteryGame.MEGA_MILLIONS ->
            "Base prizes shown. Every play carries a random 2×, 3×, 4×, 5× or 10× multiplier on non-jackpot prizes (3× average)."
        LotteryGame.SUPERLOTTO_PLUS ->
            "California SuperLotto Plus lower-tier prizes are pari-mutuel. This simulator scales them from your Settings jackpot (${formatMoney(jackpot)})."
    }
}

private fun jackpotPerspective(game: LotteryGame): String {
    val years = game.tierOdds()[0] / game.drawsPerYear().toDouble()
    val formatted = if (years >= 1_000_000.0) {
        String.format(Locale.US, "%.2f million years", years / 1_000_000.0)
    } else {
        val rounded = (years / 1_000.0).roundToLong() * 1_000L
        String.format(Locale.US, "%,d years", rounded)
    }
    return "Playing one line every draw, you would expect a jackpot about once every $formatted."
}
