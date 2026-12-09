package com.lotterysimulator.engine

import com.lotterysimulator.domain.TicketEntry
import java.util.Locale

data class CurvePoint(
    val draw: Long,
    val spent: Long,
    val won: Long,
)

/**
 * Compact per-run snapshot persisted alongside aggregate counters in Room (~2–6 KB).
 * Restores historic charts, tenth-of-run bars, exact first-reached milestones,
 * top 30 biggest wins, big-win chart tick positions, and the saved ticket lines.
 */
data class RunSnapshot(
    val entries: List<TicketEntry>,
    val curve: List<CurvePoint>,
    val tenths: List<Long>,
    val firstReached: List<Long>,
    val topWins: List<RecordedDraw>,
    val bigWinPositions: List<Float>,
    val finalJackpot: Long = -1L,
) {
    companion object {
        const val TARGET_CURVE_POINTS = 60
        const val TENTH_COUNT = 10
        const val MILESTONE_COUNT = 5
        const val TOP_WINS_LIMIT = 30
        const val BIG_WIN_POSITIONS_LIMIT = 60
    }
}

/**
 * Compact, self-contained versioned wire format ("v1|...") for storing [RunSnapshot]
 * in a single SQLite TEXT column with zero external serialization dependencies.
 */
object RunSnapshotCodec {
    private const val VERSION = "v1"

    fun encode(snapshot: RunSnapshot): String {
        val sb = StringBuilder(2048)
        sb.append(VERSION).append('|')

        // Section 1: ticket entries ("qp:n0,n1,n2,n3,n4,b;...")
        snapshot.entries.forEachIndexed { idx, entry ->
            if (idx > 0) sb.append(';')
            sb.append(if (entry.isQuickPick) '1' else '0').append(':')
            for (k in 0 until entry.numbers.size) {
                if (k > 0) sb.append(',')
                sb.append(entry.numbers[k])
            }
        }
        sb.append('|')

        // Section 2: 5 first-reached draw numbers (-1 when unreached)
        snapshot.firstReached.forEachIndexed { idx, draw ->
            if (idx > 0) sb.append(',')
            sb.append(draw)
        }
        sb.append('|')

        // Section 3: 10 tenth-of-run won-back totals
        snapshot.tenths.forEachIndexed { idx, value ->
            if (idx > 0) sb.append(',')
            sb.append(value)
        }
        sb.append('|')

        // Section 4: ~60 cumulative curve points ("draw,spent,won;...")
        snapshot.curve.forEachIndexed { idx, pt ->
            if (idx > 0) sb.append(';')
            sb.append(pt.draw).append(',').append(pt.spent).append(',').append(pt.won)
        }
        sb.append('|')

        // Section 5: top 30 biggest wins ("draw,payout,tier,lineIdx,qp,w0,w1,w2,w3,w4,bonus;...")
        snapshot.topWins.forEachIndexed { idx, win ->
            if (idx > 0) sb.append(';')
            sb.append(win.drawNumber).append(',')
                .append(win.payout).append(',')
                .append(win.topTier).append(',')
                .append(win.winningLineIndex).append(',')
                .append(if (win.isQuickPick) '1' else '0')
            for (k in 0 until 5) {
                sb.append(',').append(win.whites.getOrElse(k) { 0 })
            }
            sb.append(',').append(win.bonus)
        }
        sb.append('|')

        // Section 6: big-win X-positions in [0.0000..1.0000]
        snapshot.bigWinPositions.forEachIndexed { idx, pos ->
            if (idx > 0) sb.append(',')
            sb.append(String.format(Locale.US, "%.4f", pos.coerceIn(0f, 1f)))
        }
        if (snapshot.finalJackpot >= 0L) {
            sb.append('|').append(snapshot.finalJackpot)
        }
        return sb.toString()
    }

    fun decode(raw: String): RunSnapshot? {
        if (raw.isBlank()) return null
        val parts = raw.split('|')
        if ((parts.size != 7 && parts.size != 8) || parts[0] != VERSION) return null
        return runCatching {
            val entries = if (parts[1].isEmpty()) {
                emptyList()
            } else {
                parts[1].split(';').mapNotNull { token ->
                    val colon = token.indexOf(':')
                    if (colon <= 0) return@mapNotNull null
                    val qp = token.substring(0, colon) == "1"
                    val nums = token.substring(colon + 1).split(',').map { it.toInt() }.toIntArray()
                    if (nums.size == 6) TicketEntry(nums, qp) else null
                }
            }
            val firstReached = if (parts[2].isEmpty()) {
                List(RunSnapshot.MILESTONE_COUNT) { -1L }
            } else {
                parts[2].split(',').map { it.toLong() }
            }
            val tenths = if (parts[3].isEmpty()) {
                emptyList()
            } else {
                parts[3].split(',').map { it.toLong() }
            }
            val curve = if (parts[4].isEmpty()) {
                emptyList()
            } else {
                parts[4].split(';').mapNotNull { token ->
                    val fields = token.split(',')
                    if (fields.size != 3) return@mapNotNull null
                    CurvePoint(fields[0].toLong(), fields[1].toLong(), fields[2].toLong())
                }
            }
            val topWins = if (parts[5].isEmpty()) {
                emptyList()
            } else {
                parts[5].split(';').mapNotNull { token ->
                    val f = token.split(',')
                    if (f.size != 11) return@mapNotNull null
                    val qp = f[4] == "1"
                    RecordedDraw(
                        drawNumber = f[0].toLong(),
                        payout = f[1].toLong(),
                        topTier = f[2].toInt(),
                        winningLineIndex = f[3].toInt(),
                        isQuickPick = qp,
                        hasManualWin = !qp,
                        hasQuickPickWin = qp,
                        whites = listOf(f[5].toInt(), f[6].toInt(), f[7].toInt(), f[8].toInt(), f[9].toInt()),
                        bonus = f[10].toInt(),
                    )
                }
            }
            val bigWinPositions = if (parts[6].isEmpty()) {
                emptyList()
            } else {
                parts[6].split(',').map { it.toFloat().coerceIn(0f, 1f) }
            }
            val finalJackpot = if (parts.size >= 8 && parts[7].isNotEmpty()) {
                parts[7].toLong()
            } else {
                -1L
            }
            RunSnapshot(
                entries = entries,
                curve = curve,
                tenths = tenths,
                firstReached = firstReached,
                topWins = topWins,
                bigWinPositions = bigWinPositions,
                finalJackpot = finalJackpot,
            )
        }.getOrNull()
    }
}
