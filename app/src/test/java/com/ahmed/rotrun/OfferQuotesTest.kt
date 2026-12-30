package com.ahmed.rotrun

import com.ahmed.rotrun.logic.OfferQuotes
import com.ahmed.rotrun.logic.PlanQuote
import com.ahmed.rotrun.logic.Products
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class OfferQuotesTest {
    private val lifetime = OfferQuotes.lifetimeQuote("buy", "A$299.00", 299_000_000L, "life-token")!!

    @Test
    fun yearly70UsesFirstYear70EvenWhenALifetimePricedOfferIsListedFirst() {
        val decoy = offer("yearly", "lifetime-copy", emptyList(), 299_000_000L, "A$299.00", "decoy")
        val base = offer("yearly", null, emptyList(), 249_990_000L, "A$249.99", "base")
        val seventy = offer(
            "yearly",
            "first-year-70",
            listOf("intro"),
            69_990_000L,
            "A$69.99",
            "y70",
            renewalMicros = 249_990_000L,
            renewalFormatted = "A$249.99",
        )
        val quote = OfferQuotes.subscriptionQuote(Products.YEARLY70, listOf(decoy, base, seventy))
        assertEquals(Products.YEARLY70, quote?.id)
        assertEquals("first-year-70", quote?.offerId)
        assertEquals("yearly", quote?.basePlanId)
        assertEquals("A$69.99", quote?.formattedPrice)
        assertEquals(69_990_000L, quote?.priceMicros)
        assertEquals("A$249.99", quote?.regularFormatted)
        assertEquals("A$249.99", quote?.renewalFormatted)
        assertEquals("y70", quote?.offerToken)
        assertTrue(OfferQuotes.acceptsYearly70(quote))
        assertEquals("y70", OfferQuotes.billingToken(Products.YEARLY70, quote))
    }

    @Test
    fun yearly70DoesNotFallBackToBaseYearlyLifetimeOrAnotherProduct() {
        val base = offer("yearly", null, emptyList(), 249_990_000L, "A$249.99", "base")
        val decoy = offer("yearly", "other", emptyList(), 299_000_000L, "A$299.00", "decoy")
        assertNull(OfferQuotes.subscriptionQuote(Products.YEARLY70, listOf(decoy, base)))
        assertNull(OfferQuotes.subscriptionQuote(Products.YEARLY70, emptyList()))
        val catalog = mapOf(
            Products.LIFETIME to lifetime,
            Products.YEARLY to OfferQuotes.subscriptionQuote(
                Products.YEARLY,
                listOf(base, offer("yearly", "first-year", emptyList(), 99_990_000L, "A$99.99", "fy")),
            )!!,
        )
        assertNull(OfferQuotes.screenTwoQuote(catalog))
        assertNull(OfferQuotes.billingToken(Products.YEARLY70, catalog[Products.YEARLY70]))
        assertFalse(OfferQuotes.acceptsYearly70(lifetime))
        assertNull(OfferQuotes.billingToken(Products.YEARLY70, lifetime))
    }

    @Test
    fun screenTwoRejectsAYearly70SlotThatIsActuallyTheLifetimePrice() {
        val poisoned = PlanQuote(
            id = Products.YEARLY70,
            formattedPrice = lifetime.formattedPrice,
            priceMicros = lifetime.priceMicros,
            renewalFormatted = null,
            renewalMicros = null,
            offerToken = lifetime.offerToken,
            offerId = null,
            basePlanId = null,
        )
        val catalog = mapOf(
            Products.YEARLY70 to poisoned,
            Products.LIFETIME to lifetime,
        )
        assertNull(OfferQuotes.screenTwoQuote(catalog))
        assertNull(OfferQuotes.billingToken(Products.YEARLY70, poisoned))
        assertEquals("life-token", OfferQuotes.billingToken(Products.LIFETIME, lifetime))
    }

    @Test
    fun yearlyStillUsesTheFirstYearOfferWhenConfigured() {
        val base = offer("yearly", null, emptyList(), 249_990_000L, "A$249.99", "base")
        val firstYear = offer(
            "yearly",
            "first-year",
            listOf("intro"),
            99_990_000L,
            "A$99.99",
            "fy",
            renewalMicros = 249_990_000L,
            renewalFormatted = "A$249.99",
        )
        val quote = OfferQuotes.subscriptionQuote(Products.YEARLY, listOf(base, firstYear))
        assertEquals("A$99.99", quote?.formattedPrice)
        assertEquals("fy", quote?.offerToken)
        assertEquals("A$249.99", quote?.renewalFormatted)
        assertEquals("A$249.99", quote?.regularFormatted)
    }

    @Test
    fun yearlyPicksTheFirstYearIntroWhenTheBasePhaseIsListedFirst() {
        val base = offer("yearly", null, emptyList(), 249_990_000L, "A$249.99", "base")
        val firstYear = offer(
            "yearly",
            "first-year",
            listOf("intro"),
            99_990_000L,
            "A$99.99",
            "fy",
            renewalMicros = 249_990_000L,
            renewalFormatted = "A$249.99",
        )
        val quote = OfferQuotes.subscriptionQuote(Products.YEARLY, listOf(base, firstYear))
        assertEquals("first-year", quote?.offerId)
        assertEquals("A$99.99", quote?.formattedPrice)
        assertEquals(99_990_000L, quote?.priceMicros)
        assertEquals("A$249.99", quote?.renewalFormatted)
        assertEquals("fy", quote?.offerToken)
    }

    @Test
    fun yearlyPicksAPaidIntroTagWhenPlayOmitsTheFirstYearOfferId() {
        val base = offer("yearly", null, emptyList(), 249_990_000L, "A$249.99", "base")
        val intro = offer(
            "yearly",
            "play-intro",
            listOf("intro"),
            99_990_000L,
            "A$99.99",
            "intro-token",
            renewalMicros = 249_990_000L,
            renewalFormatted = "A$249.99",
        )
        val quote = OfferQuotes.subscriptionQuote(Products.YEARLY, listOf(base, intro))
        assertEquals("A$99.99", quote?.formattedPrice)
        assertEquals("intro-token", quote?.offerToken)
        assertEquals("A$249.99", quote?.renewalFormatted)
    }

    @Test
    fun monthlyUsesTheReturnedOfferWhenPlayOmitsABlankBaseOfferId() {
        val monthly = offer("monthly", "monthly-base", emptyList(), 19_990_000L, "A$19.99", "m")
        val quote = OfferQuotes.subscriptionQuote(Products.MONTHLY, listOf(monthly))
        assertEquals("A$19.99", quote?.formattedPrice)
        assertEquals("m", quote?.offerToken)
    }

    @Test
    fun yearlyUsesTheBasePhaseWhenPlayReturnsNoIntroOffer() {
        val base = offer("yearly", null, emptyList(), 249_990_000L, "A$249.99", "base")
        val quote = OfferQuotes.subscriptionQuote(Products.YEARLY, listOf(base))
        assertEquals("A$249.99", quote?.formattedPrice)
        assertEquals("base", quote?.offerToken)
        assertNull(quote?.renewalFormatted)
    }

    @Test
    fun screenTwoIsSkippedWhenYearly70IsMissing() {
        val base = offer("yearly", null, emptyList(), 249_990_000L, "A$249.99", "base")
        val catalog = mapOf(
            Products.YEARLY to OfferQuotes.subscriptionQuote(Products.YEARLY, listOf(base))!!,
            Products.LIFETIME to lifetime,
        )
        assertNull(OfferQuotes.screenTwoQuote(catalog))
        assertEquals(
            OfferQuotes.ScreenTwoGate.Skip,
            OfferQuotes.screenTwoGate(com.ahmed.rotrun.logic.CatalogStatus.Ready, catalog),
        )
        assertEquals(
            OfferQuotes.ScreenTwoGate.Skip,
            OfferQuotes.screenTwoGate(com.ahmed.rotrun.logic.CatalogStatus.Unavailable, catalog),
        )
        assertEquals(
            OfferQuotes.ScreenTwoGate.Wait,
            OfferQuotes.screenTwoGate(com.ahmed.rotrun.logic.CatalogStatus.Loading, emptyMap()),
        )
    }

    @Test
    fun screenTwoShowsWhenFirstYear70IsReturned() {
        val seventy = OfferQuotes.subscriptionQuote(
            Products.YEARLY70,
            listOf(
                offer("yearly", null, emptyList(), 249_990_000L, "A$249.99", "base"),
                offer(
                    "yearly",
                    "first-year-70",
                    listOf("intro"),
                    69_990_000L,
                    "A$69.99",
                    "y70",
                    renewalMicros = 249_990_000L,
                    renewalFormatted = "A$249.99",
                ),
            ),
        )!!
        val catalog = mapOf(Products.YEARLY70 to seventy)
        assertEquals("A$69.99", OfferQuotes.screenTwoQuote(catalog)?.formattedPrice)
        assertEquals(
            OfferQuotes.ScreenTwoGate.Show,
            OfferQuotes.screenTwoGate(com.ahmed.rotrun.logic.CatalogStatus.Ready, catalog),
        )
    }

    private fun offer(
        basePlanId: String,
        offerId: String?,
        tags: List<String>,
        priceMicros: Long,
        formattedPrice: String,
        token: String,
        renewalMicros: Long? = null,
        renewalFormatted: String? = null,
    ): OfferQuotes.Offer {
        val phases = mutableListOf(OfferQuotes.Phase(priceMicros, formattedPrice))
        if (renewalMicros != null && renewalFormatted != null) {
            phases += OfferQuotes.Phase(renewalMicros, renewalFormatted)
        }
        return OfferQuotes.Offer(basePlanId, offerId, tags, phases, token)
    }
}
