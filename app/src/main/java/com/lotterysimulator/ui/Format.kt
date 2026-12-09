package com.lotterysimulator.ui

import java.util.Locale
import kotlin.math.abs
import kotlin.math.roundToInt

fun formatMoney(amount: Long): String {
    val sign = if (amount < 0) "−" else ""
    val value = abs(amount)
    val body = when {
        value >= 1_000_000_000L -> String.format(Locale.US, "$%.2fB", value / 1_000_000_000.0)
        value >= 1_000_000L -> String.format(Locale.US, "$%.1fM", value / 1_000_000.0)
        value >= 10_000L -> String.format(Locale.US, "$%.1fK", value / 1_000.0)
        else -> String.format(Locale.US, "$%,d", value)
    }
    return sign + body
}

fun formatCount(value: Long): String = String.format(Locale.US, "%,d", value)

fun formatExactDollars(amount: Long): String {
    val sign = if (amount < 0L) "−" else ""
    return "$sign$${formatCount(abs(amount))}"
}

fun formatDuration(seconds: Double): String {
    if (seconds < 90.0) {
        return "${seconds.roundToInt()} seconds"
    }
    return String.format(Locale.US, "%.1f minutes", seconds / 60.0)
}
