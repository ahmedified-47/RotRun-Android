package com.ahmed.rotrun.logic

import java.security.MessageDigest
import java.time.Instant
import java.time.OffsetDateTime

/**
 * Pro from public.entitlements for the signed-in user.
 * Platform is ignored. Lifetime is an unexpired lifetime row.
 */
object AccountEntitlements {
    data class Row(
        val productId: String,
        val expiresAtMillis: Long?,
        val platform: String? = null,
    )

    data class Grant(
        val productId: String,
        val lifetime: Boolean,
        val premiumUntil: Long,
    )

    data class PlayPurchase(
        val productId: String,
        val purchaseToken: String,
        val kind: String,
    )

    private val products = setOf(
        Products.MONTHLY,
        Products.YEARLY,
        Products.YEARLY70,
        Products.LIFETIME,
    )

    fun parseExpiresAt(raw: String?): Long? {
        val text = raw?.trim().orEmpty()
        if (text.isEmpty() || text == "null") return null
        return runCatching { OffsetDateTime.parse(text).toInstant().toEpochMilli() }.getOrNull()
            ?: runCatching { Instant.parse(text).toEpochMilli() }.getOrNull()
    }

    fun isActive(row: Row, now: Long): Boolean {
        if (row.productId !in products) return false
        val expires = row.expiresAtMillis
        if (row.productId == Products.LIFETIME && expires == null) return true
        return expires != null && expires > now
    }

    fun activeGrant(rows: List<Row>, now: Long): Grant? {
        val active = rows.filter { isActive(it, now) }
        val lifetime = active.firstOrNull { it.productId == Products.LIFETIME }
        if (lifetime != null) {
            return Grant(Products.LIFETIME, true, Long.MAX_VALUE / 4)
        }
        val best = active.maxByOrNull { it.expiresAtMillis ?: 0L } ?: return null
        return Grant(best.productId, false, best.expiresAtMillis ?: 0L)
    }

    fun merge(
        playActive: Boolean,
        playProductId: String?,
        playLifetime: Boolean,
        server: Grant?,
        now: Long,
        playFallbackUntil: Long,
    ): Grant? {
        if (playActive && playLifetime) {
            return Grant(Products.LIFETIME, true, Long.MAX_VALUE / 4)
        }
        if (server?.lifetime == true) return server
        if (playActive && !playProductId.isNullOrBlank()) {
            val until = server?.takeIf { it.productId == playProductId && it.premiumUntil > now }?.premiumUntil
                ?: playFallbackUntil
            return Grant(playProductId, false, until)
        }
        return server?.takeIf { it.lifetime || it.premiumUntil > now }
    }

    fun shouldClear(
        playSettled: Boolean,
        playActive: Boolean,
        signedIn: Boolean,
        serverSettled: Boolean,
        serverFetchOk: Boolean,
        merged: Grant?,
    ): Boolean {
        if (merged != null || playActive || !playSettled) return false
        if (!signedIn) return true
        return serverSettled && serverFetchOk
    }

    fun obfuscatedAccountId(userId: String): String {
        val digest = MessageDigest.getInstance("SHA-256").digest(userId.toByteArray(Charsets.UTF_8))
        return digest.joinToString("") { "%02x".format(it.toInt() and 0xff) }
    }
}
