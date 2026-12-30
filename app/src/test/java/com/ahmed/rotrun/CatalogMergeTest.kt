package com.ahmed.rotrun

import com.ahmed.rotrun.logic.CatalogMerge
import com.ahmed.rotrun.logic.CatalogStatus
import com.ahmed.rotrun.logic.OfferQuotes
import com.ahmed.rotrun.logic.PlanQuote
import com.ahmed.rotrun.logic.Products
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class CatalogMergeTest {
    private val monthly = PlanQuote(Products.MONTHLY, "A$19.99", 19_990_000L, null, null, "m")
    private val yearly = PlanQuote(Products.YEARLY, "A$99.99", 99_990_000L, "A$249.99", 249_990_000L, "y")
    private val yearly70 = OfferQuotes.lifetimeQuote("buy", "A$69.99", 69_990_000L, "y70")!!.copy(
        id = Products.YEARLY70,
        offerId = "first-year-70",
        basePlanId = "yearly",
    )
    private val lifetime = OfferQuotes.lifetimeQuote("buy", "A$299.99", 299_990_000L, "life")!!

    @Test
    fun failedLookupKeepsPricesThatAlreadyLoaded() {
        val previous = mapOf(
            Products.MONTHLY to monthly,
            Products.YEARLY to yearly,
            Products.LIFETIME to lifetime,
        )
        val outcome = CatalogMerge.afterQuery(previous, emptyMap(), subscriptionsOk = false, lifetimeOk = false)
        assertEquals(previous, outcome.plans)
        assertEquals(CatalogStatus.Ready, outcome.status)
        assertTrue(outcome.keptPrevious)
    }

    @Test
    fun firstFailedLookupLeavesTheCatalogUnavailable() {
        val outcome = CatalogMerge.afterQuery(emptyMap(), emptyMap(), subscriptionsOk = false, lifetimeOk = false)
        assertTrue(outcome.plans.isEmpty())
        assertEquals(CatalogStatus.Unavailable, outcome.status)
        assertFalse(outcome.keptPrevious)
    }

    @Test
    fun successfulLookupReplacesSubscriptionQuotesAndCanDropAnIneligibleYearly70() {
        val previous = mapOf(
            Products.MONTHLY to monthly,
            Products.YEARLY to yearly,
            Products.YEARLY70 to yearly70,
            Products.LIFETIME to lifetime,
        )
        val incoming = mapOf(
            Products.MONTHLY to monthly,
            Products.YEARLY to yearly,
        )
        val outcome = CatalogMerge.afterQuery(previous, incoming, subscriptionsOk = true, lifetimeOk = true)
        assertEquals("A$19.99", outcome.plans[Products.MONTHLY]?.formattedPrice)
        assertEquals("A$99.99", outcome.plans[Products.YEARLY]?.formattedPrice)
        assertNull(outcome.plans[Products.YEARLY70])
        assertNull(outcome.plans[Products.LIFETIME])
        assertEquals(CatalogStatus.Ready, outcome.status)
    }

    @Test
    fun lifetimeFailureKeepsThePreviousLifetimePrice() {
        val previous = mapOf(Products.LIFETIME to lifetime, Products.MONTHLY to monthly)
        val incoming = mapOf(Products.MONTHLY to monthly, Products.YEARLY to yearly)
        val outcome = CatalogMerge.afterQuery(previous, incoming, subscriptionsOk = true, lifetimeOk = false)
        assertEquals("A$299.99", outcome.plans[Products.LIFETIME]?.formattedPrice)
        assertEquals("A$99.99", outcome.plans[Products.YEARLY]?.formattedPrice)
        assertEquals(CatalogStatus.Ready, outcome.status)
    }
}
