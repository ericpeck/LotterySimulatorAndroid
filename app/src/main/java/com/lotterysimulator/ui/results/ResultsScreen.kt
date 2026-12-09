package com.lotterysimulator.ui.results

import androidx.compose.foundation.Canvas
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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Fill
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.dp
import com.lotterysimulator.domain.PRIZE_TIER_COUNT
import com.lotterysimulator.ui.HomeIconButton
import com.lotterysimulator.ui.PrimaryButton
import com.lotterysimulator.ui.RunSummary
import com.lotterysimulator.ui.SecondaryButton
import com.lotterysimulator.ui.displayName
import com.lotterysimulator.ui.formatCount
import com.lotterysimulator.ui.formatExactDollars
import com.lotterysimulator.ui.formatMoney
import com.lotterysimulator.ui.theme.Accent
import com.lotterysimulator.ui.theme.Background
import com.lotterysimulator.ui.theme.Border
import com.lotterysimulator.ui.theme.BorderStrong
import com.lotterysimulator.ui.theme.Caption
import com.lotterysimulator.ui.theme.Ink
import com.lotterysimulator.ui.theme.InkSecondary
import com.lotterysimulator.ui.theme.Loss
import com.lotterysimulator.ui.theme.Meta
import com.lotterysimulator.ui.theme.Price
import com.lotterysimulator.ui.theme.ResultStat
import com.lotterysimulator.ui.theme.ResultsHeadline
import com.lotterysimulator.ui.theme.ScreenTitle
import com.lotterysimulator.ui.theme.Surface
import com.lotterysimulator.ui.theme.TableText
import com.lotterysimulator.ui.theme.Win
import com.lotterysimulator.ui.theme.Nav
import com.lotterysimulator.ui.theme.NavDivider
import com.lotterysimulator.ui.tierLabel
import kotlin.math.abs

private val SavedBadgeFill = Color(0xFF3A3115)

@Composable
fun ResultsScreen(
    summary: RunSummary,
    alreadySaved: Boolean,
    lineCount: Int = 0,
    onHome: () -> Unit,
    onSave: () -> Unit,
    onChangeTicket: () -> Unit,
    onRunAgain: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val net = summary.totalPayout - summary.spent
    Column(
        modifier = modifier
            .fillMaxSize()
            .background(Background),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(64.dp)
                .padding(horizontal = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            HomeIconButton(
                onClick = onHome,
                contentDescription = "Main menu",
            )
            Text("Results", color = Ink, style = ScreenTitle, modifier = Modifier.weight(1f))
            SaveRunPill(saved = alreadySaved, onClick = onSave)
        }
        Column(
            modifier = Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 4.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text(
                "${summary.savedName ?: summary.game.displayName()} · ${formatCount(summary.drawCount)} draws",
                color = InkSecondary,
                style = Meta,
            )
            Column {
                Text(
                    if (net < 0) "You'd be down" else "You'd be up",
                    color = Ink,
                    style = ResultsHeadline,
                )
                Text(
                    formatMoney(abs(net)),
                    color = if (net < 0) Loss else Win,
                    style = ResultsHeadline,
                )
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                Metric("Spent", formatMoney(summary.spent), Modifier.weight(1f))
                Metric("Won back", formatMoney(summary.totalPayout), Modifier.weight(1f), Win)
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                Metric("Net", formatMoney(net), Modifier.weight(1f), if (net < 0) Loss else Win)
                Metric("Final jackpot", formatExactDollars(summary.finalJackpot), Modifier.weight(1f), Accent)
            }
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(Surface, RoundedCornerShape(16.dp))
                    .border(1.dp, Border, RoundedCornerShape(16.dp))
                    .padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Row(modifier = Modifier.fillMaxWidth()) {
                    Text("Match", color = InkSecondary, style = Caption, modifier = Modifier.weight(1.2f))
                    Text("Hits", color = InkSecondary, style = Caption, modifier = Modifier.weight(0.8f))
                    Text("Payout", color = InkSecondary, style = Caption, modifier = Modifier.weight(1f))
                }
                repeat(PRIZE_TIER_COUNT) { index ->
                    Row(modifier = Modifier.fillMaxWidth()) {
                        Text(summary.game.tierLabel(index), color = Ink, style = TableText, modifier = Modifier.weight(1.2f))
                        Text(formatCount(summary.tierWins[index]), color = Ink, style = TableText, modifier = Modifier.weight(0.8f))
                        Text(formatMoney(summary.tierPayouts[index]), color = Ink, style = TableText, modifier = Modifier.weight(1f))
                    }
                }
            }
        }
        Column(modifier = Modifier.fillMaxWidth().background(Nav)) {
            Box(modifier = Modifier.fillMaxWidth().height(1.dp).background(NavDivider))
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 14.dp),
            ) {
                SecondaryButton(
                    text = "Change ticket",
                    onClick = onChangeTicket,
                    singleLine = true,
                    modifier = Modifier.weight(1f),
                )
                PrimaryButton(
                    text = "Run again",
                    onClick = onRunAgain,
                    enabled = lineCount > 0,
                    singleLine = true,
                    modifier = Modifier.weight(1f),
                )
            }
        }
    }
}

@Composable
private fun SaveRunPill(saved: Boolean, onClick: () -> Unit) {
    val tint = if (saved) Accent else Ink
    val border = if (saved) Accent else BorderStrong
    val fill = if (saved) SavedBadgeFill else Color.Transparent
    Row(
        modifier = Modifier
            .padding(end = 8.dp)
            .height(44.dp)
            .clip(RoundedCornerShape(22.dp))
            .background(fill)
            .border(1.dp, border, RoundedCornerShape(22.dp))
            .clickable(enabled = !saved, onClick = onClick)
            .padding(horizontal = 16.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Canvas(modifier = Modifier.size(16.dp)) {
            val w = size.width
            val h = size.height
            val bookmark = Path().apply {
                moveTo(w * 0.25f, h * 0.12f)
                lineTo(w * 0.75f, h * 0.12f)
                lineTo(w * 0.75f, h * 0.88f)
                lineTo(w * 0.50f, h * 0.70f)
                lineTo(w * 0.25f, h * 0.88f)
                close()
            }
            if (saved) {
                drawPath(bookmark, tint, style = Fill)
            }
            drawPath(
                bookmark,
                tint,
                style = Stroke(width = 1.6.dp.toPx(), join = StrokeJoin.Round),
            )
        }
        Text(
            text = if (saved) "Saved" else "Save run",
            color = tint,
            style = Price,
            maxLines = 1,
            softWrap = false,
        )
    }
}

@Composable
private fun Metric(
    label: String,
    value: String,
    modifier: Modifier = Modifier,
    valueColor: Color = Ink,
) {
    Column(
        modifier = modifier
            .background(Surface, RoundedCornerShape(14.dp))
            .padding(10.dp),
    ) {
        Text(label, color = InkSecondary, style = Caption)
        Text(value, color = valueColor, style = ResultStat)
    }
}
