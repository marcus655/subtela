package br.com.tradutela.model

import com.android.billingclient.api.ProductDetails

data class EntitlementState(
    val isPro: Boolean = false,
    val billingAvailable: Boolean = false,
    val purchaseInProgress: Boolean = false,
    val productDetails: ProductDetails? = null,
    val lastMessage: String? = null,
)
