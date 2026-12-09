package com.lotterysimulator.ui.save

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.lotterysimulator.data.runs.LotteryDatabase
import com.lotterysimulator.data.runs.SavedRunRepository
import com.lotterysimulator.ui.PrimaryButton
import com.lotterysimulator.ui.RunSummary
import com.lotterysimulator.ui.SecondaryButton
import com.lotterysimulator.ui.displayName
import com.lotterysimulator.ui.formatCount
import com.lotterysimulator.ui.formatMoney
import com.lotterysimulator.ui.theme.Accent
import com.lotterysimulator.ui.theme.Background
import com.lotterysimulator.ui.theme.BorderStrong
import com.lotterysimulator.ui.theme.Ink
import com.lotterysimulator.ui.theme.Meta
import com.lotterysimulator.ui.theme.ScreenTitle
import com.lotterysimulator.ui.theme.TableText
import com.lotterysimulator.ui.theme.InkMuted
import com.lotterysimulator.ui.theme.InkSecondary
import com.lotterysimulator.ui.theme.Surface
import com.lotterysimulator.ui.theme.Win
import com.lotterysimulator.ui.toTotals
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@Composable
fun SaveRunScreen(
    summary: RunSummary,
    onSaved: () -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val repository = remember {
        SavedRunRepository(LotteryDatabase.get(context).savedRunDao())
    }
    var name by remember { mutableStateOf(defaultName(summary)) }
    var saving by remember { mutableStateOf(false) }
    var message by remember { mutableStateOf("") }
    Column(
        modifier = modifier
            .fillMaxSize()
            .background(Background)
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text("Save run", color = Ink, style = ScreenTitle)
        Text(
            "${summary.game.displayName()} · ${formatCount(summary.drawCount)} draws · ${formatMoney(summary.totalPayout)} won back",
            color = InkSecondary,
            style = TableText,
        )
        Text(
            "Saves your totals, curve samples, milestones, ticket lines, and top wins (~6 KB per run).",
            color = InkMuted,
            style = Meta,
        )
        OutlinedTextField(
            value = name,
            onValueChange = { name = it },
            label = { Text("Name") },
            singleLine = true,
            enabled = message.isEmpty(),
            modifier = Modifier.fillMaxWidth(),
            colors = OutlinedTextFieldDefaults.colors(
                focusedTextColor = Ink,
                unfocusedTextColor = Ink,
                focusedBorderColor = Accent,
                unfocusedBorderColor = BorderStrong,
                focusedLabelColor = InkSecondary,
                unfocusedLabelColor = InkMuted,
                cursorColor = Accent,
                focusedContainerColor = Surface,
                unfocusedContainerColor = Surface,
            ),
        )
        if (message.isNotEmpty()) {
            Text(message, color = Win, style = TableText)
            PrimaryButton(text = "View history", onClick = onSaved)
        } else {
            PrimaryButton(
                text = if (saving) "Saving" else "Save",
                enabled = !saving && name.isNotBlank(),
                onClick = {
                    saving = true
                    scope.launch {
                        val id = withContext(Dispatchers.IO) {
                            repository.save(summary.toTotals(), name.trim(), snapshot = summary.snapshot)
                        }
                        message = "Saved. This run is number $id in History."
                        saving = false
                    }
                },
            )
        }
        SecondaryButton(text = "Back to results", onClick = onBack, enabled = !saving)
    }
}

private fun defaultName(summary: RunSummary): String {
    val stamp = DateTimeFormatter.ofPattern("MMM d, yyyy · h:mm a", Locale.US)
        .format(Instant.now().atZone(ZoneId.systemDefault()))
    return "$stamp · ${summary.game.displayName()}"
}
