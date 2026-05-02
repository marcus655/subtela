package br.com.tradutela.billing

import android.app.Activity
import br.com.tradutela.model.EntitlementState
import kotlinx.coroutines.flow.StateFlow

interface EntitlementRepository {
    val state: StateFlow<EntitlementState>
    suspend fun refresh()
    suspend fun restorePurchases()
    fun launchPurchase(activity: Activity)
    fun dispose()
}
