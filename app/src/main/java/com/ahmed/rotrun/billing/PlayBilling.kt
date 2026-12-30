package com.ahmed.rotrun.billing

import android.app.Activity
import android.content.Context
import android.os.Handler
import android.os.Looper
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
import com.ahmed.rotrun.logic.AccountEntitlements
import com.ahmed.rotrun.logic.CatalogMerge
import com.ahmed.rotrun.logic.CatalogStatus
import com.ahmed.rotrun.logic.OfferQuotes
import com.ahmed.rotrun.logic.PaywallGate
import com.ahmed.rotrun.logic.PlanQuote
import com.ahmed.rotrun.logic.PlayCatalog
import com.ahmed.rotrun.logic.Products

class PlayBilling(
    context: Context,
    private val onEntitlement: (productId: String?, lifetime: Boolean, active: Boolean) -> Unit,
    private val onMessage: (String) -> Unit,
    private val accountId: () -> String? = { null },
    private val onPurchases: (List<AccountEntitlements.PlayPurchase>) -> Unit = {},
) : PurchasesUpdatedListener {
    private val details = HashMap<String, ProductDetails>()
    private val main = Handler(Looper.getMainLooper())
    private val client = BillingClient.newBuilder(context)
        .setListener(this)
        .enablePendingPurchases(
            PendingPurchasesParams.newBuilder().enableOneTimeProducts().build(),
        )
        .enableAutoServiceReconnection()
        .build()
    private var connecting = false
    private var querying = false
    private var retryAttempt = 0
    private val retry = Runnable { start() }

    fun refresh() {
        retryAttempt = 0
        main.removeCallbacks(retry)
        start()
    }

    fun start() {
        if (!PaywallGate.shows) {
            PlayCatalog.status.value = CatalogStatus.Unavailable
            onEntitlement(null, false, false)
            return
        }
        if (PlayCatalog.plans.value.isEmpty()) {
            PlayCatalog.status.value = CatalogStatus.Loading
        }
        if (client.isReady) {
            connecting = false
            queryProducts()
            queryOwned()
            return
        }
        if (connecting) {
            Log.i(TAG, "billing connection already in progress")
            return
        }
        connecting = true
        Log.i(TAG, "starting billing connection")
        client.startConnection(object : BillingClientStateListener {
            override fun onBillingSetupFinished(result: BillingResult) {
                connecting = false
                Log.i(TAG, "billing setup code=${result.responseCode} ${result.debugMessage}")
                if (result.responseCode == BillingClient.BillingResponseCode.OK) {
                    queryProducts()
                    queryOwned()
                } else {
                    if (PlayCatalog.plans.value.isEmpty()) {
                        PlayCatalog.status.value = CatalogStatus.Unavailable
                    }
                    onEntitlement(null, false, false)
                    scheduleRetry("setup ${result.responseCode}")
                }
            }

            override fun onBillingServiceDisconnected() {
                connecting = false
                Log.w(TAG, "billing service disconnected")
                scheduleRetry("disconnected")
            }
        })
    }

    fun buy(activity: Activity, planId: String) {
        if (!PaywallGate.shows) return
        val quote = if (planId == Products.YEARLY70) {
            OfferQuotes.screenTwoQuote(PlayCatalog.plans.value)
        } else {
            PlayCatalog.quote(planId)
        }
        val product = details[planId]
        val token = OfferQuotes.billingToken(planId, quote)
        if (quote == null || product == null || product.productId != planId || token == null) {
            Log.w(TAG, "buy missing quote for $planId quote=${quote != null} product=${product != null}")
            start()
            onMessage("Google Play doesn’t have this plan on this account yet.")
            return
        }
        if (planId == Products.YEARLY70 && product.productId != Products.YEARLY70) {
            onMessage("Google Play doesn’t have this plan on this account yet.")
            return
        }
        val params = BillingFlowParams.ProductDetailsParams.newBuilder()
            .setProductDetails(product)
            .apply { if (token.isNotEmpty()) setOfferToken(token) }
            .build()
        val flow = BillingFlowParams.newBuilder()
            .setProductDetailsParamsList(listOf(params))
            .apply {
                accountId()?.takeIf { it.isNotBlank() }?.let {
                    setObfuscatedAccountId(AccountEntitlements.obfuscatedAccountId(it))
                }
            }
            .build()
        val result = client.launchBillingFlow(activity, flow)
        if (result.responseCode != BillingClient.BillingResponseCode.OK) {
            Log.w(TAG, "launchBillingFlow code=${result.responseCode} ${result.debugMessage}")
            onMessage("Google Play couldn’t open checkout.")
        }
    }

    fun restore() {
        if (!client.isReady) {
            start()
            onMessage("Checking Google Play…")
            return
        }
        queryOwned(announce = false)
    }

    override fun onPurchasesUpdated(result: BillingResult, purchases: MutableList<Purchase>?) {
        if (result.responseCode == BillingClient.BillingResponseCode.USER_CANCELED) return
        if (result.responseCode != BillingClient.BillingResponseCode.OK) {
            onMessage("Google Play couldn’t finish that purchase.")
            return
        }
        purchases.orEmpty().forEach { acknowledge(it) }
        queryOwned()
    }

    private fun queryProducts() {
        if (!client.isReady) {
            start()
            return
        }
        if (querying) {
            Log.i(TAG, "product query already in flight")
            return
        }
        querying = true
        val subs = listOf(Products.MONTHLY, Products.YEARLY, Products.YEARLY70, Products.SUBSCRIPTION).map { id ->
            QueryProductDetailsParams.Product.newBuilder()
                .setProductId(id)
                .setProductType(BillingClient.ProductType.SUBS)
                .build()
        }
        val lifetime = QueryProductDetailsParams.Product.newBuilder()
            .setProductId(Products.LIFETIME)
            .setProductType(BillingClient.ProductType.INAPP)
            .build()
        client.queryProductDetailsAsync(
            QueryProductDetailsParams.newBuilder().setProductList(subs).build(),
        ) { result, detailsResult ->
            val subscriptionsOk = result.responseCode == BillingClient.BillingResponseCode.OK
            val found = if (subscriptionsOk) detailsResult.productDetailsList else emptyList()
            logQuery("subs", result, found, detailsResult.unfetchedProductList.map { "${it.productId}:${it.statusCode}" })
            client.queryProductDetailsAsync(
                QueryProductDetailsParams.newBuilder().setProductList(listOf(lifetime)).build(),
            ) { inAppResult, inAppResultDetails ->
                querying = false
                val lifetimeOk = inAppResult.responseCode == BillingClient.BillingResponseCode.OK
                val lifetimeFound = if (lifetimeOk) inAppResultDetails.productDetailsList else emptyList()
                logQuery("lifetime", inAppResult, lifetimeFound, inAppResultDetails.unfetchedProductList.map { "${it.productId}:${it.statusCode}" })
                publish(found + lifetimeFound, subscriptionsOk, lifetimeOk)
            }
        }
    }

    private fun publish(products: List<ProductDetails>, subscriptionsOk: Boolean, lifetimeOk: Boolean) {
        val quotes = LinkedHashMap<String, PlanQuote>()
        val nextDetails = HashMap<String, ProductDetails>()
        products.forEach { product ->
            when (product.productId) {
                Products.LIFETIME -> {
                    val offer = lifetimeOffer(product)
                    if (offer == null) {
                        Log.w(TAG, "lifetime product has no purchase option")
                        return@forEach
                    }
                    val quote = OfferQuotes.lifetimeQuote(
                        offer.purchaseOptionId,
                        offer.formattedPrice,
                        offer.priceAmountMicros,
                        offer.offerToken.orEmpty(),
                    )
                    if (quote == null) {
                        Log.w(TAG, "lifetime quote dropped option=${offer.purchaseOptionId} price=${offer.formattedPrice}")
                        return@forEach
                    }
                    nextDetails[Products.LIFETIME] = product
                    quotes[Products.LIFETIME] = quote
                }
                Products.MONTHLY, Products.YEARLY, Products.YEARLY70 -> {
                    val offers = product.subscriptionOfferDetails.orEmpty().map { offer ->
                        OfferQuotes.Offer(
                            basePlanId = offer.basePlanId,
                            offerId = offer.offerId,
                            tags = offer.offerTags.orEmpty(),
                            phases = offer.pricingPhases.pricingPhaseList.orEmpty().map { phase ->
                                OfferQuotes.Phase(phase.priceAmountMicros, phase.formattedPrice.orEmpty())
                            },
                            offerToken = offer.offerToken.orEmpty(),
                        )
                    }
                    Log.i(
                        TAG,
                        "offers ${product.productId}: " + offers.joinToString { offer ->
                            "${offer.basePlanId}/${offer.offerId ?: "base"} tags=${offer.tags} phases=${offer.phases.map { it.formattedPrice }}"
                        },
                    )
                    val quote = OfferQuotes.subscriptionQuote(product.productId, offers)
                    if (quote == null) {
                        Log.w(TAG, "subscription quote dropped for ${product.productId}")
                        return@forEach
                    }
                    nextDetails[product.productId] = product
                    quotes[product.productId] = quote
                }
            }
        }
        val outcome = CatalogMerge.afterQuery(PlayCatalog.plans.value, quotes, subscriptionsOk, lifetimeOk)
        if (outcome.keptPrevious) {
            Log.w(TAG, "kept previous Play prices after a failed lookup")
        } else {
            if (subscriptionsOk) {
                listOf(Products.MONTHLY, Products.YEARLY, Products.YEARLY70).forEach { details.remove(it) }
            }
            if (lifetimeOk) details.remove(Products.LIFETIME)
            details.putAll(nextDetails)
        }
        PlayCatalog.plans.value = outcome.plans
        PlayCatalog.status.value = outcome.status
        Log.i(TAG, "catalog status=${outcome.status} plans=${outcome.plans.mapValues { it.value.formattedPrice }}")
        if (outcome.status == CatalogStatus.Ready && outcome.plans.keys.containsAll(listOf(Products.MONTHLY, Products.YEARLY, Products.LIFETIME))) {
            retryAttempt = 0
            main.removeCallbacks(retry)
        } else if (!subscriptionsOk || !lifetimeOk || outcome.plans.isEmpty()) {
            scheduleRetry("catalog incomplete")
        }
    }

    private fun lifetimeOffer(product: ProductDetails): ProductDetails.OneTimePurchaseOfferDetails? {
        val listed = product.oneTimePurchaseOfferDetailsList.orEmpty()
        return listed.firstOrNull { it.purchaseOptionId.equals(OfferQuotes.LIFETIME_OPTION, ignoreCase = true) }
            ?: listed.singleOrNull()
            ?: product.oneTimePurchaseOfferDetails
    }

    private fun queryOwned(announce: Boolean = false) {
        client.queryPurchasesAsync(
            QueryPurchasesParams.newBuilder().setProductType(BillingClient.ProductType.SUBS).build(),
        ) { _, subs ->
            client.queryPurchasesAsync(
                QueryPurchasesParams.newBuilder().setProductType(BillingClient.ProductType.INAPP).build(),
            ) { _, inApp ->
                val owned = (subs + inApp).filter { it.purchaseState == Purchase.PurchaseState.PURCHASED }
                owned.forEach { acknowledge(it) }
                val lifetime = owned.firstOrNull { Products.LIFETIME in it.products }
                val sub = owned.firstOrNull { purchase ->
                    purchase.products.any {
                        it == Products.MONTHLY || it == Products.YEARLY || it == Products.YEARLY70 || it == Products.SUBSCRIPTION
                    }
                }
                when {
                    lifetime != null -> onEntitlement(Products.LIFETIME, true, true)
                    sub != null -> onEntitlement(sub.products.firstOrNull(), false, true)
                    else -> onEntitlement(null, false, false)
                }
                onPurchases(
                    owned.mapNotNull { purchase ->
                        val id = purchase.products.firstOrNull {
                            it == Products.MONTHLY || it == Products.YEARLY || it == Products.YEARLY70 || it == Products.LIFETIME
                        } ?: return@mapNotNull null
                        AccountEntitlements.PlayPurchase(
                            productId = id,
                            purchaseToken = purchase.purchaseToken,
                            kind = if (id == Products.LIFETIME) "inapp" else "subs",
                        )
                    }.take(8),
                )
                if (announce) {
                    onMessage(
                        if (owned.isEmpty()) "No active RotRun Premium purchase found for this account."
                        else "Purchases restored.",
                    )
                }
            }
        }
    }

    private fun acknowledge(purchase: Purchase) {
        if (purchase.isAcknowledged) return
        val params = AcknowledgePurchaseParams.newBuilder().setPurchaseToken(purchase.purchaseToken).build()
        client.acknowledgePurchase(params) { }
    }

    private fun scheduleRetry(reason: String) {
        if (retryAttempt >= MAX_RETRIES) {
            Log.w(TAG, "billing retry exhausted after $reason")
            return
        }
        val delay = (1_000L shl retryAttempt).coerceAtMost(8_000L)
        retryAttempt += 1
        Log.i(TAG, "scheduling billing retry $retryAttempt in ${delay}ms after $reason")
        main.removeCallbacks(retry)
        main.postDelayed(retry, delay)
    }

    private fun logQuery(
        label: String,
        result: BillingResult,
        products: List<ProductDetails>,
        unfetched: List<String>,
    ) {
        Log.i(
            TAG,
            "$label query code=${result.responseCode} ${result.debugMessage} found=${products.map { it.productId }} unfetched=$unfetched",
        )
    }

    companion object {
        private const val TAG = "PlayBilling"
        private const val MAX_RETRIES = 5
    }
}
