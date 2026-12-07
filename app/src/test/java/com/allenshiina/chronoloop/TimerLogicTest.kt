package com.allenshiina.chronoloop

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class TimerLogicTest {
    @Test
    fun exactDivisibleDurationCreatesExpectedCycles() {
        val config = TimerConfig(totalSeconds = 60, cycleSeconds = 15, cueSeconds = 3)
        assertEquals(4, config.cycleCount)
        assertEquals(listOf(15, 15, 15, 15), (0 until config.cycleCount).map(config::durationOf))
    }

    @Test
    fun reminderOccursThreeSecondsBeforeEachCycleEnds() {
        val config = TimerConfig(totalSeconds = 60, cycleSeconds = 15, cueSeconds = 3)
        assertEquals(12_000L, cueThresholdMillis(0, config))
        assertEquals(27_000L, cueThresholdMillis(1, config))
        assertEquals(42_000L, cueThresholdMillis(2, config))
        assertEquals(57_000L, cueThresholdMillis(3, config))
    }

    @Test
    fun finalShortCycleUsesItsActualDuration() {
        val config = TimerConfig(totalSeconds = 62, cycleSeconds = 15, cueSeconds = 3)
        assertEquals(5, config.cycleCount)
        assertEquals(2, config.durationOf(4))
        assertNull(cueThresholdMillis(4, config))
    }

    @Test
    fun finalCycleLongEnoughCanStillRemindBeforeEnd() {
        val config = TimerConfig(totalSeconds = 63, cycleSeconds = 15, cueSeconds = 3)
        assertEquals(3, config.durationOf(4))
        assertNull(cueThresholdMillis(4, config))
        val longer = config.copy(totalSeconds = 64)
        assertEquals(61_000L, cueThresholdMillis(4, longer))
    }

    @Test
    fun zeroCueDisablesReminder() {
        val config = TimerConfig(totalSeconds = 60, cycleSeconds = 15, cueSeconds = 0)
        assertNull(cueThresholdMillis(0, config))
    }
}
