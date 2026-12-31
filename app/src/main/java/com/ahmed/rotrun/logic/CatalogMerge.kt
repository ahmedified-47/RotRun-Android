package com.ahmed.rotrun.logic

/**
 * Keep already loaded Play prices when a later catalog lookup fails.
 * A successful lookup replaces only the product types that returned.
 */
object CatalogMerge {
    data class Outcome(
        val plans: Map<String, PlanQuote>,
        val status: CatalogStatus,
        val keptPrevious: Boolean,
    )

    fun afterQuery(
        previous: Map<String, PlanQuote>,
        incoming: Map<String, PlanQuote>,
        subscriptionsOk: Boolean,
        lifetimeOk: Boolean,
    ): Outcome {
        if (!subscriptionsOk && !lifetimeOk) {
            return if (previous.isNotEmpty()) {
                Outcome(previous, CatalogStatus.Ready, keptPrevious = true)
            } else {
                Outcome(emptyMap(), CatalogStatus.Unavailable, keptPrevious = false)
            }
        }
        val next = previous.toMutableMap()
        if (subscriptionsOk) {
            next.remove(Products.MONTHLY)
            next.remove(Products.YEARLY)
            next.remove(Products.YEARLY70)
            incoming[Products.MONTHLY]?.let { next[Products.MONTHLY] = it }
            incoming[Products.YEARLY]?.let { next[Products.YEARLY] = it }
            incoming[Products.YEARLY70]?.let { next[Products.YEARLY70] = it }
        }
        if (lifetimeOk) {
            next.remove(Products.LIFETIME)
            incoming[Products.LIFETIME]?.let { next[Products.LIFETIME] = it }
        }
        return if (next.isEmpty()) {
            Outcome(emptyMap(), CatalogStatus.Unavailable, keptPrevious = false)
        } else {
            Outcome(next, CatalogStatus.Ready, keptPrevious = false)
        }
    }
}
