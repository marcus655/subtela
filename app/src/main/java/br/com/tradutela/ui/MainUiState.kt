package br.com.tradutela.ui

import br.com.tradutela.model.AppSettings
import br.com.tradutela.model.EntitlementState
import br.com.tradutela.model.FreeUsageState
import br.com.tradutela.model.ModelCatalogEntry
import br.com.tradutela.model.SessionStatus

data class MainUiState(
    val settings: AppSettings = AppSettings(),
    val entitlement: EntitlementState = EntitlementState(),
    val usage: FreeUsageState = FreeUsageState(),
    val session: SessionStatus = SessionStatus(),
    val modelCatalog: List<ModelCatalogEntry> = emptyList(),
    val busyModels: Set<String> = emptySet(),
    val transientMessage: String? = null,
)
