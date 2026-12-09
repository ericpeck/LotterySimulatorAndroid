package com.lotterysimulator.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.dp
import com.lotterysimulator.ui.theme.Accent
import com.lotterysimulator.ui.theme.Border

@Composable
fun PayoutChart(payouts: List<Long>, modifier: Modifier = Modifier) {
    Canvas(modifier = modifier.fillMaxWidth().height(120.dp)) {
        drawRoundRect(
            color = Border,
            cornerRadius = androidx.compose.ui.geometry.CornerRadius(12.dp.toPx(), 12.dp.toPx()),
            style = Stroke(width = 1.dp.toPx()),
        )
        if (payouts.size < 2) {
            return@Canvas
        }
        val buckets = downsample(payouts, 80)
        var cumulative = 0.0
        val series = DoubleArray(buckets.size) { index ->
            cumulative += buckets[index]
            cumulative
        }
        val maxValue = series.max().coerceAtLeast(1.0)
        val left = 12.dp.toPx()
        val right = size.width - 12.dp.toPx()
        val top = 12.dp.toPx()
        val bottom = size.height - 12.dp.toPx()
        val path = Path()
        series.forEachIndexed { index, value ->
            val x = left + (right - left) * index / (series.size - 1).coerceAtLeast(1)
            val y = bottom - (bottom - top) * (value / maxValue).toFloat()
            if (index == 0) {
                path.moveTo(x, y)
            } else {
                path.lineTo(x, y)
            }
        }
        drawPath(
            path = path,
            color = Accent,
            style = Stroke(width = 2.dp.toPx(), cap = StrokeCap.Round),
        )
        val endX = right
        val endY = bottom - (bottom - top) * (series.last() / maxValue).toFloat()
        drawCircle(color = Accent, radius = 3.dp.toPx(), center = Offset(endX, endY))
    }
}

private fun downsample(values: List<Long>, buckets: Int): DoubleArray {
    if (values.size <= buckets) {
        return DoubleArray(values.size) { index -> values[index].toDouble() }
    }
    val result = DoubleArray(buckets)
    val width = values.size.toDouble() / buckets
    for (bucket in 0 until buckets) {
        val start = (bucket * width).toInt()
        val end = ((bucket + 1) * width).toInt().coerceAtMost(values.size)
        var sum = 0.0
        for (index in start until end) {
            sum += values[index]
        }
        result[bucket] = sum
    }
    return result
}
