package br.com.tradutela

import br.com.tradutela.model.FreeUsageState
import org.junit.Assert.assertEquals
import org.junit.Test

class FreeUsageStateTest {
    @Test
    fun `remaining cycles never goes below zero`() {
        val state = FreeUsageState(
            dateKey = "2026-04-24",
            usedCyclesToday = 7,
            maxCyclesPerDay = 3,
        )

        assertEquals(0, state.remainingCycles)
    }
}
