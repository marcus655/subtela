package br.com.tradutela.billing

import android.app.Activity
import android.content.Context
import br.com.tradutela.BuildConfig
import br.com.tradutela.analytics.AnalyticsEvent
import br.com.tradutela.analytics.AnalyticsTracker
import br.com.tradutela.model.EntitlementState
import com.android.billingclient.api.AcknowledgePurchaseParams
import com.android.billingclient.api.BillingClient
import com.android.billingclient.api.BillingClientStateListener
import com.android.billingclient.api.BillingFlowParams
import com.android.billingclient.api.BillingResult
import com.android.billingclient.api.ProductDetails
import com.android.billingclient.api.Purchase
import com.android.billingclient.api.PurchasesResponseListener
import com.android.billingclient.api.QueryProductDetailsParams
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlin.coroutines.resume

class PlayBillingEntitlementRepository(
    context: Context,
    private val analyticsTracker: AnalyticsTracker,
    private val scope: CoroutineScope,
) : EntitlementRepository {
    private val billingClient = BillingClient.newBuilder(context.applicationContext)
        .setListener(::handlePurchasesUpdated)
        .enablePendingPurchases()
        .build()

    private val mutableState = MutableStateFlow(
        // Em build de debug, libera Pro automatico para testes locais.
        EntitlementState(isPro = BuildConfig.DEBUG, lastMessage = if (BuildConfig.DEBUG) "Pro liberado em modo debug." else null),
    )
    override val state: StateFlow<EntitlementState> = mutableState.asStateFlow()

    private var connectionInFlight = false

    override suspend fun refresh() {
        connectIfNeeded()
        queryProductDetails()
        queryOwnedPurchases()
    }

    override suspend fun restorePurchases() {
        connectIfNeeded()
        queryOwnedPurchases(trackRestore = true)
    }

    override fun launchPurchase(activity: Activity) {
        val productDetails = mutableState.value.productDetails ?: run {
            analyticsTracker.track(AnalyticsEvent.BillingUnavailable)
            mutableState.value = mutableState.value.copy(lastMessage = "Compra indisponivel no momento.")
            return
        }
        analyticsTracker.track(AnalyticsEvent.PurchaseLaunched)
        mutableState.value = mutableState.value.copy(purchaseInProgress = true)
        val params = BillingFlowParams.ProductDetailsParams.newBuilder()
            .setProductDetails(productDetails)
            .build()
        val result = billingClient.launchBillingFlow(
            activity,
            BillingFlowParams.newBuilder()
                .setProductDetailsParamsList(listOf(params))
                .build(),
        )
        if (result.responseCode != BillingClient.BillingResponseCode.OK) {
            mutableState.value = mutableState.value.copy(
                purchaseInProgress = false,
                lastMessage = result.debugMessage,
            )
        }
    }

    override fun dispose() {
        billingClient.endConnection()
    }

    private suspend fun connectIfNeeded() {
        if (billingClient.isReady) {
            mutableState.value = mutableState.value.copy(billingAvailable = true)
            return
        }
        if (connectionInFlight) return
        connectionInFlight = true
        val result = suspendCancellableCoroutine<BillingResult> { continuation ->
            billingClient.startConnection(object : BillingClientStateListener {
                override fun onBillingServiceDisconnected() {
                    mutableState.value = mutableState.value.copy(
                        billingAvailable = false,
                        lastMessage = "Conexao com a Play perdida.",
                    )
                }

                override fun onBillingSetupFinished(billingResult: BillingResult) {
                    continuation.resume(billingResult)
                }
            })
        }
        connectionInFlight = false
        mutableState.value = mutableState.value.copy(
            billingAvailable = result.responseCode == BillingClient.BillingResponseCode.OK,
            lastMessage = if (result.responseCode == BillingClient.BillingResponseCode.OK) null else result.debugMessage,
        )
    }

    private suspend fun queryProductDetails() {
        if (!billingClient.isReady) return
        val params = QueryProductDetailsParams.newBuilder()
            .setProductList(
                listOf(
                    QueryProductDetailsParams.Product.newBuilder()
                        .setProductId(BuildConfig.PRO_UPGRADE_PRODUCT_ID)
                        .setProductType(BillingClient.ProductType.INAPP)
                        .build(),
                ),
            )
            .build()
        val result = suspendCancellableCoroutine<Pair<BillingResult, List<ProductDetails>>> { continuation ->
            billingClient.queryProductDetailsAsync(params) { billingResult, productDetailsList ->
                continuation.resume(billingResult to productDetailsList)
            }
        }
        mutableState.value = mutableState.value.copy(
            productDetails = result.second.firstOrNull(),
            billingAvailable = result.first.responseCode == BillingClient.BillingResponseCode.OK,
            lastMessage = if (result.first.responseCode == BillingClient.BillingResponseCode.OK) null else result.first.debugMessage,
        )
    }

    private suspend fun queryOwnedPurchases(trackRestore: Boolean = false) {
        if (!billingClient.isReady) return
        val listener = PurchasesResponseListener { billingResult, purchases ->
            val owned = purchases.any { purchase ->
                purchase.products.contains(BuildConfig.PRO_UPGRADE_PRODUCT_ID) &&
                    purchase.purchaseState == Purchase.PurchaseState.PURCHASED
            }
            mutableState.value = mutableState.value.copy(
                // Mantem Pro liberado em debug mesmo sem compra na Play.
                isPro = owned || BuildConfig.DEBUG,
                purchaseInProgress = false,
                lastMessage = if (owned) "Modo Pro ativo." else null,
            )
            if (owned && trackRestore) {
                analyticsTracker.track(AnalyticsEvent.PurchaseRestored)
            }
        }
        billingClient.queryPurchasesAsync(
            com.android.billingclient.api.QueryPurchasesParams.newBuilder()
                .setProductType(BillingClient.ProductType.INAPP)
                .build(),
            listener,
        )
    }

    private fun handlePurchasesUpdated(billingResult: BillingResult, purchases: MutableList<Purchase>?) {
        if (billingResult.responseCode != BillingClient.BillingResponseCode.OK || purchases.isNullOrEmpty()) {
            mutableState.value = mutableState.value.copy(
                purchaseInProgress = false,
                lastMessage = billingResult.debugMessage.ifBlank { "Compra cancelada ou indisponivel." },
            )
            return
        }
        scope.launch(Dispatchers.IO) {
            purchases.forEach { purchase ->
                acknowledgeIfNeeded(purchase)
            }
            mutableState.value = mutableState.value.copy(
                isPro = true,
                purchaseInProgress = false,
                lastMessage = "Compra concluida.",
            )
            analyticsTracker.track(AnalyticsEvent.PurchaseCompleted)
        }
    }

    private suspend fun acknowledgeIfNeeded(purchase: Purchase) {
        if (purchase.isAcknowledged) return
        suspendCancellableCoroutine<Unit> { continuation ->
            billingClient.acknowledgePurchase(
                AcknowledgePurchaseParams.newBuilder()
                    .setPurchaseToken(purchase.purchaseToken)
                    .build(),
            ) {
                continuation.resume(Unit)
            }
        }
    }
}
