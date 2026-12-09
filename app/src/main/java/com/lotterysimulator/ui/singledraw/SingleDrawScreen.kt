package com.lotterysimulator.ui.singledraw

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshots.SnapshotStateList
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import com.lotterysimulator.data.settings.SettingsStore
import com.lotterysimulator.data.settings.SimSpeed
import com.lotterysimulator.domain.duplicatePickMessage
import com.lotterysimulator.domain.freshQuickPick
import com.lotterysimulator.domain.LotteryGame
import com.lotterysimulator.domain.MEGA_MILLIONS_MULTIPLIERS
import com.lotterysimulator.domain.NO_PRIZE_TIER
import com.lotterysimulator.domain.prizeTierIndex
import com.lotterysimulator.domain.quickPick
import com.lotterysimulator.engine.DrumSim
import com.lotterysimulator.engine.RandomDrawSource
import com.lotterysimulator.engine.singleDrawReveal
import com.lotterysimulator.ui.bonusName
import com.lotterysimulator.ui.displayName
import com.lotterysimulator.ui.formatMoney
import com.lotterysimulator.ui.jackpotOddsLabel
import com.lotterysimulator.ui.theme.Accent
import com.lotterysimulator.ui.theme.Background
import com.lotterysimulator.ui.theme.BodyCopy
import com.lotterysimulator.ui.theme.Border
import com.lotterysimulator.ui.theme.BorderStrong
import com.lotterysimulator.ui.theme.ButtonLabel
import com.lotterysimulator.ui.theme.Caption
import com.lotterysimulator.ui.theme.GameName
import com.lotterysimulator.ui.theme.Ink
import com.lotterysimulator.ui.theme.InkMuted
import com.lotterysimulator.ui.theme.Loss
import com.lotterysimulator.ui.theme.InkSecondary
import com.lotterysimulator.ui.theme.Meta
import com.lotterysimulator.ui.theme.MetaLabel
import com.lotterysimulator.ui.theme.Nav
import com.lotterysimulator.ui.theme.NavDivider
import com.lotterysimulator.ui.theme.OnAccent
import com.lotterysimulator.ui.theme.Raised
import com.lotterysimulator.ui.theme.ScreenTitle
import com.lotterysimulator.ui.theme.SectionTitle
import com.lotterysimulator.ui.theme.Segment
import com.lotterysimulator.ui.theme.StatNumber
import com.lotterysimulator.ui.theme.Surface
import com.lotterysimulator.ui.theme.Win
import com.lotterysimulator.ui.ticket.PickScreen
import com.lotterysimulator.ui.tierLabel
import java.util.EnumMap
import kotlin.random.Random
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

private data class ScoredPick(
    val numbers: List<Int>,
    val prize: Long,
    val tier: Int,
)

internal class GamePicksMap(
    private val seeder: (LotteryGame) -> List<List<Int>> = ::defaultSingleDrawPicks,
) {
    private val byGame = EnumMap<LotteryGame, SnapshotStateList<List<Int>>>(LotteryGame::class.java)

    fun picksFor(game: LotteryGame): SnapshotStateList<List<Int>> {
        return byGame.getOrPut(game) {
            mutableStateListOf<List<Int>>().apply {
                addAll(seeder(game))
            }
        }
    }
}

private fun defaultSingleDrawPicks(game: LotteryGame): List<List<Int>> {
    val first = freshQuickPick(game, emptyList())
    val second = freshQuickPick(game, listOfNotNull(first))
    return listOfNotNull(first, second)
}

@Composable
fun SingleDrawScreen(
    initialGame: LotteryGame,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var game by remember { mutableStateOf(initialGame) }
    var jackpot by remember { mutableStateOf(initialGame.defaultJackpot) }
    var speed by remember { mutableStateOf(SimSpeed.WATCH) }
    val picksByGame = remember { GamePicksMap() }
    val picks = picksByGame.picksFor(game)
    var editing by remember { mutableStateOf(false) }
    var editingIndex by remember { mutableStateOf<Int?>(null) }
    var pickNotice by remember { mutableStateOf<String?>(null) }
    var drawing by remember { mutableStateOf(false) }
    var whites by remember { mutableStateOf<List<Int>>(emptyList()) }
    var bonus by remember { mutableIntStateOf(0) }
    var visibleWhites by remember { mutableIntStateOf(0) }
    var showBonus by remember { mutableStateOf(false) }
    var status by remember { mutableStateOf("Tap Draw to start the machines") }
    var finished by remember { mutableStateOf(false) }
    var scored by remember { mutableStateOf<List<ScoredPick>>(emptyList()) }
    var whiteDrum by remember {
        mutableStateOf(
            DrumSim.settled(DrumSim.WHITE_RADIUS, DrumSim.WHITE_BALL, DrumSim.WHITE_COUNT, initialGame.whiteMax, Random),
        )
    }
    var bonusDrum by remember {
        mutableStateOf(
            DrumSim.settled(DrumSim.BONUS_RADIUS, DrumSim.BONUS_BALL, DrumSim.BONUS_COUNT, initialGame.bonusMax, Random),
        )
    }
    var frame by remember { mutableIntStateOf(0) }
    var physicsGeneration by remember { mutableIntStateOf(0) }
    val pace = remember { intArrayOf(1) }

    LaunchedEffect(physicsGeneration) {
        val white = whiteDrum
        val bonus = bonusDrum
        while (true) {
            var moving = false
            repeat(pace[0].coerceAtLeast(1)) {
                val whiteMoving = white.step()
                val bonusMoving = bonus.step()
                moving = whiteMoving || bonusMoving || moving
            }
            frame += 1
            if (!moving) break
            delay(33)
        }
    }

    LaunchedEffect(game) {
        val settings = SettingsStore(context).load()
        jackpot = settings.jackpot(game)
        speed = settings.speed
    }

    fun resetDraw() {
        whites = emptyList()
        bonus = 0
        visibleWhites = 0
        showBonus = false
        finished = false
        scored = emptyList()
        status = "Tap Draw to start the machines"
    }

    if (editing) {
        Column(
            modifier = modifier
                .fillMaxSize()
                .background(Background)
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
        ) {
            PickScreen(
                game = game,
                initial = editingIndex?.let { picks[it].toIntArray() },
                existingLines = picks,
                editingIndex = editingIndex,
                onCancel = { editing = false },
                onSave = { line ->
                    val saved = line.toList()
                    if (duplicatePickMessage(picks, saved, editingIndex) != null) {
                        pickNotice = "That set is already picked"
                    } else if (editingIndex == null && picks.size < 10) {
                        picks.add(saved)
                        pickNotice = null
                        resetDraw()
                        editing = false
                    } else if (editingIndex != null) {
                        picks[editingIndex!!] = saved
                        pickNotice = null
                        resetDraw()
                        editing = false
                    }
                },
            )
        }
        return
    }

    val totalPrize = scored.sumOf { it.prize }
    val resultTitle = when {
        !finished -> "Ready when you are"
        totalPrize > 0L -> "You won ${formatMoney(totalPrize)}"
        else -> "No prize this time"
    }
    val resultColor = if (finished && totalPrize > 0L) Win else Ink

    val fontDensity = LocalDensity.current
    val screenWidth = LocalConfiguration.current.screenWidthDp.dp
    CompositionLocalProvider(
        LocalDensity provides Density(
            density = fontDensity.density,
            fontScale = fontDensity.fontScale * TEXT_SCALE,
        ),
    ) {
    Column(modifier = modifier.fillMaxSize().background(Background)) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(64.dp)
                .padding(horizontal = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                modifier = Modifier
                    .size(56.dp)
                    .clip(CircleShape)
                    .semantics { contentDescription = "Back" }
                    .clickable(onClick = onBack),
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
            Text("Single draw", color = Ink, style = ScreenTitle)
        }
        Column(
            modifier = Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(24.dp))
                    .background(Surface)
                    .padding(4.dp),
                horizontalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                LotteryGame.entries.forEach { option ->
                    val selected = option == game
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .clip(RoundedCornerShape(20.dp))
                            .background(if (selected) Segment else Surface)
                            .clickable(enabled = !drawing) {
                                if (option != game) {
                                    game = option
                                    pickNotice = null
                                    whiteDrum = DrumSim.settled(
                                        DrumSim.WHITE_RADIUS, DrumSim.WHITE_BALL, DrumSim.WHITE_COUNT, option.whiteMax, Random,
                                    )
                                    bonusDrum = DrumSim.settled(
                                        DrumSim.BONUS_RADIUS, DrumSim.BONUS_BALL, DrumSim.BONUS_COUNT, option.bonusMax, Random,
                                    )
                                    physicsGeneration += 1
                                    resetDraw()
                                }
                            },
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            if (option == LotteryGame.SUPERLOTTO_PLUS) "SuperLotto" else option.displayName(),
                            color = if (selected) Ink else InkSecondary,
                            style = MetaLabel,
                            textAlign = TextAlign.Center,
                        )
                    }
                }
            }
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(24.dp))
                    .background(Raised)
                    .border(1.dp, NavDivider, RoundedCornerShape(24.dp))
                    .padding(12.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
                    // Pair spans 83% of the screen. On a 390dp phone that is 324dp:
                    // white glass 171dp, bonus glass 117dp (reference ratio 176:120).
                    val pairTarget = screenWidth * DRUM_PAIR_FRACTION
                    val pairWidth = if (pairTarget < maxWidth) pairTarget else maxWidth
                    val chrome = 18.dp
                    val bonusShare = REFERENCE_BONUS_GLASS / REFERENCE_WHITE_GLASS
                    val glassBudget = pairWidth - chrome * 2
                    val whiteGlass = glassBudget / (1f + bonusShare)
                    val bonusGlass = whiteGlass * bonusShare
                    Row(
                        modifier = Modifier.width(pairWidth).align(Alignment.Center),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.Bottom,
                    ) {
                        LotteryMachine(
                            drum = whiteDrum,
                            glassSize = whiteGlass,
                            ballFill = WhiteBall,
                            ballShade = WhiteShade,
                            numberColor = Background,
                            pulse = frame,
                        )
                        LotteryMachine(
                            drum = bonusDrum,
                            glassSize = bonusGlass,
                            ballFill = bonusColor(game),
                            ballShade = bonusShade(game),
                            numberColor = if (game == LotteryGame.MEGA_MILLIONS) OnAccent else Ink,
                            pulse = frame,
                        )
                    }
                }
                val trayWins = if (finished) winningBalls(picks, whites.toSet(), bonus) else null
                Row(
                    modifier = Modifier
                        .clip(RoundedCornerShape(30.dp))
                        .background(ColorTray)
                        .padding(horizontal = 8.dp, vertical = 6.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    val shownWhites = whites.take(visibleWhites)
                    repeat(5) { index ->
                        val number = shownWhites.getOrNull(index)
                        if (number == null) {
                            EmptySlot()
                        } else {
                            ShadedBall(
                                number.toString(),
                                WhiteBall,
                                WhiteShade,
                                Background,
                                40.dp,
                                filled = trayWins?.whites?.contains(number) ?: true,
                            )
                        }
                    }
                    if (showBonus && bonus != 0) {
                        ShadedBall(
                            bonus.toString(),
                            bonusColor(game),
                            bonusShade(game),
                            if (game == LotteryGame.MEGA_MILLIONS) OnAccent else Ink,
                            40.dp,
                            filled = trayWins?.bonus ?: true,
                        )
                    } else {
                        EmptySlot()
                    }
                }
                Text(status, color = InkSecondary, style = Meta)
            }
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(20.dp))
                    .background(Surface)
                    .border(1.dp, Border, RoundedCornerShape(20.dp))
                    .padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Text(resultTitle, color = resultColor, style = GameName)
                Text(
                    "Jackpot odds are 1 in ${game.jackpotOddsLabel().removePrefix("1 in ")} per pick.",
                    color = InkMuted,
                    style = Caption,
                )
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text("Your picks", color = Ink, style = MetaLabel)
                    Text("${picks.size} of 10", color = InkMuted, style = Meta)
                }
                picks.forEachIndexed { index, pick ->
                    val outcome = scored.getOrNull(index)
                    val lineWins = if (finished) winningBalls(listOf(pick), whites.toSet(), bonus) else null
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        Row(
                            modifier = Modifier
                                .weight(1f)
                                .horizontalScroll(rememberScrollState())
                                .clickable(enabled = !drawing) {
                                    editingIndex = index
                                    editing = true
                                    pickNotice = null
                                },
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            Text("${index + 1}", color = InkMuted, style = Caption, modifier = Modifier.size(width = 22.dp, height = 40.dp))
                            pick.take(5).forEach { ball ->
                                ShadedBall(
                                    ball.toString(),
                                    WhiteBall,
                                    WhiteShade,
                                    Background,
                                    40.dp,
                                    filled = lineWins?.whites?.contains(ball) ?: true,
                                )
                            }
                            ShadedBall(
                                pick[5].toString(),
                                bonusColor(game),
                                bonusShade(game),
                                if (game == LotteryGame.MEGA_MILLIONS) OnAccent else Ink,
                                40.dp,
                                filled = lineWins?.bonus ?: true,
                            )
                            if (finished && outcome != null) {
                                Text(
                                    if (outcome.prize > 0L) formatMoney(outcome.prize) else "No prize",
                                    color = if (outcome.prize > 0L) Win else InkMuted,
                                    style = Caption,
                                )
                            }
                        }
                        Box(
                            modifier = Modifier
                                .size(32.dp)
                                .semantics { contentDescription = "Remove pick" }
                                .clickable(enabled = !drawing) { picks.removeAt(index); resetDraw() },
                            contentAlignment = Alignment.Center,
                        ) {
                            Text("×", color = InkMuted, style = SectionTitle)
                        }
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    Button(
                        onClick = {
                            editingIndex = null
                            pickNotice = null
                            editing = true
                        },
                        enabled = !drawing && picks.size < 10,
                        modifier = Modifier.weight(1f).height(44.dp),
                        shape = RoundedCornerShape(22.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = Surface, contentColor = Ink),
                        border = androidx.compose.foundation.BorderStroke(1.dp, BorderStrong),
                    ) { Text("+  Pick my own", style = MetaLabel) }
                    Button(
                        onClick = {
                            if (picks.size < 10) {
                                val line = freshQuickPick(game, picks)
                                if (line == null) {
                                    pickNotice = "That set is already picked"
                                } else {
                                    picks.add(line)
                                    pickNotice = null
                                    resetDraw()
                                }
                            }
                        },
                        enabled = !drawing && picks.size < 10,
                        modifier = Modifier.weight(1f).height(44.dp),
                        shape = RoundedCornerShape(22.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = Surface, contentColor = Ink),
                        border = androidx.compose.foundation.BorderStroke(1.dp, BorderStrong),
                    ) { Text("⇄  Quick pick", style = MetaLabel) }
                }
                if (pickNotice != null) {
                    Text(pickNotice!!, color = Loss, style = Meta)
                }
            }
        }
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .background(Nav)
                .border(width = 1.dp, color = NavDivider)
                .padding(horizontal = 16.dp, vertical = 12.dp),
        ) {
            Button(
                onClick = {
                    if (drawing) return@Button
                    scope.launch {
                        drawing = true
                        finished = false
                        visibleWhites = 0
                        showBonus = false
                        val freshSpeed = SettingsStore(context).load().speed
                        speed = freshSpeed
                        val source = RandomDrawSource(game.whiteMax, game.bonusMax, Random)
                        val drawnWhites = IntArray(5)
                        val drawnBonus = source.next(drawnWhites)
                        val order = drawnWhites.copyOf()
                        whites = order.toList()
                        bonus = drawnBonus
                        val results = scorePicks(game, picks, whites, drawnBonus, jackpot)
                        whiteDrum.refill(game.whiteMax, order.toList())
                        bonusDrum.refill(game.bonusMax, listOf(drawnBonus))
                        if (freshSpeed == SimSpeed.MAX) {
                            order.forEach { whiteDrum.take(it) }
                            bonusDrum.take(drawnBonus)
                            whiteDrum.settle()
                            bonusDrum.settle()
                            var guard = 0
                            while (guard < 80) {
                                val whiteMoving = whiteDrum.step()
                                val bonusMoving = bonusDrum.step()
                                if (!whiteMoving && !bonusMoving) break
                                guard += 1
                            }
                            frame += 1
                        } else {
                            pace[0] = if (freshSpeed == SimSpeed.FAST) 10 else 1
                            whiteDrum.setMixing(true)
                            bonusDrum.setMixing(true)
                            physicsGeneration += 1
                            var taken = 0
                            var bonusTaken = false
                            val steps = singleDrawReveal(freshSpeed, game.bonusName())
                            for (step in steps) {
                                if (step.delayBeforeMillis > 0L) delay(step.delayBeforeMillis)
                                while (taken < step.visibleWhites && taken < order.size) {
                                    whiteDrum.take(order[taken])
                                    taken += 1
                                }
                                if (step.showBonus && !bonusTaken) {
                                    bonusDrum.take(drawnBonus)
                                    bonusTaken = true
                                    whiteDrum.setMixing(false)
                                    bonusDrum.setMixing(false)
                                }
                                visibleWhites = step.visibleWhites
                                showBonus = step.showBonus
                                status = step.status
                            }
                        }
                        if (freshSpeed == SimSpeed.MAX) {
                            visibleWhites = 5
                            showBonus = true
                            status = "Draw complete"
                        }
                        scored = results
                        finished = true
                        drawing = false
                    }
                },
                enabled = !drawing,
                modifier = Modifier.fillMaxWidth().height(52.dp),
                shape = RoundedCornerShape(26.dp),
                colors = ButtonDefaults.buttonColors(containerColor = Accent, contentColor = OnAccent),
            ) {
                Text(if (drawing) "Drawing" else "Draw", style = ButtonLabel, fontWeight = FontWeight.SemiBold)
            }
        }
    }
    }
}

private const val TEXT_SCALE = 1.5f
private const val DRUM_PAIR_FRACTION = 0.83f
private const val REFERENCE_WHITE_GLASS = 176f
private const val REFERENCE_BONUS_GLASS = 120f

internal data class WinningBalls(val whites: Set<Int>, val bonus: Boolean)

internal fun winningBalls(picks: List<List<Int>>, drawnWhites: Set<Int>, drawnBonus: Int): WinningBalls {
    val whites = LinkedHashSet<Int>()
    var bonusWins = false
    for (pick in picks) {
        if (pick.size < 6) {
            continue
        }
        val hits = ArrayList<Int>(5)
        for (index in 0 until 5) {
            if (pick[index] in drawnWhites) {
                hits.add(pick[index])
            }
        }
        val bonusHit = pick[5] == drawnBonus
        if (prizeTierIndex(hits.size, bonusHit) == NO_PRIZE_TIER) {
            continue
        }
        whites.addAll(hits)
        if (bonusHit) {
            bonusWins = true
        }
    }
    return WinningBalls(whites, bonusWins)
}

private fun scorePicks(
    game: LotteryGame,
    picks: List<List<Int>>,
    whites: List<Int>,
    bonus: Int,
    jackpot: Long,
): List<ScoredPick> {
    val whiteSet = whites.toSet()
    return picks.map { pick ->
        var matches = 0
        for (index in 0 until 5) {
            if (pick[index] in whiteSet) matches += 1
        }
        val tier = prizeTierIndex(matches, pick[5] == bonus)
        val prize = if (tier == NO_PRIZE_TIER) {
            0L
        } else if (game == LotteryGame.MEGA_MILLIONS && tier != 0) {
            game.payout(tier, jackpot, Random.nextInt(MEGA_MILLIONS_MULTIPLIERS.size))
        } else {
            game.payout(tier, jackpot)
        }
        ScoredPick(pick, prize, tier)
    }
}

@Composable
private fun EmptySlot() {
    Canvas(modifier = Modifier.size(40.dp)) {
        drawCircle(
            color = androidx.compose.ui.graphics.Color(0xFF34405E),
            style = Stroke(
                width = 1.5.dp.toPx(),
                pathEffect = PathEffect.dashPathEffect(floatArrayOf(5f, 4f), 0f),
            ),
        )
    }
}

private fun bonusColor(game: LotteryGame): androidx.compose.ui.graphics.Color {
    return when (game) {
        LotteryGame.POWERBALL -> com.lotterysimulator.ui.theme.PowerballRed
        LotteryGame.MEGA_MILLIONS -> com.lotterysimulator.ui.theme.MegaMillionsGold
        LotteryGame.SUPERLOTTO_PLUS -> com.lotterysimulator.ui.theme.SuperLottoBlue
    }
}

private fun bonusShade(game: LotteryGame): androidx.compose.ui.graphics.Color {
    return when (game) {
        LotteryGame.POWERBALL -> androidx.compose.ui.graphics.Color(0xFFA8262B)
        LotteryGame.MEGA_MILLIONS -> androidx.compose.ui.graphics.Color(0xFFB97F12)
        LotteryGame.SUPERLOTTO_PLUS -> androidx.compose.ui.graphics.Color(0xFF2357B0)
    }
}

private val WhiteBall = androidx.compose.ui.graphics.Color(0xFFF1ECE1)
private val WhiteShade = androidx.compose.ui.graphics.Color(0xFFA9A293)

private val ColorTray = androidx.compose.ui.graphics.Color(0xFF0B1120)
