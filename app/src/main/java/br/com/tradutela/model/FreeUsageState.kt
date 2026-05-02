package br.com.tradutela.model

data class FreeUsageState(
    val dateKey: String = "",
    val usedCyclesToday: Int = 0,
    val maxCyclesPerDay: Int = 3,
) {
    val remainingCycles: Int
        get() = (maxCyclesPerDay - usedCyclesToday).coerceAtLeast(0)
}
