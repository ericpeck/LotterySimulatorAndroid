package com.lotterysimulator.ui.choose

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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.Canvas
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.foundation.layout.Spacer
import androidx.compose.material3.Text
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin
import com.lotterysimulator.ui.theme.Accent
import com.lotterysimulator.ui.theme.ButtonLabel
import com.lotterysimulator.ui.theme.OnAccent
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.unit.dp
import com.lotterysimulator.domain.LotteryGame
import com.lotterysimulator.ui.MainBottomBar
import com.lotterysimulator.ui.MainTab
import com.lotterysimulator.ui.displayName
import com.lotterysimulator.ui.jackpotOddsLabel
import com.lotterysimulator.ui.mark
import com.lotterysimulator.ui.rulesLine
import com.lotterysimulator.ui.theme.Background
import com.lotterysimulator.ui.theme.BodyCopy
import com.lotterysimulator.ui.theme.Border
import com.lotterysimulator.ui.theme.Caption
import com.lotterysimulator.ui.theme.GameMark
import com.lotterysimulator.ui.theme.GameName
import com.lotterysimulator.ui.theme.HeroTitle
import com.lotterysimulator.ui.theme.Ink
import com.lotterysimulator.ui.theme.InkMuted
import com.lotterysimulator.ui.theme.InkSecondary
import com.lotterysimulator.ui.theme.Loss
import com.lotterysimulator.ui.theme.Meta
import com.lotterysimulator.ui.theme.Nav
import com.lotterysimulator.ui.theme.NavDivider
import com.lotterysimulator.ui.theme.NavLabel
import com.lotterysimulator.ui.theme.Segment
import com.lotterysimulator.ui.theme.Price
import com.lotterysimulator.ui.theme.ScreenTitle
import com.lotterysimulator.ui.theme.MegaMillionsGold
import com.lotterysimulator.ui.theme.OnAccent
import com.lotterysimulator.ui.theme.PowerballRed
import com.lotterysimulator.ui.theme.SuperLottoBlue
import com.lotterysimulator.ui.theme.Surface

@Composable
fun ChooseGameScreen(
    onGame: (LotteryGame) -> Unit,
    onHistory: () -> Unit,
    onOdds: () -> Unit,
    onSettings: () -> Unit,
    onWatchDraw: () -> Unit,
    modifier: Modifier = Modifier,
) {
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
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                "Lottery Simulator",
                color = Ink,
                style = ScreenTitle.copy(fontSize = 26.sp, letterSpacing = (-0.015).em),
            )
            Box(
                modifier = Modifier
                    .size(44.dp)
                    .clip(CircleShape)
                    .semantics { contentDescription = "Settings" }
                    .clickable(onClick = onSettings),
                contentAlignment = Alignment.Center,
            ) {
                SettingsGear()
            }
        }
        Column(
            modifier = Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState())
                .padding(bottom = 12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
        Column(
            modifier = Modifier.padding(start = 20.dp, end = 20.dp, top = 8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
        Text(
            "Play a lifetime of tickets in seconds.",
            color = Ink,
            style = HeroTitle,
        )
        Text(
            "Pick a California draw game, choose your numbers and see what really happens to your money.",
            color = InkSecondary,
            style = BodyCopy,
        )
        Button(
            onClick = onWatchDraw,
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 8.dp)
                .height(48.dp),
            shape = RoundedCornerShape(24.dp),
            colors = ButtonDefaults.buttonColors(containerColor = Accent, contentColor = OnAccent),
        ) {
            Canvas(modifier = Modifier.size(18.dp).padding(end = 0.dp)) {
                val path = Path().apply {
                    moveTo(0f, 0f)
                    lineTo(size.width, size.height / 2f)
                    lineTo(0f, size.height)
                    close()
                }
                drawPath(path, OnAccent)
            }
            Text("Watch a single draw", style = ButtonLabel, modifier = Modifier.padding(start = 8.dp))
        }
        }
        Column(
            modifier = Modifier.padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
        GameCard(LotteryGame.POWERBALL, onClick = { onGame(LotteryGame.POWERBALL) })
        GameCard(LotteryGame.MEGA_MILLIONS, onClick = { onGame(LotteryGame.MEGA_MILLIONS) })
        GameCard(LotteryGame.SUPERLOTTO_PLUS, onClick = { onGame(LotteryGame.SUPERLOTTO_PLUS) })
        Text(
            "Simulation only. No tickets are bought and nothing is wagered. Not affiliated with the California Lottery.",
            color = InkMuted,
            style = Caption,
            modifier = Modifier.padding(top = 4.dp),
        )
        }
        }
        MainBottomBar(
            selected = MainTab.PLAY,
            onPlay = {},
            onHistory = onHistory,
            onOdds = onOdds,
        )
    }
}

@Composable
private fun GameCard(game: LotteryGame, onClick: () -> Unit) {
    val markColor = when (game) {
        LotteryGame.POWERBALL -> PowerballRed
        LotteryGame.MEGA_MILLIONS -> MegaMillionsGold
        LotteryGame.SUPERLOTTO_PLUS -> SuperLottoBlue
    }
    val markInk = if (game == LotteryGame.MEGA_MILLIONS) OnAccent else Ink
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(20.dp))
            .background(Surface)
            .border(1.dp, Border, RoundedCornerShape(20.dp))
            .clickable(onClick = onClick)
            .padding(16.dp),
        horizontalArrangement = Arrangement.spacedBy(14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier
                .size(48.dp)
                .clip(CircleShape)
                .background(markColor),
            contentAlignment = Alignment.Center,
        ) {
            Text(game.mark(), color = markInk, style = GameMark)
        }
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text(game.displayName(), color = Ink, style = GameName)
                Text("$${game.ticketPrice}", color = Ink, style = Price)
            }
            Text(game.rulesLine(), color = InkSecondary, style = Meta)
            Text("Jackpot odds ${game.jackpotOddsLabel()}", color = LossFor(game), style = Meta)
        }
    }
}

@Composable
private fun LossFor(game: LotteryGame) = when (game) {
    LotteryGame.POWERBALL -> Loss
    LotteryGame.MEGA_MILLIONS -> MegaMillionsGold
    LotteryGame.SUPERLOTTO_PLUS -> SuperLottoBlue
}

@Composable
private fun SettingsGear() {
    Canvas(modifier = Modifier.size(24.dp)) {
        val stroke = Stroke(
            width = 1.8.dp.toPx(),
            cap = StrokeCap.Round,
            join = StrokeJoin.Round,
        )
        val cx = size.width / 2f
        val cy = size.height / 2f
        val rInner = size.minDimension * 0.14f
        val rRoot = size.minDimension * 0.30f
        val rTip = size.minDimension * 0.43f
        val teeth = 8
        val step = (2.0 * PI) / teeth
        val path = Path()
        for (i in 0 until teeth) {
            val base = i * step - PI / 2.0
            val a0 = base - step * 0.24
            val a1 = base - step * 0.14
            val a2 = base + step * 0.14
            val a3 = base + step * 0.24
            val p0 = Offset(cx + (rRoot * cos(a0)).toFloat(), cy + (rRoot * sin(a0)).toFloat())
            val p1 = Offset(cx + (rTip * cos(a1)).toFloat(), cy + (rTip * sin(a1)).toFloat())
            val p2 = Offset(cx + (rTip * cos(a2)).toFloat(), cy + (rTip * sin(a2)).toFloat())
            val p3 = Offset(cx + (rRoot * cos(a3)).toFloat(), cy + (rRoot * sin(a3)).toFloat())
            if (i == 0) {
                path.moveTo(p0.x, p0.y)
            } else {
                path.lineTo(p0.x, p0.y)
            }
            path.lineTo(p1.x, p1.y)
            path.lineTo(p2.x, p2.y)
            path.lineTo(p3.x, p3.y)
        }
        path.close()
        drawPath(path, color = InkSecondary, style = stroke)
        drawCircle(color = InkSecondary, radius = rInner, center = Offset(cx, cy), style = stroke)
    }
}
