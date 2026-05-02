package br.com.tradutela.di

import android.content.Context
import br.com.tradutela.analytics.SafeAnalyticsTracker
import br.com.tradutela.billing.EntitlementRepository
import br.com.tradutela.billing.PlayBillingEntitlementRepository
import br.com.tradutela.data.AppSettingsRepository
import br.com.tradutela.data.FreeUsageRepository
import br.com.tradutela.data.SessionStatusRepository
import br.com.tradutela.translation.MlKitTranslationEngine
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

class AppContainer(context: Context) {
    private val appContext = context.applicationContext
    val applicationScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    val analyticsTracker = SafeAnalyticsTracker(appContext)
    val appSettingsRepository = AppSettingsRepository(appContext)
    val freeUsageRepository = FreeUsageRepository(appContext)
    val sessionStatusRepository = SessionStatusRepository()
    val translationEngine = MlKitTranslationEngine()
    val entitlementRepository: EntitlementRepository = PlayBillingEntitlementRepository(
        context = appContext,
        analyticsTracker = analyticsTracker,
        scope = applicationScope,
    )

    init {
        // Pre-aquecer ML Kit langid na inicializacao para nao travar a primeira tradução.
        applicationScope.launch { translationEngine.warmup() }
    }
}
