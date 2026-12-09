package com.lotterysimulator.domain

enum class LotteryGame(
    val whiteMax: Int,
    val bonusMax: Int,
    val ticketPrice: Long,
    val defaultJackpot: Long,
) {
    POWERBALL(
        whiteMax = 69,
        bonusMax = 26,
        ticketPrice = 2L,
        defaultJackpot = 20_000_000L,
    ),
    MEGA_MILLIONS(
        whiteMax = 70,
        bonusMax = 24,
        ticketPrice = 5L,
        defaultJackpot = 50_000_000L,
    ),
    SUPERLOTTO_PLUS(
        whiteMax = 47,
        bonusMax = 27,
        ticketPrice = 1L,
        defaultJackpot = 7_000_000L,
    ),
    ;

    /**
     * Prize for [tier] at [jackpot].
     * A negative [multiplierSlot] is the Mega Millions base prize, before the multiplier.
     * Slots 0 until [MEGA_MILLIONS_MULTIPLIER_SPAN] multiply every non-jackpot Mega Millions tier.
     * The jackpot is the settings value and is never multiplied.
     */
    fun payout(tier: Int, jackpot: Long, multiplierSlot: Int = -1): Long {
        require(tier in 0 until PRIZE_TIER_COUNT)
        require(jackpot >= 0L)
        return when (this) {
            POWERBALL -> powerballPayout(tier, jackpot)
            MEGA_MILLIONS -> megaMillionsPayout(tier, jackpot, multiplierSlot)
            SUPERLOTTO_PLUS -> superLottoPayout(tier, jackpot)
        }
    }
}

private val POWERBALL_SET_PRIZES = longArrayOf(
    0L,
    1_000_000L,
    50_000L,
    100L,
    100L,
    7L,
    7L,
    4L,
    4L,
)

private fun powerballPayout(tier: Int, jackpot: Long): Long {
    if (tier == 0) {
        return jackpot
    }
    return POWERBALL_SET_PRIZES[tier]
}

/**
 * Preallocated Mega Millions multipliers, one entry per official frequency slot.
 * Effective April 5, 2025, every $5 play includes a randomly assigned multiplier:
 * 2× = 15/32 (1 in 2.13), 3× = 10/32 (1 in 3.20), 4× = 4/32 (1 in 8),
 * 5× = 2/32 (1 in 16), and 10× = 1/32 (1 in 32).
 * Exact mean multiplier is (15×2 + 10×3 + 4×4 + 2×5 + 1×10) / 32 = 96/32 = 3.0.
 */
const val MEGA_MILLIONS_MULTIPLIER_SPAN = 32

const val MEGA_MILLIONS_MEAN_MULTIPLIER = 96.0 / 32.0

const val MEGA_MILLIONS_ROLL_SEED = 0x6A09E667F3BCC909L

val MEGA_MILLIONS_MULTIPLIERS: IntArray = IntArray(MEGA_MILLIONS_MULTIPLIER_SPAN).also { table ->
    val weights = intArrayOf(15, 10, 4, 2, 1)
    val values = intArrayOf(2, 3, 4, 5, 10)
    var cursor = 0
    for (index in values.indices) {
        val weight = weights[index]
        val value = values[index]
        repeat(weight) {
            table[cursor] = value
            cursor += 1
        }
    }
    check(cursor == MEGA_MILLIONS_MULTIPLIER_SPAN)
}

private val MEGA_MILLIONS_BASE_PRIZES = longArrayOf(
    0L,
    1_000_000L,
    10_000L,
    500L,
    200L,
    10L,
    10L,
    7L,
    5L,
)

private fun megaMillionsPayout(tier: Int, jackpot: Long, multiplierSlot: Int): Long {
    if (tier == 0) {
        return jackpot
    }
    val base = MEGA_MILLIONS_BASE_PRIZES[tier]
    if (multiplierSlot < 0) {
        return base
    }
    return base * MEGA_MILLIONS_MULTIPLIERS[multiplierSlot]
}

internal fun megaMillionsMultiplierSlot(state: Long): Int {
    return ((state ushr 1) % MEGA_MILLIONS_MULTIPLIER_SPAN).toInt()
}

internal fun nextMegaMillionsRoll(state: Long): Long {
    var next = state xor (state shl 13)
    next = next xor (next ushr 7)
    next = next xor (next shl 17)
    return if (next == 0L) MEGA_MILLIONS_ROLL_SEED else next
}

const val SUPERLOTTO_JACKPOT_BASELINE = 20_000_000L

private val SUPERLOTTO_BASELINE_PAYOUTS = longArrayOf(
    0L,
    15_537L,
    1_195L,
    104L,
    55L,
    11L,
    11L,
    2L,
    1L,
)

private fun superLottoPayout(tier: Int, jackpot: Long): Long {
    if (tier == 0) {
        return jackpot
    }
    val scaled = SUPERLOTTO_BASELINE_PAYOUTS[tier] * jackpot / SUPERLOTTO_JACKPOT_BASELINE
    return if (scaled < 1L) 1L else scaled
}
