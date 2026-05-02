package br.com.tradutela

import br.com.tradutela.util.FreemiumPolicy
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class FreemiumPolicyTest {
    @Test
    fun `free users are clamped to minimum refresh interval`() {
        val result = FreemiumPolicy.clampRefreshInterval(requestedMs = 900L, isPro = false)

        assertEquals(BuildConfig.FREE_REFRESH_INTERVAL_MS, result)
    }

    @Test
    fun `pro users keep requested refresh interval`() {
        val result = FreemiumPolicy.clampRefreshInterval(requestedMs = 900L, isPro = true)

        assertEquals(900L, result)
    }

    @Test
    fun `free continuous cycle requires remaining quota`() {
        assertTrue(FreemiumPolicy.canStartFreeContinuousCycle(1))
        assertFalse(FreemiumPolicy.canStartFreeContinuousCycle(0))
    }
}
