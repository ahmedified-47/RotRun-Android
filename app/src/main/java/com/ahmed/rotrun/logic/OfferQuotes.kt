package com.ahmed.rotrun.logic

/**
 * Play offer selection that does not need a BillingClient.
 * Screen 2 may show only yearly70 on base plan yearly with offer first-year-70.
 */
object OfferQuotes {
    const val MONTHLY_BASE = "monthly"
    const val YEARLY_BASE = "yearly"
    const val FIRST_YEAR = "first-year"
    const val FIRST_YEAR_70 = "first-year-70"
    const val LIFETIME_OPTION = "buy"

    data class Phase(val priceMicros: Long, val formattedPrice: String)

    data class Offer(
        val basePlanId: String,
        val offerId: String?,
        val tags: List<String>,
        val phases: List<Phase>,
        val offerToken: String,
    )

    fun subscriptionQuote(productId: String, offers: List<Offer>): PlanQuote? {
        val baseId = when (productId) {
            Products.MONTHLY -> MONTHLY_BASE
            Products.YEARLY, Products.YEARLY70 -> YEARLY_BASE
            else -> return null
        }
        val onBase = offers.filter { it.basePlanId.equals(baseId, ignoreCase = true) }
        val base = onBase.firstOrNull { it.offerId.isNullOrBlank() } ?: return null
        val chosen = when (productId) {
            Products.YEARLY70 -> namedPaidOffer(onBase, FIRST_YEAR_70) ?: return null
            Products.YEARLY -> namedPaidOffer(onBase, FIRST_YEAR) ?: base
            else -> base
        }
        return quoteFrom(productId, chosen, base)
    }

    fun lifetimeQuote(optionId: String?, formattedPrice: String, priceMicros: Long, offerToken: String): PlanQuote? {
        if (optionId != null && !optionId.equals(LIFETIME_OPTION, ignoreCase = true) && optionId != Products.LIFETIME) {
            return null
        }
        if (formattedPrice.isBlank() || priceMicros <= 0L) return null
        return PlanQuote(
            id = Products.LIFETIME,
            formattedPrice = formattedPrice,
            priceMicros = priceMicros,
            renewalFormatted = null,
            renewalMicros = null,
            offerToken = offerToken,
            regularFormatted = formattedPrice,
            regularMicros = priceMicros,
        )
    }

    fun acceptsYearly70(quote: PlanQuote?): Boolean {
        if (quote == null) return false
        if (quote.id != Products.YEARLY70) return false
        if (!quote.basePlanId.equals(YEARLY_BASE, ignoreCase = true)) return false
        if (!quote.offerId.equals(FIRST_YEAR_70, ignoreCase = true)) return false
        if (quote.formattedPrice.isBlank() || quote.priceMicros <= 0L) return false
        if (quote.offerToken.isBlank()) return false
        return true
    }

    fun screenTwoQuote(plans: Map<String, PlanQuote>): PlanQuote? =
        plans[Products.YEARLY70].takeIf { acceptsYearly70(it) }

    fun billingToken(planId: String, quote: PlanQuote?): String? {
        if (quote == null || quote.id != planId) return null
        if (planId == Products.YEARLY70) {
            if (!acceptsYearly70(quote)) return null
            return quote.offerToken
        }
        return quote.offerToken
    }

    private fun namedPaidOffer(offers: List<Offer>, expected: String): Offer? =
        offers.firstOrNull { offer ->
            val paid = (offer.phases.firstOrNull()?.priceMicros ?: 0L) > 0L
            paid && (
                offer.offerId.equals(expected, ignoreCase = true) ||
                    offer.tags.any { it.equals(expected, ignoreCase = true) }
                )
        }

    private fun quoteFrom(productId: String, chosen: Offer, base: Offer): PlanQuote? {
        val shown = chosen.phases.firstOrNull() ?: return null
        if (shown.priceMicros <= 0L || shown.formattedPrice.isBlank()) return null
        val basePhase = base.phases.lastOrNull() ?: return null
        val intro = !chosen.offerId.isNullOrBlank()
        val renewalPhase = if (intro) {
            chosen.phases.drop(1).lastOrNull() ?: basePhase
        } else {
            null
        }
        return PlanQuote(
            id = productId,
            formattedPrice = shown.formattedPrice,
            priceMicros = shown.priceMicros,
            renewalFormatted = renewalPhase?.formattedPrice,
            renewalMicros = renewalPhase?.priceMicros,
            offerToken = chosen.offerToken,
            offerId = chosen.offerId,
            basePlanId = chosen.basePlanId,
            regularFormatted = basePhase.formattedPrice,
            regularMicros = basePhase.priceMicros,
        )
    }
}
