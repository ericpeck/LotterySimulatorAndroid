package com.lotterysimulator.ui.settings

import android.content.Intent
import android.net.Uri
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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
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
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.lotterysimulator.data.runs.LotteryDatabase
import com.lotterysimulator.data.runs.SavedRunRepository
import com.lotterysimulator.data.settings.SettingsStore
import com.lotterysimulator.data.settings.SimSpeed
import com.lotterysimulator.data.settings.SimulatorSettings
import com.lotterysimulator.domain.LotteryGame
import com.lotterysimulator.ui.BackChevronButton
import com.lotterysimulator.ui.displayName
import com.lotterysimulator.ui.formatCount
import com.lotterysimulator.ui.mark
import com.lotterysimulator.ui.theme.Accent
import com.lotterysimulator.ui.theme.Background
import com.lotterysimulator.ui.theme.Border
import com.lotterysimulator.ui.theme.BorderStrong
import com.lotterysimulator.ui.theme.Caption
import com.lotterysimulator.ui.theme.Ink
import com.lotterysimulator.ui.theme.InkMuted
import com.lotterysimulator.ui.theme.InkSecondary
import com.lotterysimulator.ui.theme.Inter
import com.lotterysimulator.ui.theme.Loss
import com.lotterysimulator.ui.theme.MegaMillionsGold
import com.lotterysimulator.ui.theme.Meta
import com.lotterysimulator.ui.theme.MetaLabel
import com.lotterysimulator.ui.theme.OnAccent
import com.lotterysimulator.ui.theme.PowerballRed
import com.lotterysimulator.ui.theme.Price
import com.lotterysimulator.ui.theme.RowLabel
import com.lotterysimulator.ui.theme.ScreenTitle
import com.lotterysimulator.ui.theme.SectionLabel as SectionLabelStyle
import com.lotterysimulator.ui.theme.SectionTitle
import com.lotterysimulator.ui.theme.Segment
import com.lotterysimulator.ui.theme.SpaceGrotesk
import com.lotterysimulator.ui.theme.StepperValue
import com.lotterysimulator.ui.theme.SuperLottoBlue
import com.lotterysimulator.ui.theme.Surface
import com.lotterysimulator.ui.theme.Win
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private val SoftText = Color(0xFFD5DAE5)
private val DangerBorder = Color(0xFF5A2A33)

private enum class ClearState { IDLE, CONFIRM, DONE }

@Composable
fun SettingsScreen(onBack: () -> Unit, modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val store = remember { SettingsStore(context) }
    val repository = remember {
        SavedRunRepository(LotteryDatabase.get(context).savedRunDao())
    }
    val savedRuns by repository.observeAll().collectAsState(initial = emptyList())

    var saved by remember { mutableStateOf(SimulatorSettings()) }
    var draft by remember { mutableStateOf(SimulatorSettings()) }
    var loaded by remember { mutableStateOf(false) }
    var justSaved by remember { mutableStateOf(false) }
    var clearState by remember { mutableStateOf(ClearState.IDLE) }

    LaunchedEffect(Unit) {
        val current = store.load()
        saved = current
        draft = current
        loaded = true
    }

    val dirty = loaded && draft != saved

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
            BackChevronButton(onClick = onBack, contentDescription = "Back")
            Text("Settings", color = Ink, style = ScreenTitle, modifier = Modifier.weight(1f))
            val saveFill = if (dirty) Accent else Color.Transparent
            val saveText = if (dirty) OnAccent else if (justSaved) Win else InkMuted
            val saveBorder = if (dirty) Accent else BorderStrong
            Box(
                modifier = Modifier
                    .padding(end = 8.dp)
                    .height(40.dp)
                    .clip(RoundedCornerShape(20.dp))
                    .background(saveFill)
                    .border(1.dp, saveBorder, RoundedCornerShape(20.dp))
                    .clickable(enabled = dirty) {
                        scope.launch {
                            store.save(draft)
                            saved = draft
                            justSaved = true
                        }
                    }
                    .padding(horizontal = 18.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = if (dirty) "Save" else if (justSaved) "Saved" else "Save",
                    color = saveText,
                    style = Price,
                    maxLines = 1,
                    softWrap = false,
                )
            }
        }

        Column(
            modifier = Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState())
                .padding(start = 16.dp, end = 16.dp, bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(18.dp),
        ) {
            SettingsSection("Defaults") {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Game", color = Ink, style = RowLabel)
                    SegmentedBar(
                        labels = listOf("Powerball", "Mega Millions", "SuperLotto"),
                        selectedIndex = draft.defaultGame.ordinal,
                        onPick = { index ->
                            draft = draft.copy(defaultGame = LotteryGame.entries[index])
                            justSaved = false
                        },
                    )
                }
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Simulation speed", color = Ink, style = RowLabel)
                    SegmentedBar(
                        labels = listOf("Watch", "Fast", "Max"),
                        selectedIndex = draft.speed.ordinal,
                        onPick = { index ->
                            draft = draft.copy(speed = SimSpeed.entries[index])
                            justSaved = false
                        },
                    )
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text("Quick picks on a new ticket", color = Ink, style = RowLabel)
                        Text("Fresh random numbers every draw", color = InkSecondary, style = Caption)
                    }
                    CircleStepButton("−", "Fewer quick picks") {
                        draft = draft.copy(quickPicksPerDraw = (draft.quickPicksPerDraw - 1).coerceIn(0, 20))
                        justSaved = false
                    }
                    Text(
                        draft.quickPicksPerDraw.toString(),
                        color = Ink,
                        style = StepperValue,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.width(28.dp),
                    )
                    CircleStepButton("+", "More quick picks") {
                        draft = draft.copy(quickPicksPerDraw = (draft.quickPicksPerDraw + 1).coerceIn(0, 20))
                        justSaved = false
                    }
                }
            }

            SettingsSection("Time") {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text("Use each game's real schedule", color = Ink, style = RowLabel)
                        Text(
                            "Powerball 3 draws a week, Mega Millions and SuperLotto Plus 2",
                            color = InkSecondary,
                            style = Caption,
                        )
                    }
                    Switch(
                        checked = draft.realSchedule,
                        onCheckedChange = { checked ->
                            draft = draft.copy(realSchedule = checked)
                            justSaved = false
                        },
                        colors = SwitchDefaults.colors(
                            checkedTrackColor = Accent,
                            checkedThumbColor = OnAccent,
                            uncheckedTrackColor = BorderStrong,
                            uncheckedThumbColor = SoftText,
                            uncheckedBorderColor = Color.Transparent,
                        ),
                    )
                }
                if (!draft.realSchedule) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Text("Draws per week", color = Ink, style = RowLabel, modifier = Modifier.weight(1f))
                        CircleStepButton("−", "Fewer draws per week") {
                            draft = draft.copy(drawsPerWeek = (draft.drawsPerWeek - 1).coerceIn(1, 7))
                            justSaved = false
                        }
                        Text(
                            draft.drawsPerWeek.toString(),
                            color = Ink,
                            style = StepperValue,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.width(28.dp),
                        )
                        CircleStepButton("+", "More draws per week") {
                            draft = draft.copy(drawsPerWeek = (draft.drawsPerWeek + 1).coerceIn(1, 7))
                            justSaved = false
                        }
                    }
                }
                Text(
                    if (draft.realSchedule) {
                        "Years in results follow each game's draw days."
                    } else {
                        val dpw = draft.drawsPerWeek
                        "Every game counts $dpw ${if (dpw == 1) "draw" else "draws"} a week, or ${dpw * 52} a year."
                    },
                    color = InkMuted,
                    style = Caption,
                )
            }

            SettingsSection("Prizes") {
                Text(
                    "Powerball and Mega Millions use the standard national prize amounts from each game's rules. SuperLotto Plus uses its fixed $1 and $2 prizes and scales the rest with the jackpot.",
                    color = InkSecondary,
                    style = Caption,
                )
                Box(modifier = Modifier.fillMaxWidth().height(1.dp).background(Border))
                Text("Jackpot value for each game", color = Ink, style = RowLabel)
                JackpotFieldRow(
                    game = LotteryGame.POWERBALL,
                    amount = draft.powerballJackpot,
                    onChange = { value ->
                        draft = draft.copy(powerballJackpot = value)
                        justSaved = false
                    },
                )
                JackpotFieldRow(
                    game = LotteryGame.MEGA_MILLIONS,
                    amount = draft.megaMillionsJackpot,
                    onChange = { value ->
                        draft = draft.copy(megaMillionsJackpot = value)
                        justSaved = false
                    },
                )
                JackpotFieldRow(
                    game = LotteryGame.SUPERLOTTO_PLUS,
                    amount = draft.superLottoJackpot,
                    onChange = { value ->
                        draft = draft.copy(superLottoJackpot = value)
                        justSaved = false
                    },
                )
                Box(
                    modifier = Modifier
                        .height(36.dp)
                        .clip(RoundedCornerShape(18.dp))
                        .border(1.dp, BorderStrong, RoundedCornerShape(18.dp))
                        .clickable {
                            draft = draft.copy(
                                powerballJackpot = LotteryGame.POWERBALL.defaultJackpot,
                                megaMillionsJackpot = LotteryGame.MEGA_MILLIONS.defaultJackpot,
                                superLottoJackpot = LotteryGame.SUPERLOTTO_PLUS.defaultJackpot,
                            )
                            justSaved = false
                        }
                        .padding(horizontal = 14.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Text("Reset to each game's minimum", color = Ink, style = MetaLabel)
                }
                Text(
                    "Advertised jackpot, before taxes. Each game starts at its minimum: Powerball $20M, Mega Millions $50M, SuperLotto Plus $7M. Every run records the value it used, so changing it later never changes past results.",
                    color = InkMuted,
                    style = Caption,
                )
            }

            SettingsSection("Data") {
                if (clearState == ClearState.CONFIRM) {
                    Text(
                        "Delete all ${savedRuns.size} saved ${if (savedRuns.size == 1) "run" else "runs"}? This can't be undone.",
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
                                .clickable { clearState = ClearState.IDLE },
                            contentAlignment = Alignment.Center,
                        ) {
                            Text("Cancel", color = Ink, style = Price)
                        }
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .height(44.dp)
                                .clip(RoundedCornerShape(22.dp))
                                .background(PowerballRed)
                                .clickable {
                                    clearState = ClearState.DONE
                                    scope.launch {
                                        withContext(Dispatchers.IO) {
                                            repository.clearAll()
                                        }
                                    }
                                },
                            contentAlignment = Alignment.Center,
                        ) {
                            Text("Delete all", color = Color.White, style = Price)
                        }
                    }
                } else {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .clip(RoundedCornerShape(24.dp))
                            .border(1.dp, DangerBorder, RoundedCornerShape(24.dp))
                            .clickable(enabled = clearState != ClearState.DONE) {
                                clearState = ClearState.CONFIRM
                            },
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            if (clearState == ClearState.DONE) "Saved runs cleared" else "Clear all saved runs",
                            color = Loss,
                            style = Price,
                        )
                    }
                }
            }

            SettingsSection("About") {
                Text(
                    "This app is a simulation only. No tickets are bought and nothing is wagered. It is not affiliated with or endorsed by the California Lottery, Powerball or Mega Millions.",
                    color = SoftText,
                    style = Meta,
                    lineHeight = 20.sp,
                )
                Text(
                    "Odds and prize tables as of December 2026 · Version 0.1",
                    color = InkMuted,
                    style = Caption,
                )
            }

            SettingsSection("Get help") {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text("Worried about your gambling?", color = Ink, style = SectionTitle)
                    Text(
                        "Free, confidential help is available any time, day or night, for you or someone close to you.",
                        color = SoftText,
                        style = Meta,
                        lineHeight = 20.sp,
                    )
                }
                HelpActionRow(
                    title = "Call 1-800-GAMBLER",
                    subtitle = "1-800-426-2537 · 24/7",
                    primary = true,
                    icon = { tint -> PhoneIcon(tint) },
                    onClick = {
                        context.startActivity(Intent(Intent.ACTION_DIAL, Uri.parse("tel:18004262537")))
                    },
                )
                HelpActionRow(
                    title = "Text SUPPORT to 53342",
                    subtitle = "Standard message rates may apply",
                    primary = false,
                    icon = { tint -> MessageIcon(tint) },
                    onClick = {
                        val intent = Intent(Intent.ACTION_SENDTO, Uri.parse("smsto:53342")).apply {
                            putExtra("sms_body", "SUPPORT")
                        }
                        context.startActivity(intent)
                    },
                )
                HelpActionRow(
                    title = "Chat online",
                    subtitle = "800gambler.chat",
                    primary = false,
                    icon = { tint -> GlobeIcon(tint) },
                    onClick = {
                        context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse("https://800gambler.chat")))
                    },
                )
                Text(
                    "Gamblers Anonymous runs free support groups, and Gam-Anon supports family and friends. If you're in crisis, call or text 988. Source: California Department of Public Health, Office of Problem Gambling.",
                    color = InkSecondary,
                    style = Caption,
                )
            }
        }
    }
}

@Composable
private fun SettingsSection(
    title: String,
    content: @Composable () -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(
            title.uppercase(),
            color = InkMuted,
            style = SectionLabelStyle,
            modifier = Modifier.padding(horizontal = 4.dp),
        )
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(16.dp))
                .background(Surface)
                .border(1.dp, Border, RoundedCornerShape(16.dp))
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            content()
        }
    }
}

@Composable
private fun SegmentedBar(
    labels: List<String>,
    selectedIndex: Int,
    onPick: (Int) -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(22.dp))
            .background(Background)
            .padding(4.dp),
        horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        labels.forEachIndexed { index, label ->
            val selected = index == selectedIndex
            Box(
                modifier = Modifier
                    .weight(1f)
                    .height(40.dp)
                    .clip(RoundedCornerShape(18.dp))
                    .background(if (selected) Segment else Color.Transparent)
                    .clickable { onPick(index) },
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    label,
                    color = if (selected) Ink else InkSecondary,
                    style = MetaLabel,
                    textAlign = TextAlign.Center,
                    lineHeight = 15.sp,
                )
            }
        }
    }
}

@Composable
private fun CircleStepButton(
    symbol: String,
    description: String,
    onClick: () -> Unit,
) {
    Box(
        modifier = Modifier
            .size(44.dp)
            .clip(CircleShape)
            .border(1.dp, BorderStrong, CircleShape)
            .semantics { contentDescription = description }
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Text(symbol, color = Ink, style = StepperValue)
    }
}

@Composable
private fun JackpotFieldRow(
    game: LotteryGame,
    amount: Long,
    onChange: (Long) -> Unit,
) {
    val dotFill = when (game) {
        LotteryGame.POWERBALL -> PowerballRed
        LotteryGame.MEGA_MILLIONS -> MegaMillionsGold
        LotteryGame.SUPERLOTTO_PLUS -> SuperLottoBlue
    }
    val dotInk = if (game == LotteryGame.MEGA_MILLIONS) OnAccent else Ink
    val formatted = formatCount(amount)

    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Box(
            modifier = Modifier
                .size(28.dp)
                .clip(CircleShape)
                .background(dotFill),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                game.mark(),
                color = dotInk,
                fontFamily = SpaceGrotesk,
                fontWeight = FontWeight.Bold,
                fontSize = 10.sp,
            )
        }
        Text(
            game.displayName(),
            color = SoftText,
            style = Meta,
            modifier = Modifier.width(92.dp),
        )
        Row(
            modifier = Modifier
                .weight(1f)
                .height(44.dp)
                .clip(RoundedCornerShape(12.dp))
                .background(Background)
                .border(1.dp, BorderStrong, RoundedCornerShape(12.dp))
                .padding(horizontal = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Text("$", color = InkMuted, style = Meta)
            BasicTextField(
                value = formatted,
                onValueChange = { raw ->
                    onChange(parseJackpotDollars(raw))
                },
                singleLine = true,
                textStyle = TextStyle(
                    fontFamily = Inter,
                    fontWeight = FontWeight.Normal,
                    fontSize = 15.sp,
                    color = Ink,
                ),
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                cursorBrush = SolidColor(Accent),
                modifier = Modifier.fillMaxWidth(),
            )
        }
    }
}

internal fun parseJackpotDollars(input: String): Long {
    val digits = input.filter { it.isDigit() }.take(12)
    if (digits.isEmpty()) return 0L
    return digits.toLongOrNull()?.coerceAtMost(999_999_999_999L) ?: 0L
}

@Composable
private fun HelpActionRow(
    title: String,
    subtitle: String,
    primary: Boolean,
    icon: @Composable (Color) -> Unit,
    onClick: () -> Unit,
) {
    val fill = if (primary) Accent else Color.Transparent
    val titleColor = if (primary) OnAccent else Ink
    val subColor = if (primary) OnAccent else InkSecondary
    val borderColor = if (primary) Accent else BorderStrong
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 52.dp)
            .clip(RoundedCornerShape(14.dp))
            .background(fill)
            .border(1.dp, borderColor, RoundedCornerShape(14.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        icon(titleColor)
        Column {
            Text(title, color = titleColor, style = Price, fontSize = 15.sp)
            Text(subtitle, color = subColor, style = Caption)
        }
    }
}

@Composable
private fun PhoneIcon(tint: Color) {
    Canvas(modifier = Modifier.size(20.dp)) {
        val w = size.width
        val h = size.height
        val path = Path().apply {
            moveTo(w * 0.22f, h * 0.16f)
            lineTo(w * 0.38f, h * 0.16f)
            lineTo(w * 0.46f, h * 0.36f)
            lineTo(w * 0.36f, h * 0.44f)
            lineTo(w * 0.56f, h * 0.64f)
            lineTo(w * 0.64f, h * 0.54f)
            lineTo(w * 0.84f, h * 0.62f)
            lineTo(w * 0.84f, h * 0.78f)
            quadraticTo(w * 0.84f, h * 0.86f, w * 0.74f, h * 0.86f)
            quadraticTo(w * 0.22f, h * 0.78f, w * 0.14f, h * 0.26f)
            quadraticTo(w * 0.14f, h * 0.16f, w * 0.22f, h * 0.16f)
            close()
        }
        drawPath(path, tint, style = Stroke(width = 1.8.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round))
    }
}

@Composable
private fun MessageIcon(tint: Color) {
    Canvas(modifier = Modifier.size(20.dp)) {
        val w = size.width
        val h = size.height
        val path = Path().apply {
            moveTo(w * 0.16f, h * 0.20f)
            lineTo(w * 0.84f, h * 0.20f)
            lineTo(w * 0.84f, h * 0.68f)
            lineTo(w * 0.38f, h * 0.68f)
            lineTo(w * 0.16f, h * 0.84f)
            close()
        }
        drawPath(path, tint, style = Stroke(width = 1.8.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round))
    }
}

@Composable
private fun GlobeIcon(tint: Color) {
    Canvas(modifier = Modifier.size(20.dp)) {
        val stroke = Stroke(width = 1.6.dp.toPx(), cap = StrokeCap.Round)
        val r = size.minDimension * 0.38f
        drawCircle(tint, radius = r, center = center, style = stroke)
        drawLine(tint, Offset(center.x - r, center.y), Offset(center.x + r, center.y), stroke.width)
        drawOval(
            color = tint,
            topLeft = Offset(center.x - r * 0.45f, center.y - r),
            size = Size(r * 0.9f, r * 2f),
            style = stroke,
        )
    }
}
