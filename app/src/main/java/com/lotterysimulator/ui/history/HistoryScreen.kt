package com.lotterysimulator.ui.history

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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import com.lotterysimulator.data.runs.LotteryDatabase
import com.lotterysimulator.data.runs.SavedRunEntity
import com.lotterysimulator.data.runs.SavedRunRepository
import com.lotterysimulator.domain.LotteryGame
import com.lotterysimulator.ui.MainBottomBar
import com.lotterysimulator.ui.MainTab
import com.lotterysimulator.ui.formatCount
import com.lotterysimulator.ui.formatMoney
import com.lotterysimulator.ui.mark
import com.lotterysimulator.ui.theme.Accent
import com.lotterysimulator.ui.theme.Background
import com.lotterysimulator.ui.theme.Border
import com.lotterysimulator.ui.theme.BorderStrong
import com.lotterysimulator.ui.theme.Caption
import com.lotterysimulator.ui.theme.Ink
import com.lotterysimulator.ui.theme.InkMuted
import com.lotterysimulator.ui.theme.InkSecondary
import com.lotterysimulator.ui.theme.InlineNumber
import com.lotterysimulator.ui.theme.Inter
import com.lotterysimulator.ui.theme.Loss
import com.lotterysimulator.ui.theme.MegaMillionsGold
import com.lotterysimulator.ui.theme.Meta
import com.lotterysimulator.ui.theme.OnAccent
import com.lotterysimulator.ui.theme.PowerballRed
import com.lotterysimulator.ui.theme.Price
import com.lotterysimulator.ui.theme.ScreenTitle
import com.lotterysimulator.ui.theme.SectionTitle
import com.lotterysimulator.ui.theme.Segment
import com.lotterysimulator.ui.theme.SpaceGrotesk
import com.lotterysimulator.ui.theme.SuperLottoBlue
import com.lotterysimulator.ui.theme.Surface
import com.lotterysimulator.ui.theme.Win
import java.util.Locale
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private val JackpotBadgeFill = Color(0xFF3A3115)
private val DeleteBoxFill = Color(0xFF2A1A22)
private val DeleteBoxBorder = Color(0xFF5A2A33)

@Composable
fun HistoryScreen(
    onPlay: () -> Unit,
    onOdds: () -> Unit,
    onAnalyze: (SavedRunEntity) -> Unit,
    onOpen: (SavedRunEntity) -> Unit,
    onReplay: (SavedRunEntity) -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val repository = remember {
        SavedRunRepository(LotteryDatabase.get(context).savedRunDao())
    }
    val runs by repository.observeAll().collectAsState(initial = emptyList())
    var confirmingId by remember { mutableStateOf<Long?>(null) }
    var undoRun by remember { mutableStateOf<SavedRunEntity?>(null) }

    LaunchedEffect(undoRun) {
        if (undoRun != null) {
            delay(6_000L)
            undoRun = null
        }
    }

    Box(modifier = modifier.fillMaxSize().background(Background)) {
        Column(modifier = Modifier.fillMaxSize()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(64.dp)
                    .padding(horizontal = 20.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text("Saved runs", color = Ink, style = ScreenTitle)
                Text(
                    if (runs.size == 1) "1 run" else "${runs.size} runs",
                    color = InkMuted,
                    style = Meta,
                )
            }
            Column(
                modifier = Modifier
                    .weight(1f)
                    .verticalScroll(rememberScrollState())
                    .padding(start = 16.dp, end = 16.dp, bottom = 16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Text(
                    "Each saved run keeps its ticket, every draw's result and the final numbers, so you can reopen it or play the same ticket again.",
                    color = InkSecondary,
                    style = Meta,
                    lineHeight = 20.sp,
                    modifier = Modifier.padding(horizontal = 4.dp, vertical = 2.dp),
                )
                if (runs.isEmpty()) {
                    EmptyHistoryCard()
                }
                runs.forEach { run ->
                    SavedRunCard(
                        run = run,
                        confirming = confirmingId == run.id,
                        onAskDelete = { confirmingId = run.id },
                        onCancelDelete = { confirmingId = null },
                        onConfirmDelete = {
                            confirmingId = null
                            undoRun = run
                            scope.launch {
                                withContext(Dispatchers.IO) {
                                    repository.delete(run.id)
                                }
                            }
                        },
                        onAnalyze = { onAnalyze(run) },
                        onOpen = { onOpen(run) },
                        onReplay = { onReplay(run) },
                    )
                }
            }
            MainBottomBar(
                selected = MainTab.HISTORY,
                onPlay = onPlay,
                onHistory = {},
                onOdds = onOdds,
            )
        }
        val deleted = undoRun
        if (deleted != null) {
            Row(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(start = 16.dp, end = 16.dp, bottom = 96.dp)
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .background(Segment)
                    .padding(start = 16.dp, top = 4.dp, end = 4.dp, bottom = 4.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    "Deleted ${deleted.name}",
                    color = Ink,
                    style = Meta,
                    maxLines = 1,
                    modifier = Modifier.weight(1f),
                )
                Box(
                    modifier = Modifier
                        .height(44.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .clickable {
                            val toRestore = deleted
                            undoRun = null
                            scope.launch {
                                withContext(Dispatchers.IO) {
                                    repository.restore(toRestore)
                                }
                            }
                        }
                        .padding(horizontal = 16.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Text("Undo", color = Accent, style = Price)
                }
            }
        }
    }
}

@Composable
private fun EmptyHistoryCard() {
    Box(modifier = Modifier.fillMaxWidth()) {
        Canvas(modifier = Modifier.matchParentSize()) {
            drawRoundRect(
                color = Border,
                cornerRadius = androidx.compose.ui.geometry.CornerRadius(20.dp.toPx(), 20.dp.toPx()),
                style = Stroke(
                    width = 1.5.dp.toPx(),
                    pathEffect = PathEffect.dashPathEffect(floatArrayOf(10f, 8f), 0f),
                ),
            )
        }
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 32.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Text("No saved runs", color = Ink, style = SectionTitle)
            Text(
                "Tap Save run on a results screen and it will show up here.",
                color = InkSecondary,
                style = Meta,
                textAlign = TextAlign.Center,
            )
        }
    }
}

@Composable
private fun SavedRunCard(
    run: SavedRunEntity,
    confirming: Boolean,
    onAskDelete: () -> Unit,
    onCancelDelete: () -> Unit,
    onConfirmDelete: () -> Unit,
    onAnalyze: () -> Unit,
    onOpen: () -> Unit,
    onReplay: () -> Unit,
) {
    val game = remember(run.game) {
        runCatching { LotteryGame.valueOf(run.game) }.getOrDefault(LotteryGame.POWERBALL)
    }
    val jackpotHit = run.winsJackpot > 0L
    val net = run.totalPayout - run.spent
    val playsPerDraw = estimatedPlaysPerDraw(run, game)
    val perYear = if (game == LotteryGame.POWERBALL) 156L else 104L
    val markFill = when (game) {
        LotteryGame.POWERBALL -> PowerballRed
        LotteryGame.MEGA_MILLIONS -> MegaMillionsGold
        LotteryGame.SUPERLOTTO_PLUS -> SuperLottoBlue
    }
    val markInk = if (game == LotteryGame.MEGA_MILLIONS) OnAccent else Ink

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(20.dp))
            .background(Surface)
            .border(1.dp, Border, RoundedCornerShape(20.dp))
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.Top,
        ) {
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .clip(CircleShape)
                    .background(markFill),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    game.mark(),
                    color = markInk,
                    fontFamily = SpaceGrotesk,
                    fontWeight = FontWeight.Bold,
                    fontSize = 15.sp,
                )
            }
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(3.dp),
            ) {
                if (jackpotHit) {
                    Row(
                        modifier = Modifier
                            .padding(bottom = 2.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .background(JackpotBadgeFill)
                            .padding(start = 6.dp, end = 8.dp, top = 3.dp, bottom = 3.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        StarIcon(Accent)
                        Text(
                            "JACKPOT HIT",
                            color = Accent,
                            fontFamily = Inter,
                            fontWeight = FontWeight.Bold,
                            fontSize = 11.sp,
                            letterSpacing = 0.04.em,
                        )
                    }
                }
                Text(run.name, color = Ink, style = SectionTitle)
                Text(
                    runKindLabel(run.drawCount, playsPerDraw, perYear, jackpotHit),
                    color = InkSecondary,
                    style = Caption,
                )
                Text(
                    "Jackpot value used: ${formatExactDollars(run.jackpotUsed)}",
                    color = InkMuted,
                    style = Caption,
                )
            }
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .clip(CircleShape)
                    .semantics { contentDescription = "Delete this run" }
                    .clickable(onClick = onAskDelete),
                contentAlignment = Alignment.Center,
            ) {
                TrashIcon(InkMuted)
            }
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            StatColumn(
                label = "Draws",
                value = formatCompactDraws(run.drawCount),
                valueColor = Ink,
                modifier = Modifier.weight(1f),
            )
            StatColumn(
                label = "Spent",
                value = formatMoney(run.spent),
                valueColor = Ink,
                modifier = Modifier.weight(1f),
            )
            if (jackpotHit) {
                val years = (run.drawCount / perYear).coerceAtLeast(1L)
                StatColumn(
                    label = "Years",
                    value = formatCount(years),
                    valueColor = Ink,
                    modifier = Modifier.weight(1f),
                )
            } else {
                StatColumn(
                    label = "Net",
                    value = formatMoney(net),
                    valueColor = if (net < 0L) Loss else Win,
                    modifier = Modifier.weight(1f),
                )
            }
        }
        if (confirming) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .background(DeleteBoxFill)
                    .border(1.dp, DeleteBoxBorder, RoundedCornerShape(14.dp))
                    .padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Text(
                    "Delete this run? Its totals and analysis will be gone.",
                    color = Ink,
                    style = Meta,
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .height(44.dp)
                            .clip(RoundedCornerShape(22.dp))
                            .border(1.dp, BorderStrong, RoundedCornerShape(22.dp))
                            .clickable(onClick = onCancelDelete),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text("Cancel", color = Ink, style = Price, maxLines = 1, softWrap = false)
                    }
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .height(44.dp)
                            .clip(RoundedCornerShape(22.dp))
                            .background(PowerballRed)
                            .clickable(onClick = onConfirmDelete),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text("Delete", color = Color.White, style = Price, maxLines = 1, softWrap = false)
                    }
                }
            }
        } else {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Row(
                    modifier = Modifier
                        .weight(1f)
                        .height(44.dp)
                        .clip(RoundedCornerShape(22.dp))
                        .border(1.dp, Accent, RoundedCornerShape(22.dp))
                        .clickable(onClick = onAnalyze),
                    horizontalArrangement = Arrangement.spacedBy(6.dp, Alignment.CenterHorizontally),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    AnalyzeBarsIcon(Accent)
                    Text("Analyze", color = Accent, style = Price, maxLines = 1, softWrap = false)
                }
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .height(44.dp)
                        .clip(RoundedCornerShape(22.dp))
                        .border(1.dp, BorderStrong, RoundedCornerShape(22.dp))
                        .clickable(onClick = onOpen),
                    contentAlignment = Alignment.Center,
                ) {
                    Text("Open", color = Ink, style = Price, maxLines = 1, softWrap = false)
                }
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .height(44.dp)
                        .clip(RoundedCornerShape(22.dp))
                        .border(1.dp, BorderStrong, RoundedCornerShape(22.dp))
                        .clickable(onClick = onReplay),
                    contentAlignment = Alignment.Center,
                ) {
                    Text("Replay", color = Ink, style = Price, maxLines = 1, softWrap = false)
                }
            }
        }
    }
}

@Composable
private fun StatColumn(
    label: String,
    value: String,
    valueColor: Color,
    modifier: Modifier = Modifier,
) {
    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Text(label, color = InkSecondary, style = Caption)
        Text(value, color = valueColor, style = InlineNumber, maxLines = 1, softWrap = false)
    }
}

@Composable
private fun AnalyzeBarsIcon(tint: Color) {
    Canvas(modifier = Modifier.size(16.dp)) {
        val stroke = 1.6.dp.toPx()
        val w = size.width
        val h = size.height
        drawLine(tint, Offset(w * 0.18f, h * 0.84f), Offset(w * 0.18f, h * 0.42f), stroke, StrokeCap.Round)
        drawLine(tint, Offset(w * 0.44f, h * 0.84f), Offset(w * 0.44f, h * 0.16f), stroke, StrokeCap.Round)
        drawLine(tint, Offset(w * 0.70f, h * 0.84f), Offset(w * 0.70f, h * 0.54f), stroke, StrokeCap.Round)
        drawLine(tint, Offset(w * 0.08f, h * 0.84f), Offset(w * 0.92f, h * 0.84f), stroke, StrokeCap.Round)
    }
}

@Composable
private fun TrashIcon(tint: Color) {
    Canvas(modifier = Modifier.size(18.dp)) {
        val stroke = Stroke(width = 1.6.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round)
        val w = size.width
        val h = size.height
        drawLine(tint, Offset(w * 0.17f, h * 0.29f), Offset(w * 0.83f, h * 0.29f), stroke.width, StrokeCap.Round)
        val handle = Path().apply {
            moveTo(w * 0.37f, h * 0.29f)
            lineTo(w * 0.37f, h * 0.17f)
            lineTo(w * 0.63f, h * 0.17f)
            lineTo(w * 0.63f, h * 0.29f)
        }
        drawPath(handle, tint, style = stroke)
        val body = Path().apply {
            moveTo(w * 0.25f, h * 0.29f)
            lineTo(w * 0.30f, h * 0.83f)
            lineTo(w * 0.70f, h * 0.83f)
            lineTo(w * 0.75f, h * 0.29f)
        }
        drawPath(body, tint, style = stroke)
        drawLine(tint, Offset(w * 0.42f, h * 0.46f), Offset(w * 0.42f, h * 0.70f), stroke.width, StrokeCap.Round)
        drawLine(tint, Offset(w * 0.58f, h * 0.46f), Offset(w * 0.58f, h * 0.70f), stroke.width, StrokeCap.Round)
    }
}

@Composable
private fun StarIcon(tint: Color) {
    Canvas(modifier = Modifier.size(12.dp)) {
        val w = size.width
        val h = size.height
        val path = Path().apply {
            moveTo(w * 0.50f, h * 0.08f)
            lineTo(w * 0.62f, h * 0.36f)
            lineTo(w * 0.92f, h * 0.38f)
            lineTo(w * 0.69f, h * 0.58f)
            lineTo(w * 0.76f, h * 0.88f)
            lineTo(w * 0.50f, h * 0.72f)
            lineTo(w * 0.24f, h * 0.88f)
            lineTo(w * 0.31f, h * 0.58f)
            lineTo(w * 0.08f, h * 0.38f)
            lineTo(w * 0.38f, h * 0.36f)
            close()
        }
        drawPath(path, tint)
    }
}

internal fun estimatedPlaysPerDraw(run: SavedRunEntity, game: LotteryGame): Long {
    val denom = run.drawCount * game.ticketPrice
    if (denom <= 0L) return 1L
    return (run.spent / denom).coerceAtLeast(1L)
}

private fun runKindLabel(draws: Long, playsPerDraw: Long, perYear: Long, jackpotHit: Boolean): String {
    val playsLabel = if (playsPerDraw == 1L) "1 line" else "$playsPerDraw lines"
    val modeLabel = when {
        jackpotHit -> "Until jackpot"
        draws == 1L -> "1 draw"
        draws >= perYear && draws % perYear == 0L -> {
            val years = draws / perYear
            if (years == 1L) "1 year of draws" else "${formatCount(years)} years of draws"
        }
        else -> "${formatCount(draws)} draws"
    }
    return "$modeLabel · $playsLabel"
}

private fun formatCompactDraws(draws: Long): String {
    return when {
        draws >= 1_000_000L -> String.format(Locale.US, "%.1fM", draws / 1_000_000.0)
        else -> formatCount(draws)
    }
}

private fun formatExactDollars(amount: Long): String {
    if (amount <= 0L) return "not set"
    return "$" + formatCount(amount)
}
