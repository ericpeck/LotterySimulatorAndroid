package com.lotterysimulator.engine

class DrawWindow(val capacity: Int) {
    private val slots = Array(capacity) { DrawSlot() }
    private var nextWrite = 0

    var size: Int = 0
        private set

    init {
        require(capacity > 0)
    }

    fun add(
        drawNumber: Long,
        whites: IntArray,
        bonus: Int,
        payout: Long,
        topTier: Int,
        winningLineIndex: Int = -1,
        isQuickPick: Boolean = false,
        hasManualWin: Boolean = false,
        hasQuickPickWin: Boolean = false,
    ) {
        val slot = slots[nextWrite]
        slot.drawNumber = drawNumber
        for (index in 0 until slot.whites.size) {
            slot.whites[index] = whites[index]
        }
        slot.bonus = bonus
        slot.payout = payout
        slot.topTier = topTier
        slot.winningLineIndex = winningLineIndex
        slot.isQuickPick = isQuickPick
        slot.hasManualWin = hasManualWin
        slot.hasQuickPickWin = hasQuickPickWin
        nextWrite = (nextWrite + 1) % capacity
        if (size < capacity) {
            size += 1
        }
    }

    fun oldestDrawNumber(): Long {
        check(size > 0)
        val index = if (size < capacity) 0 else nextWrite
        return slots[index].drawNumber
    }

    fun newestDrawNumber(): Long {
        check(size > 0)
        val index = (nextWrite - 1 + capacity) % capacity
        return slots[index].drawNumber
    }

    fun snapshot(): List<RecordedDraw> {
        if (size == 0) {
            return emptyList()
        }
        val draws = ArrayList<RecordedDraw>(size)
        val start = if (size < capacity) 0 else nextWrite
        for (offset in 0 until size) {
            val slot = slots[(start + offset) % capacity]
            draws.add(
                RecordedDraw(
                    drawNumber = slot.drawNumber,
                    whites = slot.whites.toList(),
                    bonus = slot.bonus,
                    payout = slot.payout,
                    topTier = slot.topTier,
                    winningLineIndex = slot.winningLineIndex,
                    isQuickPick = slot.isQuickPick,
                    hasManualWin = slot.hasManualWin,
                    hasQuickPickWin = slot.hasQuickPickWin,
                ),
            )
        }
        return draws
    }

    fun recentPayouts(): LongArray {
        if (size == 0) {
            return LongArray(0)
        }
        val payouts = LongArray(size)
        val start = if (size < capacity) 0 else nextWrite
        for (offset in 0 until size) {
            payouts[offset] = slots[(start + offset) % capacity].payout
        }
        return payouts
    }
}

private class DrawSlot {
    var drawNumber: Long = 0L
    val whites = IntArray(5)
    var bonus: Int = 0
    var payout: Long = 0L
    var topTier: Int = -1
    var winningLineIndex: Int = -1
    var isQuickPick: Boolean = false
    var hasManualWin: Boolean = false
    var hasQuickPickWin: Boolean = false
}
