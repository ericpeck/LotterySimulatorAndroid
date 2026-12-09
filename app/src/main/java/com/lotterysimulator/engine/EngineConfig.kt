package com.lotterysimulator.engine

object EngineConfig {
    const val DEFAULT_DRAW_WINDOW = 10_000
    const val HALL_OF_FAME_BUDGET_BYTES = 10 * 1024 * 1024
    const val BEST_WIN_SLOT_ESTIMATED_BYTES = 84
    val DEFAULT_HALL_OF_FAME_CAPACITY: Int =
        HALL_OF_FAME_BUDGET_BYTES / BEST_WIN_SLOT_ESTIMATED_BYTES
    const val BENCHMARK_DRAWS = 1_000_000L
}
