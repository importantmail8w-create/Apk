package com.example.data

import android.app.Activity
import android.content.Context
import android.util.Log
import com.android.billingclient.api.BillingClient
import com.android.billingclient.api.BillingClientStateListener
import com.android.billingclient.api.BillingFlowParams
import com.android.billingclient.api.BillingResult
import com.android.billingclient.api.ConsumeParams
import com.android.billingclient.api.PendingPurchasesParams
import com.android.billingclient.api.ProductDetails
import com.android.billingclient.api.Purchase
import com.android.billingclient.api.PurchasesUpdatedListener
import com.android.billingclient.api.QueryProductDetailsParams
import com.android.billingclient.api.QueryPurchasesParams
import com.android.billingclient.api.consumePurchase
import com.android.billingclient.api.queryProductDetails
import com.android.billingclient.api.queryPurchasesAsync
import com.example.data.model.CoinPack
import com.example.data.model.GameCatalog
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

sealed interface BillingConnectionState {
    data object Connecting : BillingConnectionState
    data object Connected : BillingConnectionState
    data class Unavailable(val reason: String) : BillingConnectionState
}

sealed interface BillingEvent {
    data class PurchaseCredited(val pack: CoinPack, val coinsAdded: Long) : BillingEvent
    data class PurchasePending(val packTitle: String) : BillingEvent
    data class PurchaseError(val message: String) : BillingEvent
}

class PlayBillingManager(
    context: Context,
    private val scope: CoroutineScope,
    private val onVerifiedPurchase: suspend (CoinPack, String, String) -> Result<Boolean>
) {
    private val _connectionState = MutableStateFlow<BillingConnectionState>(BillingConnectionState.Connecting)
    val connectionState: StateFlow<BillingConnectionState> = _connectionState.asStateFlow()

    private val _productDetails = MutableStateFlow<Map<String, ProductDetails>>(emptyMap())
    val productDetails: StateFlow<Map<String, ProductDetails>> = _productDetails.asStateFlow()

    private val _events = MutableSharedFlow<BillingEvent>(extraBufferCapacity = 16)
    val events: SharedFlow<BillingEvent> = _events.asSharedFlow()

    private val purchasesUpdatedListener = PurchasesUpdatedListener { billingResult, purchases ->
        when (billingResult.responseCode) {
            BillingClient.BillingResponseCode.OK -> {
                purchases?.forEach { purchase ->
                    scope.launch { processPurchase(purchase) }
                }
            }
            BillingClient.BillingResponseCode.USER_CANCELED -> {
                Log.i(TAG, "User cancelled Play Billing purchase flow")
            }
            else -> {
                Log.w(TAG, "Purchase update error: ${billingResult.responseCode} ${billingResult.debugMessage}")
                _events.tryEmit(
                    BillingEvent.PurchaseError(
                        billingResult.debugMessage.ifBlank { "Google Play purchase could not be completed." }
                    )
                )
            }
        }
    }

    private val billingClient: BillingClient = BillingClient.newBuilder(context.applicationContext)
        .setListener(purchasesUpdatedListener)
        .enablePendingPurchases(
            PendingPurchasesParams.newBuilder()
                .enableOneTimeProducts()
                .build()
        )
        .enableAutoServiceReconnection()
        .build()

    fun startConnection() {
        if (billingClient.isReady) {
            scope.launch {
                queryCatalogProducts()
                restoreUnconsumedPurchases()
            }
            return
        }
        _connectionState.value = BillingConnectionState.Connecting
        billingClient.startConnection(object : BillingClientStateListener {
            override fun onBillingSetupFinished(billingResult: BillingResult) {
                if (billingResult.responseCode == BillingClient.BillingResponseCode.OK) {
                    _connectionState.value = BillingConnectionState.Connected
                    scope.launch {
                        queryCatalogProducts()
                        restoreUnconsumedPurchases()
                    }
                } else {
                    val msg = billingResult.debugMessage.ifBlank {
                        "Google Play Billing unavailable on this device (code ${billingResult.responseCode})."
                    }
                    _connectionState.value = BillingConnectionState.Unavailable(msg)
                }
            }

            override fun onBillingServiceDisconnected() {
                _connectionState.value = BillingConnectionState.Connecting
            }
        })
    }

    suspend fun queryCatalogProducts() {
        if (!billingClient.isReady) return
        val productList = GameCatalog.coinPacks.map { pack ->
            QueryProductDetailsParams.Product.newBuilder()
                .setProductId(pack.productId)
                .setProductType(BillingClient.ProductType.INAPP)
                .build()
        }
        val params = QueryProductDetailsParams.newBuilder()
            .setProductList(productList)
            .build()

        val result = withContext(Dispatchers.IO) {
            billingClient.queryProductDetails(params)
        }
        if (result.billingResult.responseCode == BillingClient.BillingResponseCode.OK) {
            val map = result.productDetailsList.orEmpty().associateBy { it.productId }
            _productDetails.value = map
        } else {
            Log.w(TAG, "Failed to query Play product details: ${result.billingResult.debugMessage}")
        }
    }

    suspend fun restoreUnconsumedPurchases() {
        if (!billingClient.isReady) return
        val params = QueryPurchasesParams.newBuilder()
            .setProductType(BillingClient.ProductType.INAPP)
            .build()
        val result = withContext(Dispatchers.IO) {
            billingClient.queryPurchasesAsync(params)
        }
        if (result.billingResult.responseCode == BillingClient.BillingResponseCode.OK) {
            result.purchasesList.forEach { purchase ->
                processPurchase(purchase)
            }
        }
    }

    fun launchPurchase(activity: Activity, pack: CoinPack, userId: String) {
        if (!billingClient.isReady) {
            _events.tryEmit(
                BillingEvent.PurchaseError("Google Play Store is not connected right now. Please try again.")
            )
            startConnection()
            return
        }

        val details = _productDetails.value[pack.productId]
        if (details == null) {
            _events.tryEmit(
                BillingEvent.PurchaseError(
                    "Product '${pack.productId}' (${pack.priceTierUsd}) is not yet published in Google Play Console."
                )
            )
            return
        }

        val offerToken = details.oneTimePurchaseOfferDetailsList?.firstOrNull()?.offerToken
            ?: details.oneTimePurchaseOfferDetails?.offerToken
            ?: run {
                _events.tryEmit(BillingEvent.PurchaseError("No active Play Store offer found for ${pack.title}."))
                return
            }

        val productDetailsParams = BillingFlowParams.ProductDetailsParams.newBuilder()
            .setProductDetails(details)
            .setOfferToken(offerToken)
            .build()

        val obfuscatedUid = GameRepository.sha256Hex(userId).take(60)
        val flowParams = BillingFlowParams.newBuilder()
            .setProductDetailsParamsList(listOf(productDetailsParams))
            .setObfuscatedAccountId(obfuscatedUid)
            .build()

        val launchResult = billingClient.launchBillingFlow(activity, flowParams)
        if (launchResult.responseCode != BillingClient.BillingResponseCode.OK) {
            _events.tryEmit(
                BillingEvent.PurchaseError(
                    launchResult.debugMessage.ifBlank { "Could not open Google Play checkout." }
                )
            )
        }
    }

    private suspend fun processPurchase(purchase: Purchase) {
        val productId = purchase.products.firstOrNull() ?: return
        val pack = GameCatalog.coinPacks.firstOrNull { it.productId == productId } ?: return

        when (purchase.purchaseState) {
            Purchase.PurchaseState.PENDING -> {
                _events.tryEmit(BillingEvent.PurchasePending(pack.title))
            }
            Purchase.PurchaseState.PURCHASED -> {
                val quantity = purchase.quantity.coerceAtLeast(1)
                val orderId = purchase.orderId ?: "PLAY_${purchase.purchaseTime}"
                val creditResult = onVerifiedPurchase(pack, orderId, purchase.purchaseToken)
                if (creditResult.isSuccess) {
                    val consumeParams = ConsumeParams.newBuilder()
                        .setPurchaseToken(purchase.purchaseToken)
                        .build()
                    val consumeResult = withContext(Dispatchers.IO) {
                        billingClient.consumePurchase(consumeParams)
                    }
                    if (consumeResult.billingResult.responseCode == BillingClient.BillingResponseCode.OK) {
                        val newlyCredited = creditResult.getOrDefault(false)
                        if (newlyCredited) {
                            _events.tryEmit(BillingEvent.PurchaseCredited(pack, pack.coins * quantity))
                        }
                    } else {
                        Log.w(TAG, "Consume failed: ${consumeResult.billingResult.debugMessage}")
                    }
                } else {
                    _events.tryEmit(
                        BillingEvent.PurchaseError(
                            creditResult.exceptionOrNull()?.localizedMessage ?: "Failed to verify purchase in cloud wallet."
                        )
                    )
                }
            }
        }
    }

    fun endConnection() {
        if (billingClient.isReady) {
            billingClient.endConnection()
        }
    }

    private companion object {
        const val TAG = "PlayBillingManager"
    }
}
