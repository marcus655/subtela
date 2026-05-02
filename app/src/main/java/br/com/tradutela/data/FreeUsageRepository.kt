package br.com.tradutela.data

import android.content.Context
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import br.com.tradutela.BuildConfig
import br.com.tradutela.model.FreeUsageState
import java.time.LocalDate
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

private val Context.usageDataStore by preferencesDataStore(name = "tradutela_usage")

class FreeUsageRepository(private val context: Context) {
    private object Keys {
        val date = stringPreferencesKey("date")
        val usedCycles = intPreferencesKey("used_cycles")
    }

    val usage: Flow<FreeUsageState> = context.usageDataStore.data.map(::mapUsage)

    suspend fun currentUsage(): FreeUsageState = usage.first()

    suspend fun consumeCycleIfAvailable(): FreeUsageState {
        val today = todayKey()
        var updatedState = FreeUsageState(dateKey = today, maxCyclesPerDay = BuildConfig.FREE_AUTO_CYCLES_PER_DAY)
        context.usageDataStore.edit { prefs ->
            val current = mapUsage(prefs)
            val normalized = if (current.dateKey == today) current else current.copy(
                dateKey = today,
                usedCyclesToday = 0,
            )
            val nextUsed = if (normalized.remainingCycles > 0) normalized.usedCyclesToday + 1 else normalized.usedCyclesToday
            prefs[Keys.date] = today
            prefs[Keys.usedCycles] = nextUsed
            updatedState = normalized.copy(usedCyclesToday = nextUsed)
        }
        return updatedState
    }

    private fun mapUsage(preferences: Preferences): FreeUsageState {
        val today = todayKey()
        val storedDate = preferences[Keys.date] ?: today
        val storedCycles = preferences[Keys.usedCycles] ?: 0
        return if (storedDate == today) {
            FreeUsageState(
                dateKey = storedDate,
                usedCyclesToday = storedCycles,
                maxCyclesPerDay = BuildConfig.FREE_AUTO_CYCLES_PER_DAY,
            )
        } else {
            FreeUsageState(
                dateKey = today,
                usedCyclesToday = 0,
                maxCyclesPerDay = BuildConfig.FREE_AUTO_CYCLES_PER_DAY,
            )
        }
    }

    private fun todayKey(): String = LocalDate.now().toString()
}
