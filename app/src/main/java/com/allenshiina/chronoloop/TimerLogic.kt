package com.allenshiina.chronoloop

import kotlin.math.ceil

internal data class TimerConfig(
    val totalSeconds: Int = 150,
    val cycleSeconds: Int = 12,
    val cueSeconds: Int = 2,
    val sound: Boolean = true,
    val vibration: Boolean = true
) {
    init {
        require(totalSeconds > 0) { "totalSeconds must be positive" }
        require(cycleSeconds > 0) { "cycleSeconds must be positive" }
        require(cueSeconds >= 0) { "cueSeconds cannot be negative" }
    }

    val cycleCount: Int
        get() = ceil(totalSeconds.toDouble() / cycleSeconds).toInt()

    fun durationOf(index: Int): Int {
        require(index in 0 until cycleCount) { "Cycle index is out of range" }
        return (totalSeconds - index * cycleSeconds).coerceIn(0, cycleSeconds)
    }
}

/**
 * Absolute elapsed-time threshold for the reminder in a cycle.
 * Returns null when reminders are disabled or the actual cycle is too short
 * to contain a distinct pre-end reminder window.
 */
internal fun cueThresholdMillis(index: Int, config: TimerConfig): Long? {
    if (config.cueSeconds == 0 || index !in 0 until config.cycleCount) return null
    val cycleStartMs = index.toLong() * config.cycleSeconds * 1_000L
    val actualDurationMs = config.durationOf(index) * 1_000L
    val cueWindowMs = config.cueSeconds * 1_000L
    if (actualDurationMs <= cueWindowMs) return null
    return cycleStartMs + actualDurationMs - cueWindowMs
}
