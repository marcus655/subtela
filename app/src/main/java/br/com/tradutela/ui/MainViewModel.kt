package br.com.tradutela.ui

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import br.com.tradutela.TraduTelaApp
import br.com.tradutela.analytics.AnalyticsEvent
import br.com.tradutela.model.AppSettings
import br.com.tradutela.model.EntitlementState
import br.com.tradutela.model.FreeUsageState
import br.com.tradutela.model.ModelCatalogEntry
import br.com.tradutela.model.SessionStatus
import br.com.tradutela.service.TranslatorOverlayService
import br.com.tradutela.util.FreemiumPolicy
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class MainViewModel(application: Application) : AndroidViewModel(application) {
    private val app = application
    private val container = (application as TraduTelaApp).container

    private val busyModels = MutableStateFlow<Set<String>>(emptySet())
    private val modelCatalog = MutableStateFlow(emptyList<ModelCatalogEntry>())
    private val transientMessage = MutableStateFlow<String?>(null)

    private val coreState: Flow<CoreUiState> = combine(
        container.appSettingsRepository.settings,
        container.entitlementRepository.state,
        container.freeUsageRepository.usage,
        container.sessionStatusRepository.status,
    ) { settings, entitlement, usage, session ->
        CoreUiState(
            settings = settings,
            entitlement = entitlement,
            usage = usage,
            session = session,
        )
    }

    val uiState: StateFlow<MainUiState> = combine(
        coreState,
        modelCatalog,
        busyModels,
        transientMessage,
    ) { core, models, busy, message ->
        MainUiState(
            settings = core.settings,
            entitlement = core.entitlement,
            usage = core.usage,
            session = core.session,
            modelCatalog = models,
            busyModels = busy,
            transientMessage = message,
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = MainUiState(),
    )

    init {
        viewModelScope.launch {
            container.entitlementRepository.refresh()
            refreshModels()
        }
        viewModelScope.launch {
            container.appSettingsRepository.settings.collect { settings ->
                container.analyticsTracker.setEnabled(settings.analyticsEnabled)
            }
        }
    }

    fun acceptOnboarding() {
        viewModelScope.launch {
            container.appSettingsRepository.setOnboardingCompleted(true)
            container.analyticsTracker.track(AnalyticsEvent.OnboardingAccepted)
        }
    }

    fun setBubbleClusterGap(px: Int) {
        viewModelScope.launch {
            container.appSettingsRepository.setBubbleClusterGapPx(px)
        }
    }

    fun acceptTutorial() {
        viewModelScope.launch {
            container.appSettingsRepository.setTutorialCompleted(true)
        }
    }

    fun replayTutorial() {
        viewModelScope.launch {
            container.appSettingsRepository.setTutorialCompleted(false)
        }
    }

    fun setAnalyticsEnabled(enabled: Boolean) {
        viewModelScope.launch {
            container.appSettingsRepository.setAnalyticsEnabled(enabled)
        }
    }

    fun setRefreshInterval(refreshIntervalMs: Long) {
        val adjusted = FreemiumPolicy.clampRefreshInterval(
            requestedMs = refreshIntervalMs,
            isPro = uiState.value.entitlement.isPro,
        )
        viewModelScope.launch {
            container.appSettingsRepository.setRefreshIntervalMs(adjusted)
            // So empurra para o servico se ele ja estiver ativo.
            // Caso contrario, o proximo "Ativar bolha" pega o novo valor.
            if (uiState.value.session.serviceRunning) {
                TranslatorOverlayService.updateRefreshInterval(app, adjusted)
            }
        }
    }

    fun restorePurchases() {
        viewModelScope.launch {
            container.entitlementRepository.restorePurchases()
        }
    }

    fun refreshBilling() {
        viewModelScope.launch {
            container.entitlementRepository.refresh()
        }
    }

    fun refreshModels() {
        viewModelScope.launch {
            modelCatalog.value = container.translationEngine.listModels()
        }
    }

    fun runQuickEnglishTest() {
        viewModelScope.launch {
            container.analyticsTracker.track(AnalyticsEvent.QuickTranslationTest)
            transientMessage.value = "Preparando teste rapido..."
            val result = container.translationEngine.translateText(
                text = "Open settings and continue",
                sourceLanguageHint = "en",
            )
            transientMessage.value = result.fold(
                onSuccess = { translated ->
                    "Teste pronto: Open settings and continue -> $translated"
                },
                onFailure = { error ->
                    "Teste falhou (${error.javaClass.simpleName}): ${error.message ?: "sem detalhe"}. Conecte a internet e tente de novo."
                },
            )
            refreshModels()
        }
    }

    fun downloadModel(languageTag: String) {
        updateBusyModel(languageTag, true)
        viewModelScope.launch {
            container.analyticsTracker.track(AnalyticsEvent.ModelDownloadRequested)
            val result = container.translationEngine.downloadModel(languageTag)
            transientMessage.value = result.fold(
                onSuccess = {
                    if (languageTag == "pt") {
                        "Base em portugues baixada para uso offline."
                    } else {
                        "Modelo de $languageTag baixado com a base em portugues."
                    }
                },
                onFailure = { "Nao foi possivel baixar o modelo agora." },
            )
            updateBusyModel(languageTag, false)
            refreshModels()
        }
    }

    fun deleteModel(languageTag: String) {
        updateBusyModel(languageTag, true)
        viewModelScope.launch {
            val result = container.translationEngine.deleteModel(languageTag)
            transientMessage.value = result.fold(
                onSuccess = {
                    container.analyticsTracker.track(AnalyticsEvent.ModelRemoved)
                    "Modelo removido do aparelho."
                },
                onFailure = { "Nao foi possivel remover o modelo." },
            )
            updateBusyModel(languageTag, false)
            refreshModels()
        }
    }

    fun consumeMessage() {
        transientMessage.value = null
    }

    fun trackPaywallView() {
        container.analyticsTracker.track(AnalyticsEvent.PaywallViewed)
    }

    fun trackOverlayPermissionGranted() {
        container.analyticsTracker.track(AnalyticsEvent.OverlayPermissionGranted)
    }

    fun trackNotificationPermissionGranted() {
        container.analyticsTracker.track(AnalyticsEvent.NotificationPermissionGranted)
    }

    fun trackCapturePermissionGranted() {
        container.analyticsTracker.track(AnalyticsEvent.CapturePermissionGranted)
    }

    private fun updateBusyModel(languageTag: String, busy: Boolean) {
        busyModels.value = busyModels.value.toMutableSet().apply {
            if (busy) add(languageTag) else remove(languageTag)
        }
    }

    private data class CoreUiState(
        val settings: AppSettings,
        val entitlement: EntitlementState,
        val usage: FreeUsageState,
        val session: SessionStatus,
    )
}
