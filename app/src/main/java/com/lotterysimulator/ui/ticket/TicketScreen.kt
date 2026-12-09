package com.lotterysimulator.ui.ticket

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.lotterysimulator.data.settings.SettingsStore
import com.lotterysimulator.data.settings.RunLength
import com.lotterysimulator.data.settings.SimulatorSettings
import com.lotterysimulator.domain.LotteryGame
import com.lotterysimulator.domain.TicketEntry
import com.lotterysimulator.domain.WinTarget
import com.lotterysimulator.domain.freshQuickPick
import com.lotterysimulator.domain.quickPick
import com.lotterysimulator.domain.ticketError
import com.lotterysimulator.ui.PrimaryButton
import com.lotterysimulator.ui.SecondaryButton
import com.lotterysimulator.ui.displayName
import com.lotterysimulator.ui.formatCount
import com.lotterysimulator.ui.formatMoney
import com.lotterysimulator.ui.rulesLine
import com.lotterysimulator.ui.theme.Accent
import com.lotterysimulator.ui.theme.Background
import com.lotterysimulator.ui.theme.Border
import com.lotterysimulator.ui.theme.ButtonLabel
import com.lotterysimulator.ui.theme.Caption
import com.lotterysimulator.ui.theme.Ink
import com.lotterysimulator.ui.theme.Meta
import com.lotterysimulator.ui.theme.MetaLabel
import com.lotterysimulator.ui.theme.Price
import com.lotterysimulator.ui.theme.ScreenTitle
import com.lotterysimulator.ui.theme.InkMuted
import com.lotterysimulator.ui.theme.InkSecondary
import com.lotterysimulator.ui.theme.Loss
import com.lotterysimulator.ui.theme.MegaMillionsGold
import com.lotterysimulator.ui.theme.OnAccent
import com.lotterysimulator.ui.theme.PowerballRed
import com.lotterysimulator.ui.theme.SuperLottoBlue
import com.lotterysimulator.ui.theme.Segment
import com.lotterysimulator.ui.theme.Surface

private class LineEditor(val index: Int?, val seed: TicketEntry?)

@Composable
fun TicketScreen(
    game: LotteryGame,
    onBack: () -> Unit,
    onRunCapped: (lines: List<TicketEntry>, jackpot: Long, maxDraws: Long) -> Unit,
    onRunUntilWin: (lines: List<TicketEntry>, jackpot: Long, target: WinTarget) -> Unit,
    initialLines: List<TicketEntry> = emptyList(),
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val lines = remember(game) {
        mutableStateListOf<TicketEntry>().apply {
            initialLines.forEach { add(it.copy()) }
        }
    }
    var settings by remember { mutableStateOf(SimulatorSettings()) }
    var editor by remember { mutableStateOf<LineEditor?>(null) }
    var confirmed by remember(game) { mutableStateOf(initialLines.isNotEmpty()) }
    var runMode by remember { mutableStateOf(TicketRunMode.SET_DRAWS) }
    var setLength by remember { mutableStateOf(RunLength.TEN_YEARS) }
    var winTarget by remember { mutableStateOf(WinTarget.JACKPOT) }
    var message by remember(game) { mutableStateOf<String?>(null) }
    LaunchedEffect(game) {
        settings = SettingsStore(context).load()
    }
    val jackpot = settings.jackpot(game)
    val bonusColor = when (game) {
        LotteryGame.POWERBALL -> PowerballRed
        LotteryGame.MEGA_MILLIONS -> MegaMillionsGold
        LotteryGame.SUPERLOTTO_PLUS -> SuperLottoBlue
    }
    val bonusNumberColor = if (game == LotteryGame.MEGA_MILLIONS) OnAccent else Ink

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(Background)
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        val currentEditor = editor
        if (currentEditor != null) {
            PickScreen(
                game = game,
                initial = currentEditor.seed?.numbers,
                existingLines = lines.map { it.numbers.toList() },
                editingIndex = currentEditor.index,
                initialIsQuickPick = currentEditor.seed?.isQuickPick ?: false,
                onCancel = { editor = null },
                onSave = { line ->
                    val entry = TicketEntry(line, isQuickPick = false)
                    if (currentEditor.index == null) {
                        if (lines.size < 10) lines.add(entry)
                    } else {
                        lines[currentEditor.index] = entry
                    }
                    confirmed = false
                    message = null
                    editor = null
                },
                onSaveWithOrigin = { line, isQuickPick ->
                    val entry = TicketEntry(line, isQuickPick = isQuickPick)
                    if (currentEditor.index == null) {
                        if (lines.size < 10) lines.add(entry)
                    } else {
                        lines[currentEditor.index] = entry
                    }
                    confirmed = false
                    message = null
                    editor = null
                },
            )
        } else {
            val manualCount = lines.count { !it.isQuickPick }
            val quickPickCount = lines.count { it.isQuickPick }
            Text("Build your ticket", color = Ink, style = ScreenTitle)
            Text(game.displayName(), color = InkSecondary, style = Caption)
            Text(game.rulesLine(), color = InkSecondary, style = Meta)
            Text("${formatMoney(game.ticketPrice)} per play", color = Ink, style = Price)
            Text("Jackpot used: ${formatMoney(jackpot)}", color = InkMuted, style = Meta)
            Text(
                "${lines.size} of 10 lines · $manualCount my ${if (manualCount == 1) "line" else "lines"} · $quickPickCount quick ${if (quickPickCount == 1) "pick" else "picks"}",
                color = InkMuted,
                style = Caption,
            )
            var manualOrder = 0
            lines.forEachIndexed { index, entry ->
                val tag = if (entry.isQuickPick) {
                    "Quick pick"
                } else {
                    manualOrder += 1
                    "Line $manualOrder"
                }
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(Surface, RoundedCornerShape(16.dp))
                        .border(1.dp, Border, RoundedCornerShape(16.dp))
                        .padding(10.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Text(
                        tag,
                        color = if (entry.isQuickPick) Accent else InkSecondary,
                        style = Caption,
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        entry.numbers.take(5).forEach { ball ->
                            MiniBall(ball.toString(), Ink, Background)
                        }
                        MiniBall(entry.numbers[5].toString(), bonusColor, bonusNumberColor)
                        Spacer(modifier = Modifier.weight(1f))
                        Box(
                            modifier = Modifier
                                .heightIn(min = 44.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .clickable {
                                    editor = LineEditor(index, entry)
                                    confirmed = false
                                }
                                .padding(horizontal = 6.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text("Edit", color = InkSecondary, style = MetaLabel, maxLines = 1, softWrap = false)
                        }
                        Box(
                            modifier = Modifier
                                .heightIn(min = 44.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .clickable {
                                    lines.removeAt(index)
                                    confirmed = false
                                }
                                .padding(horizontal = 6.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text("Remove", color = Loss, style = MetaLabel, maxLines = 1, softWrap = false)
                        }
                    }
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                SecondaryButton(
                    text = "Pick numbers",
                    enabled = lines.size < 10,
                    onClick = { editor = LineEditor(null, null) },
                    modifier = Modifier.weight(1f),
                )
                SecondaryButton(
                    text = "Quick pick",
                    enabled = lines.size < 10,
                    onClick = {
                        val next = freshQuickPick(game, lines.map { it.numbers.toList() })
                        if (next == null) {
                            message = "That set is already picked"
                        } else {
                            lines.add(TicketEntry(next.toIntArray(), isQuickPick = true))
                            confirmed = false
                            message = null
                        }
                    },
                    modifier = Modifier.weight(1f),
                )
            }
            if (message != null) {
                Text(message!!, color = Loss, style = Meta)
            }
            if (!confirmed) {
                PrimaryButton(
                    text = "Confirm ticket",
                    onClick = {
                        val error = lines.map { it.numbers }.ticketError(game)
                        if (error == null) {
                            confirmed = true
                            message = "Ticket confirmed. You can start a run."
                        } else {
                            confirmed = false
                            message = error
                        }
                    },
                )
            } else {
                Text("Ticket confirmed.", color = AccentSafe, style = Meta)
                Text("Run", color = Ink, style = MetaLabel)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    TicketRunMode.entries.forEach { mode ->
                        val selected = mode == runMode
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .height(40.dp)
                                .clip(RoundedCornerShape(20.dp))
                                .background(if (selected) Segment else Surface)
                                .clickable { runMode = mode },
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(mode.label, color = if (selected) Ink else InkSecondary, style = MetaLabel)
                        }
                    }
                }
                when (runMode) {
                    TicketRunMode.ONE_DRAW -> Text("1 draw", color = InkMuted, style = Caption)
                    TicketRunMode.SET_DRAWS -> {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                            listOf(RunLength.ONE_YEAR, RunLength.TEN_YEARS, RunLength.FIFTY_YEARS, RunLength.ONE_MILLION)
                                .forEach { length ->
                                    val selected = length == setLength
                                    Box(
                                        modifier = Modifier
                                            .weight(1f)
                                            .height(40.dp)
                                            .clip(RoundedCornerShape(16.dp))
                                            .background(if (selected) Accent else Surface)
                                            .clickable { setLength = length },
                                        contentAlignment = Alignment.Center,
                                    ) {
                                        Text(
                                            length.shortLabel(),
                                            color = if (selected) OnAccent else Ink,
                                            style = MetaLabel,
                                        )
                                    }
                                }
                        }
                        val draws = setLength.drawCount(game, settings)
                        Text(
                            "${formatCount(draws)} draws · ${formatMoney(draws * lines.size * game.ticketPrice)} simulated spend",
                            color = InkMuted,
                            style = Caption,
                        )
                    }
                    TicketRunMode.UNTIL_WIN -> {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                            WinTarget.entries.forEach { target ->
                                val selected = target == winTarget
                                Box(
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(40.dp)
                                        .clip(RoundedCornerShape(16.dp))
                                        .background(if (selected) Accent else Surface)
                                        .clickable { winTarget = target },
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Text(target.label(), color = if (selected) OnAccent else Ink, style = MetaLabel)
                                }
                            }
                        }
                        Text(
                            "Stops when ${winTarget.label()} hits. No million-draw cap.",
                            color = InkMuted,
                            style = Caption,
                        )
                    }
                }
                PrimaryButton(
                    text = "Run simulation",
                    onClick = {
                        val saved = lines.toList()
                        when (runMode) {
                            TicketRunMode.ONE_DRAW -> onRunCapped(saved, jackpot, 1L)
                            TicketRunMode.SET_DRAWS -> onRunCapped(saved, jackpot, setLength.drawCount(game, settings))
                            TicketRunMode.UNTIL_WIN -> onRunUntilWin(saved, jackpot, winTarget)
                        }
                    },
                )
            }
            SecondaryButton(text = "Back", onClick = onBack)
        }
    }
}

private enum class TicketRunMode(val label: String) {
    ONE_DRAW("One draw"),
    SET_DRAWS("Set draws"),
    UNTIL_WIN("Until I win"),
}

private val AccentSafe = com.lotterysimulator.ui.theme.Accent

@Composable
private fun MiniBall(text: String, fill: androidx.compose.ui.graphics.Color, content: androidx.compose.ui.graphics.Color) {
    Box(
        modifier = Modifier
            .size(28.dp)
            .clip(CircleShape)
            .background(fill),
        contentAlignment = Alignment.Center,
    ) {
        Text(text, color = content, style = MetaLabel)
    }
}
