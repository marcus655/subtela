package br.com.tradutela.data

import android.content.Context
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import br.com.tradutela.BuildConfig
import br.com.tradutela.model.AppSettings
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.appDataStore by preferencesDataStore(name = "tradutela_settings")

class AppSettingsRepository(private val context: Context) {
    private object Keys {
        val onboardingCompleted = booleanPreferencesKey("onboarding_completed")
        val analyticsEnabled = booleanPreferencesKey("analytics_enabled")
        val refreshIntervalMs = longPreferencesKey("refresh_interval_ms")
        val bubbleClusterGapPx = intPreferencesKey("bubble_cluster_gap_px")
        val tutorialCompleted = booleanPreferencesKey("tutorial_completed")
    }

    val settings: Flow<AppSettings> = context.appDataStore.data.map(::mapSettings)

    suspend fun setOnboardingCompleted(value: Boolean) {
        context.appDataStore.edit { prefs -> prefs[Keys.onboardingCompleted] = value }
    }

    suspend fun setAnalyticsEnabled(value: Boolean) {
        context.appDataStore.edit { prefs -> prefs[Keys.analyticsEnabled] = value }
    }

    suspend fun setRefreshIntervalMs(value: Long) {
        context.appDataStore.edit { prefs -> prefs[Keys.refreshIntervalMs] = value }
    }

    suspend fun setBubbleClusterGapPx(value: Int) {
        context.appDataStore.edit { prefs -> prefs[Keys.bubbleClusterGapPx] = value.coerceIn(20, 80) }
    }

    suspend fun setTutorialCompleted(value: Boolean) {
        context.appDataStore.edit { prefs -> prefs[Keys.tutorialCompleted] = value }
    }

    private fun mapSettings(preferences: Preferences): AppSettings {
        return AppSettings(
            onboardingCompleted = preferences[Keys.onboardingCompleted] ?: false,
            analyticsEnabled = preferences[Keys.analyticsEnabled] ?: true,
            refreshIntervalMs = preferences[Keys.refreshIntervalMs]
                ?: BuildConfig.FREE_REFRESH_INTERVAL_MS,
            bubbleClusterGapPx = preferences[Keys.bubbleClusterGapPx] ?: 40,
            tutorialCompleted = preferences[Keys.tutorialCompleted] ?: false,
        )
    }
}
