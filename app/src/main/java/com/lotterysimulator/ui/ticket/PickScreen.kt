package com.lotterysimulator.ui.ticket

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.unit.dp
import com.lotterysimulator.domain.LotteryGame
import com.lotterysimulator.domain.duplicatePickMessage
import com.lotterysimulator.domain.lineError
import com.lotterysimulator.domain.quickPick
import com.lotterysimulator.ui.PrimaryButton
import com.lotterysimulator.ui.SecondaryButton
import com.lotterysimulator.ui.bonusName
import com.lotterysimulator.ui.theme.Accent
import com.lotterysimulator.ui.theme.Background
import com.lotterysimulator.ui.theme.Border
import com.lotterysimulator.ui.theme.Ink
import com.lotterysimulator.ui.theme.Meta
import com.lotterysimulator.ui.theme.MetaLabel
import com.lotterysimulator.ui.theme.NavLabel
import com.lotterysimulator.ui.theme.ScreenTitle
import com.lotterysimulator.ui.theme.InkMuted
import com.lotterysimulator.ui.theme.InkSecondary
import com.lotterysimulator.ui.theme.MegaMillionsGold
import com.lotterysimulator.ui.theme.OnAccent
import com.lotterysimulator.ui.theme.PowerballRed
import com.lotterysimulator.ui.theme.SuperLottoBlue
import com.lotterysimulator.ui.theme.Surface

@Composable
fun PickScreen(
    game: LotteryGame,
    initial: IntArray?,
    onCancel: () -> Unit,
    onSave: (IntArray) -> Unit,
    existingLines: List<List<Int>> = emptyList(),
    editingIndex: Int? = null,
    initialIsQuickPick: Boolean = false,
    onSaveWithOrigin: ((IntArray, Boolean) -> Unit)? = null,
    modifier: Modifier = Modifier,
) {
    var whites by remember(game, initial) {
        mutableStateOf(initial?.take(5)?.toSet() ?: emptySet())
    }
    var bonus by remember(game, initial) {
        mutableStateOf(initial?.getOrNull(5))
    }
    var isQuickPick by remember(game, initial, initialIsQuickPick) {
        mutableStateOf(initialIsQuickPick)
    }
    val error = lineError(game, whites.sorted(), bonus)
    val chosenBonus = bonus
    val duplicate = if (error == null && chosenBonus != null) {
        duplicatePickMessage(existingLines, whites.sorted() + chosenBonus, editingIndex)
    } else {
        null
    }
    val message = error ?: duplicate
    val bonusColor = when (game) {
        LotteryGame.POWERBALL -> PowerballRed
        LotteryGame.MEGA_MILLIONS -> MegaMillionsGold
        LotteryGame.SUPERLOTTO_PLUS -> SuperLottoBlue
    }
    val bonusNumberColor = if (game == LotteryGame.MEGA_MILLIONS) OnAccent else Ink
    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text("Edit a line", color = Ink, style = ScreenTitle)
        Text(
            "5 whites from 1 to ${game.whiteMax}, 1 ${game.bonusName()} from 1 to ${game.bonusMax}.",
            color = InkSecondary,
            style = Meta,
        )
        Text(
            message ?: "This line is ready.",
            color = if (message == null) Accent else InkMuted,
            style = Meta,
        )
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            SecondaryButton(
                text = "Quick pick",
                onClick = {
                    val picked = quickPick(game)
                    whites = picked.take(5).toSet()
                    bonus = picked[5]
                    isQuickPick = true
                },
                modifier = Modifier.weight(1f),
            )
            SecondaryButton(
                text = "Clear",
                onClick = {
                    whites = emptySet()
                    bonus = null
                    isQuickPick = false
                },
                modifier = Modifier.weight(1f),
            )
        }
        Text("White balls · ${whites.size} of 5", color = Ink, style = MetaLabel)
        NumberGrid(
            count = game.whiteMax,
            selected = whites,
            selectedColor = Ink,
            selectedContent = Background,
            onToggle = { number ->
                isQuickPick = false
                whites = if (number in whites) {
                    whites - number
                } else if (whites.size < 5) {
                    whites + number
                } else {
                    whites
                }
            },
        )
        Text("${game.bonusName()} · ${if (bonus == null) "0" else "1"} of 1", color = Ink, style = MetaLabel)
        NumberGrid(
            count = game.bonusMax,
            selected = bonus?.let { setOf(it) } ?: emptySet(),
            selectedColor = bonusColor,
            selectedContent = bonusNumberColor,
            onToggle = { number ->
                isQuickPick = false
                bonus = if (bonus == number) null else number
            },
        )
        PrimaryButton(
            text = "Save line",
            enabled = message == null,
            onClick = {
                val line = whites.sorted().toIntArray() + intArrayOf(bonus!!)
                if (duplicatePickMessage(existingLines, line.toList(), editingIndex) == null) {
                    if (onSaveWithOrigin != null) {
                        onSaveWithOrigin(line, isQuickPick)
                    } else {
                        onSave(line)
                    }
                }
            },
        )
        SecondaryButton(text = "Cancel", onClick = onCancel)
    }
}

@Composable
private fun NumberGrid(
    count: Int,
    selected: Set<Int>,
    selectedColor: androidx.compose.ui.graphics.Color,
    selectedContent: androidx.compose.ui.graphics.Color,
    onToggle: (Int) -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        (1..count).chunked(8).forEach { row ->
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                row.forEach { number ->
                    val on = number in selected
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .height(36.dp)
                            .clip(CircleShape)
                            .background(if (on) selectedColor else Surface)
                            .border(1.dp, if (on) selectedColor else Border, CircleShape)
                            .clickable { onToggle(number) },
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            number.toString(),
                            color = if (on) selectedContent else InkSecondary,
                            style = NavLabel,
                        )
                    }
                }
                repeat(8 - row.size) {
                    Box(modifier = Modifier.weight(1f))
                }
            }
        }
    }
}
