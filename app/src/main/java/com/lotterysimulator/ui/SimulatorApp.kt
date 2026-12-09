package com.lotterysimulator.ui

import androidx.activity.compose.BackHandler
import androidx.compose.runtime.Composable
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import com.lotterysimulator.data.settings.SettingsStore
import com.lotterysimulator.domain.LotteryGame
import com.lotterysimulator.domain.TicketEntry
import com.lotterysimulator.domain.WinTarget
import com.lotterysimulator.domain.freshQuickPick
import com.lotterysimulator.engine.RecordedDraw
import com.lotterysimulator.engine.RunTotals
import com.lotterysimulator.ui.analysis.AnalysisScreen
import com.lotterysimulator.ui.choose.ChooseGameScreen
import com.lotterysimulator.ui.history.HistoryScreen
import com.lotterysimulator.ui.history.estimatedPlaysPerDraw
import com.lotterysimulator.ui.odds.OddsScreen
import com.lotterysimulator.ui.results.ResultsScreen
import com.lotterysimulator.ui.run.LiveRunScreen
import com.lotterysimulator.ui.run.LiveRunState
import com.lotterysimulator.ui.save.SaveRunScreen
import com.lotterysimulator.ui.settings.SettingsScreen
import com.lotterysimulator.ui.singledraw.SingleDrawScreen
import com.lotterysimulator.ui.ticket.TicketScreen
import com.lotterysimulator.ui.wins.WinsScreen
import kotlinx.coroutines.launch

private sealed interface Destination {
    data object Choose : Destination
    data class Ticket(val game: LotteryGame, val initialLines: List<TicketEntry> = emptyList()) : Destination
    class Live(
        val game: LotteryGame,
        val entries: List<TicketEntry>,
        val jackpot: Long,
        val maxDraws: Long,
        val winTarget: WinTarget? = null,
        val watchMode: Boolean = false,
    ) : Destination {
        val state = LiveRunState(
            game = game,
            lines = entries.map { it.numbers.copyOf() },
            jackpot = jackpot,
            maxDraws = maxDraws,
            winTarget = winTarget,
            watchMode = watchMode,
            lineIsQuickPick = BooleanArray(entries.size) { index -> entries[index].isQuickPick },
        )
    }
    data object Odds : Destination
    data object Settings : Destination
    data class Results(
        val summary: RunSummary,
        val alreadySaved: Boolean,
        val entries: List<TicketEntry> = emptyList(),
        val maxDraws: Long = 0L,
        val winTarget: WinTarget? = null,
    ) : Destination
    data class Save(val summary: RunSummary) : Destination
    data object History : Destination
    data class Analysis(
        val summary: RunSummary,
        val samples: List<Long> = emptyList(),
    ) : Destination
    data class SingleDraw(val game: LotteryGame) : Destination
    data class Wins(
        val game: LotteryGame,
        val draws: List<RecordedDraw>,
        val totals: RunTotals,
        val entries: List<TicketEntry>,
    ) : Destination
}

@Composable
fun SimulatorApp(modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val stack = remember { mutableStateListOf<Destination>(Destination.Choose) }
    val current = stack.last()
    BackHandler(enabled = stack.size > 1) {
        val top = stack.last()
        if (top is Destination.Live) {
            top.state.cancelAndStop()
        }
        stack.removeAt(stack.lastIndex)
    }
    fun openTab(tab: Destination) {
        stack.clear()
        stack.add(Destination.Choose)
        if (tab != Destination.Choose) {
            stack.add(tab)
        }
    }
    when (current) {
        Destination.Choose -> ChooseGameScreen(
            onGame = { game -> stack.add(Destination.Ticket(game)) },
            onHistory = { openTab(Destination.History) },
            onOdds = { openTab(Destination.Odds) },
            onSettings = { stack.add(Destination.Settings) },
            onWatchDraw = {
                scope.launch {
                    val settings = SettingsStore(context).load()
                    stack.add(Destination.SingleDraw(settings.defaultGame))
                }
            },
            modifier = modifier,
        )
        is Destination.Ticket -> TicketScreen(
            game = current.game,
            initialLines = current.initialLines,
            onBack = { stack.removeAt(stack.lastIndex) },
            modifier = modifier,
            onRunCapped = { entries, jackpot, maxDraws ->
                val copied = entries.map { it.copy() }
                stack[stack.lastIndex] = Destination.Ticket(current.game, copied)
                stack.add(
                    Destination.Live(
                        current.game,
                        copied,
                        jackpot,
                        maxDraws,
                    ),
                )
            },
            onRunUntilWin = { entries, jackpot, target ->
                val copied = entries.map { it.copy() }
                stack[stack.lastIndex] = Destination.Ticket(current.game, copied)
                stack.add(
                    Destination.Live(
                        current.game,
                        copied,
                        jackpot,
                        maxDraws = 0L,
                        winTarget = target,
                    ),
                )
            },
        )
        is Destination.Live -> LiveRunScreen(
            state = current.state,
            onBack = { stack.removeAt(stack.lastIndex) },
            modifier = modifier,
            onSeeWins = { draws, totals ->
                stack.add(Destination.Wins(current.game, draws, totals, current.entries))
            },
            onFinished = { totals ->
                stack[stack.lastIndex] = Destination.Results(
                    summary = totals.toSummary(),
                    alreadySaved = false,
                    entries = current.entries,
                    maxDraws = current.maxDraws,
                    winTarget = current.winTarget,
                )
            },
        )
        is Destination.Results -> ResultsScreen(
            summary = current.summary,
            alreadySaved = current.alreadySaved,
            lineCount = current.entries.size,
            modifier = modifier,
            onHome = { openTab(Destination.Choose) },
            onSave = { stack.add(Destination.Save(current.summary)) },
            onChangeTicket = {
                val game = current.summary.game
                val entries = current.entries.map { it.copy() }
                stack.clear()
                stack.add(Destination.Choose)
                stack.add(Destination.Ticket(game, entries))
            },
            onRunAgain = {
                val game = current.summary.game
                val entries = current.entries.map { it.copy() }
                if (entries.isEmpty()) {
                    return@ResultsScreen
                }
                stack[stack.lastIndex] = Destination.Live(
                    game = game,
                    entries = entries,
                    jackpot = current.summary.jackpot,
                    maxDraws = current.maxDraws,
                    winTarget = current.winTarget,
                )
            },
        )
        is Destination.Save -> SaveRunScreen(
            summary = current.summary,
            modifier = modifier,
            onSaved = { openTab(Destination.History) },
            onBack = { stack.removeAt(stack.lastIndex) },
        )
        Destination.Odds -> OddsScreen(
            onPlay = { openTab(Destination.Choose) },
            onHistory = { openTab(Destination.History) },
            modifier = modifier,
        )
        Destination.Settings -> SettingsScreen(
            onBack = { stack.removeAt(stack.lastIndex) },
            modifier = modifier,
        )
        is Destination.Wins -> WinsScreen(
            game = current.game,
            draws = current.draws,
            totals = current.totals,
            entries = current.entries,
            onBack = { stack.removeAt(stack.lastIndex) },
            modifier = modifier,
        )
        is Destination.SingleDraw -> SingleDrawScreen(
            initialGame = current.game,
            onBack = { stack.removeAt(stack.lastIndex) },
            modifier = modifier,
        )
        is Destination.Analysis -> AnalysisScreen(
            totals = current.summary.toTotals(),
            samples = current.samples,
            title = current.summary.savedName,
            onBack = { stack.removeAt(stack.lastIndex) },
            modifier = modifier,
        )
        Destination.History -> HistoryScreen(
            onPlay = { openTab(Destination.Choose) },
            onOdds = { openTab(Destination.Odds) },
            onAnalyze = { entity ->
                stack.add(Destination.Analysis(entity.toSummary()))
            },
            onOpen = { entity ->
                stack.add(Destination.Results(entity.toSummary(), alreadySaved = true))
            },
            onReplay = { entity ->
                val game = runCatching { LotteryGame.valueOf(entity.game) }
                    .getOrDefault(LotteryGame.POWERBALL)
                val targetLines = estimatedPlaysPerDraw(entity, game).coerceIn(1L, 10L).toInt()
                val generated = ArrayList<List<Int>>(targetLines)
                repeat(targetLines) {
                    val line = freshQuickPick(game, generated)
                    if (line != null) {
                        generated.add(line)
                    }
                }
                stack.add(
                    Destination.Ticket(
                        game,
                        generated.map { TicketEntry(it.toIntArray(), isQuickPick = true) },
                    ),
                )
            },
            modifier = modifier,
        )
    }
}
