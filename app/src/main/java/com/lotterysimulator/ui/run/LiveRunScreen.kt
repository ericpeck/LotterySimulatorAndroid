package com.lotterysimulator.ui.run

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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.lotterysimulator.data.settings.SettingsStore
import com.lotterysimulator.data.settings.SimSpeed
import com.lotterysimulator.domain.LotteryGame
import com.lotterysimulator.domain.NO_PRIZE_TIER
import com.lotterysimulator.domain.PRIZE_TIER_COUNT
import com.lotterysimulator.domain.WinTarget
import com.lotterysimulator.domain.tierOdds
import com.lotterysimulator.engine.DrawSource
import com.lotterysimulator.engine.DrawnResult
import com.lotterysimulator.engine.RandomDrawSource
import com.lotterysimulator.engine.RecordedDraw
import com.lotterysimulator.engine.RunSession
import com.lotterysimulator.engine.RunSnapshot
import com.lotterysimulator.engine.RunTotals
import com.lotterysimulator.engine.estimateJackpotHunt
import com.lotterysimulator.engine.singleDrawReveal
import com.lotterysimulator.ui.PrimaryButton
import com.lotterysimulator.ui.SecondaryButton
import com.lotterysimulator.ui.bonusName
import com.lotterysimulator.ui.displayName
import com.lotterysimulator.ui.formatCount
import com.lotterysimulator.ui.formatDuration
import com.lotterysimulator.ui.formatExactDollars
import com.lotterysimulator.ui.formatMoney
import com.lotterysimulator.ui.mark
import com.lotterysimulator.ui.theme.Accent
import com.lotterysimulator.ui.theme.Background
import com.lotterysimulator.ui.theme.BodyCopy
import com.lotterysimulator.ui.theme.Border
import com.lotterysimulator.ui.theme.BorderStrong
import com.lotterysimulator.ui.theme.ButtonLabel
import com.lotterysimulator.ui.theme.Caption
import com.lotterysimulator.ui.theme.DrawCounter
import com.lotterysimulator.ui.theme.Ink
import com.lotterysimulator.ui.theme.InkMuted
import com.lotterysimulator.ui.theme.InkSecondary
import com.lotterysimulator.ui.theme.Loss
import com.lotterysimulator.ui.theme.MegaMillionsGold
import com.lotterysimulator.ui.theme.Meta
import com.lotterysimulator.ui.theme.MetaLabel
import com.lotterysimulator.ui.theme.OnAccent
import com.lotterysimulator.ui.theme.PowerballRed
import com.lotterysimulator.ui.theme.ScreenTitle
import com.lotterysimulator.ui.theme.Segment
import com.lotterysimulator.ui.theme.StatNumber
import com.lotterysimulator.ui.theme.SuperLottoBlue
import com.lotterysimulator.ui.theme.Surface
import com.lotterysimulator.ui.theme.Win
import com.lotterysimulator.ui.tierLabel
import kotlin.math.log10
import kotlin.random.Random
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private const val CHUNK = 50_000L
internal const val SKIP_PUBLISH_INTERVAL_NANOS = 200_000_000L

internal fun liveBatchSize(speed: SimSpeed, remaining: Long, skipping: Boolean, chunk: Long): Long {
    val wanted = when {
        skipping || speed == SimSpeed.MAX -> chunk
        speed == SimSpeed.FAST -> 100L
        else -> 1L
    }
    return minOf(remaining, wanted)
}

internal fun shouldPublishBatch(
    skipping: Boolean,
    targetHit: Boolean,
    remaining: Long,
    elapsedSincePublishNanos: Long,
    minIntervalNanos: Long = SKIP_PUBLISH_INTERVAL_NANOS,
): Boolean {
    if (!skipping || targetHit || remaining <= 0L) {
        return true
    }
    return elapsedSincePublishNanos >= minIntervalNanos
}

internal data class RunControl(
    val userPaused: Boolean = false,
    val backgroundPaused: Boolean = false,
    val stopped: Boolean = false,
    val skipping: Boolean = false,
) {
    /**
     * Simulation may step when stopped (to exit immediately) or when in foreground
     * and not user-paused (unless skipping to result).
     */
    val canProceed: Boolean
        get() = stopped || (!backgroundPaused && (!userPaused || skipping))
}

data class WinsSnapshot(
    val hallOfFame: List<RecordedDraw>,
    val recentWins: List<RecordedDraw>,
    val totals: RunTotals,
)

class LiveStats(
    val drawCount: Long = 0L,
    val spent: Long = 0L,
    val totalPayout: Long = 0L,
    val tierWins: List<Long> = List(PRIZE_TIER_COUNT) { 0L },
    val tierPayouts: List<Long> = List(PRIZE_TIER_COUNT) { 0L },
    val currentJackpot: Long = 0L,
)

/**
 * Retained simulation state for one live run destination.
 * Held by the navigation stack entry so pushing Wins (or another subscreen)
 * and returning preserves the exact draw count, drawn balls, totals, and pause state.
 */
class LiveRunState(
    val game: LotteryGame,
    val lines: List<IntArray>,
    val jackpot: Long,
    val maxDraws: Long,
    val winTarget: WinTarget? = null,
    val watchMode: Boolean = false,
    source: DrawSource = RandomDrawSource(game.whiteMax, game.bonusMax, Random),
    val lineIsQuickPick: BooleanArray = BooleanArray(lines.size) { false },
    val fluctuatingJackpot: Boolean = true,
) {
    internal val sessionLock = Any()
    internal val session = RunSession(
        game = game,
        jackpot = jackpot,
        lines = lines.toTypedArray(),
        source = source,
        lineIsQuickPick = lineIsQuickPick,
        fluctuatingJackpot = fluctuatingJackpot,
    )
    internal val control = MutableStateFlow(RunControl())
    internal val speedHolder = arrayOf(SimSpeed.WATCH)
    internal var speedInitialized = false
    internal var activeJob: Job? = null

    var runSpeed by mutableStateOf(SimSpeed.WATCH)
    var started by mutableStateOf(false)
    var pausedUi by mutableStateOf(false)
    var askHunt by mutableStateOf(winTarget != null)
    var finished by mutableStateOf(false)
    var stats by mutableStateOf(LiveStats(currentJackpot = jackpot))
    var lastDraw by mutableStateOf<DrawnResult?>(null)
    var best by mutableStateOf<List<RecordedDraw>>(emptyList())
    internal var reveal by mutableStateOf<BallReveal?>(null)
    var animating by mutableStateOf(false)

    fun setSpeed(speed: SimSpeed) {
        runSpeed = speed
        speedHolder[0] = speed
    }

    fun pause() {
        pausedUi = true
        control.update { it.copy(userPaused = true, skipping = false) }
    }

    fun resumeFlag() {
        pausedUi = false
        control.update { it.copy(userPaused = false, skipping = false) }
    }

    fun requestSkip() {
        pausedUi = false
        control.update { it.copy(skipping = true, userPaused = false) }
    }

    fun requestStop() {
        control.update { it.copy(stopped = true) }
    }

    fun setBackgrounded(backgrounded: Boolean) {
        control.update { it.copy(backgroundPaused = backgrounded) }
    }

    fun resetForLaunch() {
        control.update { it.copy(stopped = false) }
    }

    fun cancelAndStop() {
        control.update { it.copy(stopped = true) }
        activeJob?.cancel()
        activeJob = null
    }

    fun remainingDraws(): Long {
        return synchronized(sessionLock) {
            if (winTarget != null) {
                if (session.hasReachedTarget(winTarget)) 0L else Long.MAX_VALUE
            } else {
                (maxDraws - session.drawCount).coerceAtLeast(0L)
            }
        }
    }

    fun snapshotWins(): WinsSnapshot {
        return synchronized(sessionLock) {
            WinsSnapshot(
                hallOfFame = session.hallOfFameWins(),
                recentWins = session.recentWins(),
                totals = session.totals(),
            )
        }
    }

    fun snapshotTotals(): RunTotals {
        return synchronized(sessionLock) {
            session.totals()
        }
    }

    fun buildRunSnapshot(): RunSnapshot {
        return synchronized(sessionLock) {
            session.buildSnapshot()
        }
    }

    fun syncFromSession() {
        val totals: RunTotals
        val latest: DrawnResult?
        val topWins: List<RecordedDraw>
        synchronized(sessionLock) {
            totals = session.totals()
            latest = session.latestDraw()
            topWins = session.bestWins()
        }
        stats = LiveStats(
            drawCount = totals.drawCount,
            spent = totals.spent,
            totalPayout = totals.totalPayout,
            tierWins = totals.tierWins,
            tierPayouts = totals.tierPayouts,
            currentJackpot = totals.finalJackpot,
        )
        lastDraw = latest
        best = topWins
    }
}

@Composable
fun LiveRunScreen(
    state: LiveRunState,
    onBack: () -> Unit,
    onFinished: (RunTotals, RunSnapshot) -> Unit,
    onSeeWins: (WinsSnapshot) -> Unit = {},
    modifier: Modifier = Modifier,
) {
    val game = state.game
    val lines = state.lines
    val maxDraws = state.maxDraws
    val winTarget = state.winTarget
    val watchMode = state.watchMode

    val scope = rememberCoroutineScope()
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val estimate = remember(game, lines.size, winTarget) {
        estimateJackpotHunt(
            game,
            lines.size.coerceAtLeast(1),
            winTarget?.odds(game) ?: game.tierOdds()[0],
        )
    }
    val canDrawOne = !state.started && !state.animating && !state.finished && !state.askHunt &&
        (watchMode || winTarget != null || state.stats.drawCount < maxDraws)

    // Auto-pause the simulation loop when the app moves to background, and resume on foreground.
    DisposableEffect(lifecycleOwner, state) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_STOP -> state.setBackgrounded(true)
                Lifecycle.Event.ON_START -> state.setBackgrounded(false)
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
            state.setBackgrounded(false)
        }
    }

    LaunchedEffect(state) {
        state.syncFromSession()
        if (!state.speedInitialized) {
            val loaded = SettingsStore(context).load().speed
            state.setSpeed(loaded)
            state.speedInitialized = true
        }
    }

    fun finishRun() {
        if (state.finished) {
            return
        }
        state.syncFromSession()
        state.finished = true
        state.pausedUi = false
        onFinished(state.snapshotTotals(), state.buildRunSnapshot())
    }

    fun drawOne() {
        if (!canDrawOne) {
            return
        }
        scope.launch {
            state.animating = true
            val speed = withContext(Dispatchers.IO) { SettingsStore(context).load().speed }
            val drawn = synchronized(state.sessionLock) {
                state.session.execute(1)
                state.session.latestDraw()
            }
            if (drawn == null) {
                state.animating = false
                return@launch
            }
            val steps = singleDrawReveal(speed, game.bonusName())
            for (step in steps) {
                if (step.delayBeforeMillis > 0L) {
                    delay(step.delayBeforeMillis)
                }
                state.reveal = BallReveal(drawn, step.visibleWhites, step.showBonus, step.status, step.complete)
            }
            state.syncFromSession()
            state.animating = false
        }
    }

    fun launchRun() {
        if (state.activeJob?.isActive == true || state.finished) {
            return
        }
        state.resetForLaunch()
        state.started = true
        var remaining = state.remainingDraws()
        if (remaining == 0L) {
            finishRun()
            return
        }
        state.syncFromSession()
        val launched = scope.launch(Dispatchers.Default) {
            var lastPublishNanos = System.nanoTime()
            try {
                while (remaining > 0L && isActive) {
                    // Suspend cleanly with zero wakeups while user-paused or app-backgrounded.
                    val gate = state.control.first { it.canProceed }
                    if (gate.stopped || !isActive) {
                        break
                    }
                    val skipping = gate.skipping
                    val speed = state.speedHolder[0]
                    val step = liveBatchSize(speed, remaining, skipping, CHUNK)
                    val targetHit = synchronized(state.sessionLock) {
                        state.session.execute(step)
                        winTarget != null && state.session.hasReachedTarget(winTarget)
                    }
                    remaining -= step
                    val now = System.nanoTime()
                    val currentSkipping = state.control.value.skipping
                    if (shouldPublishBatch(currentSkipping, targetHit, remaining, now - lastPublishNanos)) {
                        lastPublishNanos = now
                        withContext(Dispatchers.Main) {
                            state.syncFromSession()
                        }
                    }
                    if (targetHit) {
                        break
                    }
                    if (!currentSkipping && speed == SimSpeed.WATCH) {
                        delay(1_000)
                    } else if (!currentSkipping && speed == SimSpeed.FAST) {
                        delay(1_000)
                    } else if (!currentSkipping) {
                        delay(200)
                    }
                }
                if (!isActive) {
                    return@launch
                }
                withContext(Dispatchers.Main) {
                    finishRun()
                }
            } finally {
                if (state.activeJob === coroutineContext[Job]) {
                    state.activeJob = null
                }
            }
        }
        state.activeJob = launched
    }

    if (state.askHunt) {
        AlertDialog(
            onDismissRequest = { state.askHunt = false },
            containerColor = Surface,
            titleContentColor = Ink,
            textContentColor = InkSecondary,
            title = { Text("Run until ${winTarget?.label() ?: "a win"}?", style = ScreenTitle) },
            text = {
                Text(
                    "About ${formatCount(estimate.draws.toLong())} draws, " +
                        "${formatDuration(estimate.seconds)}, and " +
                        "${formatMoney(estimate.cost.toLong())} in simulated tickets. " +
                        "Nothing is wagered. You can stop at any time.",
                    style = BodyCopy,
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    state.askHunt = false
                    launchRun()
                }) {
                    Text("Continue", color = Accent, style = ButtonLabel)
                }
            },
            dismissButton = {
                TextButton(onClick = { state.askHunt = false }) {
                    Text("Cancel", color = InkSecondary, style = ButtonLabel)
                }
            },
        )
    }

    val stats = state.stats
    val best = state.best
    val lastDraw = state.lastDraw
    val reveal = state.reveal
    val activelyRunning = state.started && !state.pausedUi && !state.finished

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(Background)
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Box(
                modifier = Modifier
                    .size(44.dp)
                    .clip(CircleShape)
                    .clickable {
                        state.cancelAndStop()
                        onBack()
                    },
                contentAlignment = Alignment.Center,
            ) {
                Text("×", color = Ink, style = ScreenTitle)
            }
            Text(
                if (watchMode) "Watch a single draw" else "Live Simulation",
                color = Ink,
                style = ScreenTitle,
                modifier = Modifier.weight(1f),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Column(
                horizontalAlignment = Alignment.End,
                modifier = Modifier
                    .clip(RoundedCornerShape(14.dp))
                    .background(Surface)
                    .border(1.dp, Border, RoundedCornerShape(14.dp))
                    .padding(horizontal = 12.dp, vertical = 7.dp),
            ) {
                Text("Jackpot", color = InkSecondary, style = Meta)
                Text(
                    formatExactDollars(stats.currentJackpot),
                    color = Accent,
                    style = StatNumber.copy(fontSize = 20.sp),
                    maxLines = 1,
                    softWrap = false,
                )
            }
        }
        Text(
            if (watchMode) {
                "${game.displayName()} · one draw at a time"
            } else if (winTarget != null) {
                "${game.displayName()} · ${lines.size} lines · until ${winTarget.label()}"
            } else {
                "${game.displayName()} · ${lines.size} lines · ${formatCount(maxDraws)} draws"
            },
            color = InkSecondary,
            style = Caption,
        )
        val perYear = if (game == LotteryGame.POWERBALL) 156.0 else 104.0
        val weeks = stats.drawCount / (perYear / 52.0)
        val net = stats.totalPayout - stats.spent
        Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.Bottom) {
            Text("Draw ${formatCount(stats.drawCount)}", color = Ink, style = DrawCounter, modifier = Modifier.weight(1f))
            Text(
                if (weeks < 8) "${"%.0f".format(weeks)} weeks of play" else "${"%.1f".format(stats.drawCount / perYear)} years of play",
                color = InkSecondary,
                style = Meta,
            )
        }
        val savedWhites = remember(lines) { lines.flatMap { it.take(5) }.toSet() }
        val savedBonus = remember(lines) { lines.map { it[5] }.toSet() }
        val shown = reveal?.drawn ?: lastDraw
        if (shown != null) {
            val visibleWhites = reveal?.visibleWhites ?: 5
            val showBonus = reveal?.showBonus ?: true
            val complete = reveal?.complete ?: true
            val sortedWhites = shown.whites.sorted()
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(Surface, RoundedCornerShape(16.dp))
                    .padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp, Alignment.CenterHorizontally),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    repeat(5) { index ->
                        if (index < visibleWhites) {
                            DrawnBall(
                                sortedWhites[index].toString(),
                                Ink,
                                Background,
                                ring = sortedWhites[index] in savedWhites,
                            )
                        } else {
                            EmptyBall()
                        }
                    }
                    if (showBonus) {
                        DrawnBall(
                            shown.bonus.toString(),
                            bonusFill(game),
                            if (game == LotteryGame.MEGA_MILLIONS) OnAccent else Ink,
                            ring = shown.bonus in savedBonus,
                        )
                    } else {
                        EmptyBall()
                    }
                }
                if (complete) {
                    val won = shown.topTier != NO_PRIZE_TIER
                    Text(
                        outcomeLabel(game, shown),
                        color = if (won) Win else InkSecondary,
                        style = Meta,
                        modifier = Modifier.fillMaxWidth(),
                        textAlign = TextAlign.Center,
                    )
                }
            }
        }
        if (!watchMode) {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text("How often each prize hits", color = Ink, style = MetaLabel)
                Text("log scale", color = InkMuted, style = Caption)
            }
            val peak = stats.tierWins.maxOf { log10(it.toDouble() + 1.0) }.coerceAtLeast(1.0)
            val busiest = stats.tierWins.maxOrNull() ?: 0L
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                stats.tierWins.forEachIndexed { index, count ->
                    val fraction = if (count == 0L) {
                        0f
                    } else {
                        (log10(count.toDouble() + 1.0) / peak).toFloat().coerceIn(0.08f, 1f)
                    }
                    val bar = if (count > 0L && count == busiest) {
                        Accent
                    } else {
                        SuperLottoBlue
                    }
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(
                            shortTierLabel(game, index),
                            color = InkSecondary,
                            style = Caption,
                            maxLines = 1,
                            modifier = Modifier.width(72.dp),
                        )
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .height(8.dp)
                                .clip(RoundedCornerShape(4.dp))
                                .background(Border),
                        ) {
                            if (fraction > 0f) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth(fraction)
                                        .height(8.dp)
                                        .background(bar),
                                )
                            }
                        }
                        Text(
                            formatCount(count),
                            color = Ink,
                            style = Caption,
                            maxLines = 1,
                            softWrap = false,
                            overflow = TextOverflow.Clip,
                            modifier = Modifier.width(72.dp),
                            textAlign = TextAlign.End,
                        )
                    }
                }
            }
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Stat("Spent", formatMoney(stats.spent), Modifier.weight(1f))
                Stat("Won", formatMoney(stats.totalPayout), Modifier.weight(1f), Win)
                Stat("Net", formatMoney(net), Modifier.weight(1f), if (net < 0) Loss else Win)
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text("Biggest wins so far", color = Ink, style = MetaLabel)
                Text(
                    "See all wins",
                    color = Accent,
                    style = MetaLabel,
                    modifier = Modifier.clickable {
                        if (state.started && !state.finished) {
                            state.pause()
                        }
                        onSeeWins(state.snapshotWins())
                    },
                )
            }
            if (best.isEmpty()) {
                Text("No wins yet.", color = InkMuted, style = Caption)
            } else {
                best.forEach { win ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Row(horizontalArrangement = Arrangement.spacedBy(4.dp), modifier = Modifier.weight(1f)) {
                            win.whites.forEach { ball ->
                                DrawnBall(ball.toString(), Ink, Background, ring = ball in savedWhites, ballSize = 26.dp)
                            }
                            DrawnBall(
                                win.bonus.toString(),
                                bonusFill(game),
                                if (game == LotteryGame.MEGA_MILLIONS) OnAccent else Ink,
                                ring = win.bonus in savedBonus,
                                ballSize = 26.dp,
                            )
                        }
                        Column(horizontalAlignment = Alignment.End) {
                            Text(
                                "${game.tierLabel(win.topTier)} · ${formatMoney(win.payout)}",
                                color = if (win.payout >= 100L) Accent else Win,
                                style = Caption,
                            )
                            Text(
                                "Draw ${formatCount(win.drawNumber)} · ${winOriginLabel(win, state.lineIsQuickPick)}",
                                color = InkMuted,
                                style = Caption,
                            )
                        }
                    }
                }
            }
        }
        if (watchMode) {
            PrimaryButton(text = "Draw one", onClick = { drawOne() }, enabled = canDrawOne)
        }
        if (!watchMode) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(24.dp))
                    .background(Surface)
                    .padding(4.dp),
                horizontalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                SimSpeed.entries.forEach { speed ->
                    val selected = speed == state.runSpeed
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .height(40.dp)
                            .clip(RoundedCornerShape(20.dp))
                            .background(if (selected) Segment else Color.Transparent)
                            .clickable { state.setSpeed(speed) },
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            speed.name.lowercase().replaceFirstChar { it.uppercase() },
                            color = if (selected) Ink else InkSecondary,
                            style = MetaLabel,
                            maxLines = 1,
                            softWrap = false,
                        )
                    }
                }
            }
            if (!state.started) {
                PrimaryButton(
                    text = "Start",
                    onClick = {
                        if (winTarget != null) {
                            state.askHunt = true
                        } else {
                            launchRun()
                        }
                    },
                    enabled = !state.finished,
                    singleLine = true,
                )
            } else {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    SecondaryButton(
                        text = if (state.pausedUi) "Resume" else "Pause",
                        onClick = {
                            if (state.pausedUi) {
                                state.resumeFlag()
                                if (state.activeJob?.isActive != true) {
                                    launchRun()
                                }
                            } else {
                                state.pause()
                            }
                        },
                        singleLine = true,
                        modifier = Modifier.weight(1f),
                    )
                    PrimaryButton(
                        text = "Skip to result",
                        onClick = {
                            state.requestSkip()
                            if (state.activeJob?.isActive != true) {
                                launchRun()
                            }
                        },
                        singleLine = true,
                        modifier = Modifier.weight(1f),
                    )
                }
                SecondaryButton(
                    text = "Stop",
                    onClick = {
                        state.requestStop()
                        if (state.activeJob?.isActive != true) {
                            finishRun()
                        }
                    },
                    singleLine = true,
                )
            }
        }
        SecondaryButton(
            text = "Back",
            onClick = {
                state.cancelAndStop()
                onBack()
            },
            enabled = !activelyRunning,
        )
    }
}

internal class BallReveal(
    val drawn: DrawnResult,
    val visibleWhites: Int,
    val showBonus: Boolean,
    val status: String,
    val complete: Boolean,
)

@Composable
private fun EmptyBall() {
    Box(
        modifier = Modifier
            .size(36.dp)
            .clip(CircleShape)
            .border(1.5.dp, BorderStrong, CircleShape),
    )
}

private fun shortTierLabel(game: LotteryGame, index: Int): String {
    val mark = game.mark()
    return when (index) {
        0 -> "5 + $mark"
        1 -> "5"
        2 -> "4 + $mark"
        3 -> "4"
        4 -> "3 + $mark"
        5 -> "3"
        6 -> "2 + $mark"
        7 -> "1 + $mark"
        else -> "$mark only"
    }
}

@Composable
private fun DrawnBall(
    text: String,
    fill: Color,
    content: Color,
    ring: Boolean = false,
    ballSize: Dp = 36.dp,
) {
    Box(
        modifier = Modifier
            .size(ballSize)
            .clip(CircleShape)
            .background(fill)
            .then(
                if (ring) {
                    Modifier.border(2.dp, Accent, CircleShape)
                } else {
                    Modifier
                },
            ),
        contentAlignment = Alignment.Center,
    ) {
        Text(text, color = content, style = StatNumber)
    }
}

private fun bonusFill(game: LotteryGame): Color {
    return when (game) {
        LotteryGame.POWERBALL -> PowerballRed
        LotteryGame.MEGA_MILLIONS -> MegaMillionsGold
        LotteryGame.SUPERLOTTO_PLUS -> SuperLottoBlue
    }
}

private fun winOriginLabel(win: RecordedDraw, lineIsQuickPick: BooleanArray): String {
    if (win.isQuickPick) {
        return "Quick pick"
    }
    val idx = win.winningLineIndex
    if (idx < 0 || idx >= lineIsQuickPick.size) {
        return "Line"
    }
    var manualNumber = 0
    for (i in 0..idx) {
        if (!lineIsQuickPick[i]) manualNumber += 1
    }
    return "Line ${manualNumber.coerceAtLeast(1)}"
}

private fun outcomeLabel(game: LotteryGame, drawn: DrawnResult): String {
    if (drawn.topTier == NO_PRIZE_TIER) {
        return "No prize"
    }
    val name = game.tierLabel(drawn.topTier)
    val amount = formatMoney(drawn.payout)
    return if (drawn.winningLines > 1) {
        "$name · $amount total"
    } else {
        "$name · $amount"
    }
}

@Composable
private fun Stat(label: String, value: String, modifier: Modifier = Modifier, color: Color = Ink) {
    Column(
        modifier = modifier
            .background(Surface, RoundedCornerShape(14.dp))
            .padding(10.dp),
    ) {
        Text(label, color = InkSecondary, style = Caption)
        Text(value, color = color, style = StatNumber)
    }
}
