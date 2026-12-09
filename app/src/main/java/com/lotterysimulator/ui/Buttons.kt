package com.lotterysimulator.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.lotterysimulator.ui.theme.Accent
import com.lotterysimulator.ui.theme.BorderStrong
import com.lotterysimulator.ui.theme.ButtonLabel
import com.lotterysimulator.ui.theme.Ink
import com.lotterysimulator.ui.theme.OnAccent

@Composable
fun PrimaryButton(
    text: String,
    onClick: () -> Unit,
    enabled: Boolean = true,
    singleLine: Boolean = false,
    modifier: Modifier = Modifier.fillMaxWidth(),
) {
    Button(
        onClick = onClick,
        enabled = enabled,
        modifier = modifier.height(52.dp),
        shape = RoundedCornerShape(26.dp),
        colors = ButtonDefaults.buttonColors(containerColor = Accent, contentColor = OnAccent),
    ) {
        Text(text, style = ButtonLabel, maxLines = if (singleLine) 1 else Int.MAX_VALUE, softWrap = !singleLine)
    }
}

@Composable
fun SecondaryButton(
    text: String,
    onClick: () -> Unit,
    enabled: Boolean = true,
    singleLine: Boolean = false,
    modifier: Modifier = Modifier.fillMaxWidth(),
) {
    OutlinedButton(
        onClick = onClick,
        enabled = enabled,
        modifier = modifier.height(52.dp),
        shape = RoundedCornerShape(26.dp),
        border = androidx.compose.foundation.BorderStroke(1.dp, BorderStrong),
        colors = ButtonDefaults.outlinedButtonColors(contentColor = Ink),
    ) {
        Text(text, style = ButtonLabel, maxLines = if (singleLine) 1 else Int.MAX_VALUE, softWrap = !singleLine)
    }
}

@Composable
fun BackChevronButton(
    onClick: () -> Unit,
    contentDescription: String = "Back",
    modifier: Modifier = Modifier,
) {
    Box(
        modifier = modifier
            .size(56.dp)
            .clip(CircleShape)
            .semantics { this.contentDescription = contentDescription }
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Canvas(modifier = Modifier.size(22.dp)) {
            val path = Path().apply {
                moveTo(size.width * 0.62f, size.height * 0.18f)
                lineTo(size.width * 0.32f, size.height * 0.5f)
                lineTo(size.width * 0.62f, size.height * 0.82f)
            }
            drawPath(
                path,
                Ink,
                style = Stroke(
                    width = 2.dp.toPx(),
                    cap = StrokeCap.Round,
                    join = StrokeJoin.Round,
                ),
            )
        }
    }
}

@Composable
fun HomeIconButton(
    onClick: () -> Unit,
    contentDescription: String = "Main menu",
    modifier: Modifier = Modifier,
) {
    Box(
        modifier = modifier
            .size(56.dp)
            .clip(CircleShape)
            .semantics { this.contentDescription = contentDescription }
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Canvas(modifier = Modifier.size(22.dp)) {
            val w = size.width
            val h = size.height
            val stroke = Stroke(
                width = 2.dp.toPx(),
                cap = StrokeCap.Round,
                join = StrokeJoin.Round,
            )
            val roof = Path().apply {
                moveTo(w * 0.12f, h * 0.48f)
                lineTo(w * 0.50f, h * 0.14f)
                lineTo(w * 0.88f, h * 0.48f)
            }
            val walls = Path().apply {
                moveTo(w * 0.22f, h * 0.44f)
                lineTo(w * 0.22f, h * 0.86f)
                lineTo(w * 0.78f, h * 0.86f)
                lineTo(w * 0.78f, h * 0.44f)
            }
            val door = Path().apply {
                moveTo(w * 0.40f, h * 0.86f)
                lineTo(w * 0.40f, h * 0.58f)
                lineTo(w * 0.60f, h * 0.58f)
                lineTo(w * 0.60f, h * 0.86f)
            }
            drawPath(roof, Ink, style = stroke)
            drawPath(walls, Ink, style = stroke)
            drawPath(door, Ink, style = stroke)
        }
    }
}
