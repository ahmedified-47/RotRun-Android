package com.ahmed.rotrun

import com.ahmed.rotrun.logic.AccountEntitlements
import com.ahmed.rotrun.logic.Products
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class AccountEntitlementsTest {
    private val now = 1_800_000_000_000L
    private val later = now + 86_400_000L
    private val earlier = now - 86_400_000L

    @Test
    fun iosYearlyRowUnlocksProWithoutAPlayPurchase() {
        val grant = AccountEntitlements.activeGrant(
            listOf(AccountEntitlements.Row(Products.YEARLY, later, "ios")),
            now,
        )
        assertNotNull(grant)
        assertEquals(Products.YEARLY, grant?.productId)
        assertFalse(grant!!.lifetime)
        assertEquals(later, grant.premiumUntil)
        val merged = AccountEntitlements.merge(
            playActive = false,
            playProductId = null,
            playLifetime = false,
            server = grant,
            now = now,
            playFallbackUntil = now + 1,
        )
        assertEquals(Products.YEARLY, merged?.productId)
        assertFalse(
            AccountEntitlements.shouldClear(
                playSettled = true,
                playActive = false,
                signedIn = true,
                serverSettled = true,
                serverFetchOk = true,
                merged = merged,
            ),
        )
    }

    @Test
    fun lifetimeRowWithNoExpiryUnlocksProOnAnyPlatform() {
        val grant = AccountEntitlements.activeGrant(
            listOf(AccountEntitlements.Row(Products.LIFETIME, null, "ios")),
            now,
        )
        assertEquals(Products.LIFETIME, grant?.productId)
        assertTrue(grant!!.lifetime)
    }

    @Test
    fun expiredSubscriptionAndRefundedLifetimeDoNotUnlockPro() {
        assertNull(
            AccountEntitlements.activeGrant(
                listOf(AccountEntitlements.Row(Products.YEARLY, earlier, "ios")),
                now,
            ),
        )
        assertNull(
            AccountEntitlements.activeGrant(
                listOf(AccountEntitlements.Row(Products.LIFETIME, earlier, "android")),
                now,
            ),
        )
        assertFalse(AccountEntitlements.isActive(AccountEntitlements.Row(Products.MONTHLY, now, "ios"), now))
    }

    @Test
    fun emptyPlayQueryDoesNotClearAnActiveServerGrant() {
        val server = AccountEntitlements.Grant(Products.YEARLY, false, later)
        val merged = AccountEntitlements.merge(false, null, false, server, now, now + 1)
        assertEquals(server, merged)
        assertFalse(
            AccountEntitlements.shouldClear(true, false, true, true, true, merged),
        )
    }

    @Test
    fun playPurchaseStillUnlocksWhenTheServerHasNoRow() {
        val merged = AccountEntitlements.merge(
            playActive = true,
            playProductId = Products.MONTHLY,
            playLifetime = false,
            server = null,
            now = now,
            playFallbackUntil = later,
        )
        assertEquals(Products.MONTHLY, merged?.productId)
        assertEquals(later, merged?.premiumUntil)
    }

    @Test
    fun signedInUserWithNoPlayPurchaseAndNoActiveRowIsCleared() {
        assertTrue(
            AccountEntitlements.shouldClear(
                playSettled = true,
                playActive = false,
                signedIn = true,
                serverSettled = true,
                serverFetchOk = true,
                merged = null,
            ),
        )
        assertFalse(
            AccountEntitlements.shouldClear(
                playSettled = true,
                playActive = false,
                signedIn = true,
                serverSettled = true,
                serverFetchOk = false,
                merged = null,
            ),
        )
    }

    @Test
    fun parsesSupabaseExpiryAndIgnoresUnknownProducts() {
        val millis = AccountEntitlements.parseExpiresAt("2026-12-29T00:00:00+00:00")
        assertNotNull(millis)
        assertNull(
            AccountEntitlements.activeGrant(
                listOf(AccountEntitlements.Row("other.product", later, "ios")),
                now,
            ),
        )
    }
}
