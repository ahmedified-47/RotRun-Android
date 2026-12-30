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
    const val INTRO_TAG = "intro"
    const val LIFETIME_OPTION = "buy"

    enum class ScreenTwoGate { Show, Wait, Skip }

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
        val listedBase = onBase.firstOrNull { it.offerId.isNullOrBlank() }
            ?: if (productId == Products.MONTHLY) {
                onBase.maxByOrNull { offer -> offer.phases.maxOfOrNull { phase -> phase.priceMicros } ?: 0L }
            } else {
                null
            }
        val intro = when (productId) {
            Products.YEARLY70 -> namedPaidOffer(onBase, FIRST_YEAR_70)
            Products.YEARLY -> namedPaidOffer(onBase, FIRST_YEAR) ?: singlePaidIntro(onBase)
            else -> null
        }
        val base = listedBase ?: intro?.let { syntheticBase(it) } ?: return null
        val chosen = when (productId) {
            Products.YEARLY70 -> intro ?: return null
            Products.YEARLY -> intro ?: base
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

    fun screenTwoGate(status: CatalogStatus, plans: Map<String, PlanQuote>): ScreenTwoGate {
        if (screenTwoQuote(plans) != null) return ScreenTwoGate.Show
        if (status == CatalogStatus.Loading) return ScreenTwoGate.Wait
        return ScreenTwoGate.Skip
    }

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
            paidIntro(offer) && (
                offer.offerId.equals(expected, ignoreCase = true) ||
                    offer.tags.any { it.equals(expected, ignoreCase = true) }
                )
        }

    private fun singlePaidIntro(offers: List<Offer>): Offer? =
        offers.filter { offer ->
            paidIntro(offer) && offer.tags.any { it.equals(INTRO_TAG, ignoreCase = true) }
        }.singleOrNull()

    private fun paidIntro(offer: Offer): Boolean {
        if (offer.offerId.isNullOrBlank()) return false
        return offer.phases.any { it.priceMicros > 0L && it.formattedPrice.isNotBlank() }
    }

    private fun syntheticBase(intro: Offer): Offer {
        val renewal = intro.phases.lastOrNull() ?: intro.phases.first()
        return Offer(
            basePlanId = intro.basePlanId,
            offerId = null,
            tags = emptyList(),
            phases = listOf(renewal),
            offerToken = intro.offerToken,
        )
    }

    private fun quoteFrom(productId: String, chosen: Offer, base: Offer): PlanQuote? {
        val basePhase = base.phases.lastOrNull() ?: return null
        val intro = !chosen.offerId.isNullOrBlank()
        val shown = if (intro) {
            chosen.phases.firstOrNull { phase ->
                phase.priceMicros > 0L &&
                    phase.formattedPrice.isNotBlank() &&
                    phase.priceMicros < basePhase.priceMicros
            } ?: chosen.phases.firstOrNull { it.priceMicros > 0L && it.formattedPrice.isNotBlank() }
        } else {
            chosen.phases.firstOrNull()
        } ?: return null
        if (shown.priceMicros <= 0L || shown.formattedPrice.isBlank()) return null
        val renewalPhase = if (intro) {
            chosen.phases.lastOrNull { it.priceMicros > shown.priceMicros } ?: basePhase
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
