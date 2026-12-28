package com.ahmed.rotrun.billing

import android.app.Activity
import android.content.Context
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
    private val client = BillingClient.newBuilder(context)
        .setListener(this)
        .enablePendingPurchases(
            PendingPurchasesParams.newBuilder().enableOneTimeProducts().build(),
        )
        .build()

    fun start() {
        if (!PaywallGate.shows) {
            PlayCatalog.status.value = CatalogStatus.Unavailable
            onEntitlement(null, false, false)
            return
        }
        if (client.isReady) {
            queryProducts()
            queryOwned()
            return
        }
        client.startConnection(object : BillingClientStateListener {
            override fun onBillingSetupFinished(result: BillingResult) {
                if (result.responseCode == BillingClient.BillingResponseCode.OK) {
                    queryProducts()
                    queryOwned()
                } else {
                    PlayCatalog.status.value = CatalogStatus.Unavailable
                    onEntitlement(null, false, false)
                }
            }

            override fun onBillingServiceDisconnected() = Unit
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
            val found = if (result.responseCode == BillingClient.BillingResponseCode.OK) {
                detailsResult.productDetailsList
            } else {
                emptyList()
            }
            client.queryProductDetailsAsync(
                QueryProductDetailsParams.newBuilder().setProductList(listOf(lifetime)).build(),
            ) { inAppResult, inAppResultDetails ->
                val all = found.toMutableList()
                if (inAppResult.responseCode == BillingClient.BillingResponseCode.OK) {
                    all += inAppResultDetails.productDetailsList
                }
                publish(all)
            }
        }
    }

    private fun publish(products: List<ProductDetails>) {
        details.clear()
        val quotes = LinkedHashMap<String, PlanQuote>()
        products.forEach { product ->
            when (product.productId) {
                Products.LIFETIME -> {
                    val offer = lifetimeOffer(product) ?: return@forEach
                    val quote = OfferQuotes.lifetimeQuote(
                        offer.purchaseOptionId,
                        offer.formattedPrice,
                        offer.priceAmountMicros,
                        offer.offerToken.orEmpty(),
                    ) ?: return@forEach
                    details[Products.LIFETIME] = product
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
                    val quote = OfferQuotes.subscriptionQuote(product.productId, offers) ?: return@forEach
                    details[product.productId] = product
                    quotes[product.productId] = quote
                }
            }
        }
        PlayCatalog.plans.value = quotes
        PlayCatalog.status.value = if (quotes.isEmpty()) CatalogStatus.Unavailable else CatalogStatus.Ready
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
}
