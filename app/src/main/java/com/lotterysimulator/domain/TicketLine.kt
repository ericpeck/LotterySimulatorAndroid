package com.lotterysimulator.domain

class TicketEntry(
    val numbers: IntArray,
    val isQuickPick: Boolean,
) {
    fun copy(): TicketEntry = TicketEntry(numbers.copyOf(), isQuickPick)
}

fun lineError(game: LotteryGame, whites: List<Int>, bonus: Int?): String? {
    if (whites.size != 5) {
        return "Pick 5 white balls."
    }
    if (whites.toSet().size != 5) {
        return "White balls must be distinct."
    }
    if (whites.any { ball -> ball !in 1..game.whiteMax }) {
        return "White balls must be from 1 to ${game.whiteMax}."
    }
    if (bonus == null || bonus !in 1..game.bonusMax) {
        val bonusName = when (game) {
            LotteryGame.POWERBALL -> "Powerball"
            LotteryGame.MEGA_MILLIONS -> "Mega Ball"
            LotteryGame.SUPERLOTTO_PLUS -> "Mega"
        }
        return "Pick 1 $bonusName."
    }
    return null
}

/** Whites are a set. The same five whites and the same bonus are one pick. */
fun duplicatePickMessage(existing: List<List<Int>>, candidate: List<Int>, ignoreIndex: Int? = null): String? {
    if (candidate.size < 6) return null
    val clash = existing.withIndex().any { (index, line) ->
        index != ignoreIndex && samePick(line, candidate)
    }
    return if (clash) "That set is already picked" else null
}

fun freshQuickPick(game: LotteryGame, existing: List<List<Int>>, ignoreIndex: Int? = null): List<Int>? {
    repeat(40) {
        val line = quickPick(game).toList()
        if (duplicatePickMessage(existing, line, ignoreIndex) == null) return line
    }
    return null
}

private fun samePick(line: List<Int>, candidate: List<Int>): Boolean {
    if (line.size < 6) return false
    return line.take(5).toSet() == candidate.take(5).toSet() && line[5] == candidate[5]
}

fun List<IntArray>.ticketError(game: LotteryGame): String? {
    if (isEmpty()) {
        return "Add at least one line."
    }
    if (size > 10) {
        return "A ticket can hold 10 lines."
    }
    for (line in this) {
        val error = lineError(game, line.take(5), line.getOrNull(5))
        if (error != null) {
            return error
        }
    }
    return null
}
