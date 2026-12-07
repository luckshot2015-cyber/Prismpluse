package com.example.billing

import android.app.Activity
import android.content.Context
import android.util.Log
import com.android.billingclient.api.AcknowledgePurchaseParams
import com.android.billingclient.api.BillingClient
import com.android.billingclient.api.BillingClientStateListener
import com.android.billingclient.api.BillingFlowParams
import com.android.billingclient.api.BillingResult
import com.android.billingclient.api.PendingPurchasesParams
import com.android.billingclient.api.ProductDetails
import com.android.billingclient.api.Purchase
import com.android.billingclient.api.PurchasesUpdatedListener
import com.android.billingclient.api.QueryProductDetailsParams
import com.android.billingclient.api.QueryPurchasesParams
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

sealed interface BillingUiState {
  data object Connecting : BillingUiState

  data class Ready(val formattedPrice: String) : BillingUiState

  data object Purchased : BillingUiState

  data class Unavailable(val reason: String) : BillingUiState
}

class BillingManager(
  context: Context,
  private val onProPassVerified: () -> Unit,
) {
  companion object {
    const val PRODUCT_PRO_PASS = "prism_pass_pro"
    private const val TAG = "BillingManager"
  }

  private val _state = MutableStateFlow<BillingUiState>(BillingUiState.Connecting)
  val state: StateFlow<BillingUiState> = _state.asStateFlow()

  private var proPassProductDetails: ProductDetails? = null

  private val purchasesUpdatedListener = PurchasesUpdatedListener { billingResult, purchases ->
    when (billingResult.responseCode) {
      BillingClient.BillingResponseCode.OK -> {
        purchases?.forEach { handlePurchase(it) }
      }
      BillingClient.BillingResponseCode.USER_CANCELED -> {
        Log.i(TAG, "User cancelled Play Billing flow")
      }
      BillingClient.BillingResponseCode.ITEM_ALREADY_OWNED -> {
        queryExistingPurchases()
      }
      else -> {
        Log.w(TAG, "Billing error ${billingResult.responseCode}: ${billingResult.debugMessage}")
      }
    }
  }

  private val billingClient: BillingClient =
    BillingClient.newBuilder(context.applicationContext)
      .setListener(purchasesUpdatedListener)
      .enablePendingPurchases(
        PendingPurchasesParams.newBuilder().enableOneTimeProducts().build()
      )
      .enableAutoServiceReconnection()
      .build()

  fun startConnection() {
    if (billingClient.isReady) {
      queryProductDetails()
      queryExistingPurchases()
      return
    }
    _state.value = BillingUiState.Connecting
    billingClient.startConnection(
      object : BillingClientStateListener {
        override fun onBillingSetupFinished(billingResult: BillingResult) {
          if (billingResult.responseCode == BillingClient.BillingResponseCode.OK) {
            queryProductDetails()
            queryExistingPurchases()
          } else {
            _state.value =
              BillingUiState.Unavailable(
                "Google Play Billing unavailable (${billingResult.debugMessage.ifBlank { "Play Store required" }})"
              )
          }
        }

        override fun onBillingServiceDisconnected() {
          Log.w(TAG, "Billing service disconnected")
        }
      }
    )
  }

  private fun queryProductDetails() {
    val productList =
      listOf(
        QueryProductDetailsParams.Product.newBuilder()
          .setProductId(PRODUCT_PRO_PASS)
          .setProductType(BillingClient.ProductType.INAPP)
          .build()
      )
    val params = QueryProductDetailsParams.newBuilder().setProductList(productList).build()
    billingClient.queryProductDetailsAsync(params) { billingResult, productDetailsResult ->
      if (billingResult.responseCode == BillingClient.BillingResponseCode.OK) {
        val details = productDetailsResult.productDetailsList.firstOrNull()
        if (details != null) {
          proPassProductDetails = details
          val price = details.oneTimePurchaseOfferDetails?.formattedPrice ?: "$5.99"
          if (_state.value !is BillingUiState.Purchased) {
            _state.value = BillingUiState.Ready(price)
          }
        } else if (_state.value !is BillingUiState.Purchased) {
          _state.value =
            BillingUiState.Unavailable(
              "Product \"$PRODUCT_PRO_PASS\" ($5.99) is not yet published in Google Play Console for this build."
            )
        }
      } else if (_state.value !is BillingUiState.Purchased) {
        _state.value =
          BillingUiState.Unavailable(
            "Unable to fetch Play Store catalog: ${billingResult.debugMessage}"
          )
      }
    }
  }

  fun queryExistingPurchases() {
    if (!billingClient.isReady) return
    val params =
      QueryPurchasesParams.newBuilder()
        .setProductType(BillingClient.ProductType.INAPP)
        .build()
    billingClient.queryPurchasesAsync(params) { billingResult, purchases ->
      if (billingResult.responseCode == BillingClient.BillingResponseCode.OK) {
        purchases.forEach { handlePurchase(it) }
      }
    }
  }

  private fun handlePurchase(purchase: Purchase) {
    if (PRODUCT_PRO_PASS !in purchase.products) return
    if (purchase.purchaseState == Purchase.PurchaseState.PURCHASED) {
      if (!purchase.isAcknowledged) {
        val ackParams =
          AcknowledgePurchaseParams.newBuilder()
            .setPurchaseToken(purchase.purchaseToken)
            .build()
        billingClient.acknowledgePurchase(ackParams) { ackResult ->
          if (ackResult.responseCode == BillingClient.BillingResponseCode.OK) {
            _state.value = BillingUiState.Purchased
            onProPassVerified()
          }
        }
      } else {
        _state.value = BillingUiState.Purchased
        onProPassVerified()
      }
    }
  }

  fun launchProPassPurchase(activity: Activity): Boolean {
    val details = proPassProductDetails ?: return false
    val productParams =
      BillingFlowParams.ProductDetailsParams.newBuilder()
        .setProductDetails(details)
        .build()
    val flowParams =
      BillingFlowParams.newBuilder()
        .setProductDetailsParamsList(listOf(productParams))
        .build()
    val result = billingClient.launchBillingFlow(activity, flowParams)
    return result.responseCode == BillingClient.BillingResponseCode.OK
  }

  fun endConnection() {
    if (billingClient.isReady) {
      billingClient.endConnection()
    }
  }
}
