package br.com.tradutela.util

import br.com.tradutela.BuildConfig

object FreemiumPolicy {
    fun clampRefreshInterval(requestedMs: Long, isPro: Boolean): Long {
        return if (isPro) requestedMs else requestedMs.coerceAtLeast(BuildConfig.FREE_REFRESH_INTERVAL_MS)
    }

    fun canStartFreeContinuousCycle(remainingCycles: Int): Boolean = remainingCycles > 0
}
