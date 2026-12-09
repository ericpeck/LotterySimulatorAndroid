package com.lotterysimulator.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.dp
import com.lotterysimulator.ui.theme.Ink
import com.lotterysimulator.ui.theme.InkSecondary
import com.lotterysimulator.ui.theme.Nav
import com.lotterysimulator.ui.theme.NavDivider
import com.lotterysimulator.ui.theme.NavLabel
import com.lotterysimulator.ui.theme.Segment

enum class MainTab { PLAY, HISTORY, ODDS }

@Composable
fun MainBottomBar(
    selected: MainTab,
    onPlay: () -> Unit,
    onHistory: () -> Unit,
    onOdds: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(modifier = modifier.fillMaxWidth().background(Nav)) {
        Box(modifier = Modifier.fillMaxWidth().height(1.dp).background(NavDivider))
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(80.dp),
            horizontalArrangement = Arrangement.SpaceEvenly,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            NavItem(
                label = "Play",
                selected = selected == MainTab.PLAY,
                onClick = onPlay,
                icon = { tint -> PlayIcon(tint) },
            )
            NavItem(
                label = "History",
                selected = selected == MainTab.HISTORY,
                onClick = onHistory,
                icon = { tint -> HistoryIcon(tint) },
            )
            NavItem(
                label = "Odds",
                selected = selected == MainTab.ODDS,
                onClick = onOdds,
                icon = { tint -> OddsIcon(tint) },
            )
        }
    }
}

@Composable
private fun NavItem(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    icon: @Composable (Color) -> Unit,
) {
    val tint = if (selected) Ink else InkSecondary
    Column(
        modifier = Modifier
            .size(width = 96.dp, height = 56.dp)
            .clickable(onClick = onClick),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Box(
            modifier = Modifier
                .size(width = 56.dp, height = 28.dp)
                .clip(RoundedCornerShape(14.dp))
                .background(if (selected) Segment else Color.Transparent),
            contentAlignment = Alignment.Center,
        ) {
            icon(tint)
        }
        Spacer(modifier = Modifier.height(4.dp))
        Text(label, color = tint, style = NavLabel)
    }
}

@Composable
private fun PlayIcon(tint: Color) {
    Canvas(modifier = Modifier.size(20.dp)) {
        drawCircle(
            color = tint,
            radius = size.minDimension * 0.36f,
            style = Stroke(width = 1.6.dp.toPx()),
        )
        drawCircle(
            color = tint,
            radius = size.minDimension * 0.14f,
            style = Stroke(width = 1.6.dp.toPx()),
        )
    }
}

@Composable
private fun HistoryIcon(tint: Color) {
    Canvas(modifier = Modifier.size(20.dp)) {
        val stroke = Stroke(
            width = 1.6.dp.toPx(),
            cap = StrokeCap.Round,
            join = StrokeJoin.Round,
        )
        val pad = size.minDimension * 0.15f
        val arcSize = size.minDimension - pad * 2f
        drawArc(
            color = tint,
            startAngle = -145f,
            sweepAngle = 315f,
            useCenter = false,
            topLeft = Offset(pad, pad),
            size = Size(arcSize, arcSize),
            style = stroke,
        )
        val arrow = Path().apply {
            moveTo(size.width * 0.16f, size.height * 0.16f)
            lineTo(size.width * 0.16f, size.height * 0.34f)
            lineTo(size.width * 0.34f, size.height * 0.34f)
        }
        drawPath(arrow, tint, style = stroke)
        drawLine(
            color = tint,
            start = center,
            end = Offset(center.x, center.y - size.minDimension * 0.18f),
            strokeWidth = 1.6.dp.toPx(),
            cap = StrokeCap.Round,
        )
        drawLine(
            color = tint,
            start = center,
            end = Offset(center.x + size.minDimension * 0.14f, center.y + size.minDimension * 0.10f),
            strokeWidth = 1.6.dp.toPx(),
            cap = StrokeCap.Round,
        )
    }
}

@Composable
private fun OddsIcon(tint: Color) {
    Canvas(modifier = Modifier.size(20.dp)) {
        val bars = listOf(0.45f, 0.75f, 0.35f)
        val gap = size.width / 4f
        bars.forEachIndexed { index, fraction ->
            val x = gap * (index + 1)
            drawLine(
                color = tint,
                start = Offset(x, size.height * 0.84f),
                end = Offset(x, size.height * (0.84f - fraction)),
                strokeWidth = 1.8.dp.toPx(),
                cap = StrokeCap.Round,
            )
        }
    }
}
