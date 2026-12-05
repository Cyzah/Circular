package com.cyzah.circular.framework.device

/** Shared active-subscription selection used by settings and the SystemUI network state. */
object ActiveSubscriptionTopology {
    data class Subscription(val id: Int, val slot: Int)

    data class Result(
        val primarySubscriptionId: Int,
        val secondarySubscriptionId: Int,
        val dualSim: Boolean
    )

    @JvmStatic
    fun resolve(active: List<Subscription>, defaultDataSubscriptionId: Int): Result {
        val primarySubscriptionId = resolvePrimary(active, defaultDataSubscriptionId)
        val primaryPresent = primarySubscriptionId >= 0 || active.isNotEmpty()
        val secondarySubscriptionId = resolveSecondary(active, primarySubscriptionId)
        return Result(
            primarySubscriptionId = primarySubscriptionId,
            secondarySubscriptionId = secondarySubscriptionId,
            dualSim = primaryPresent && secondarySubscriptionId >= 0
        )
    }

    @JvmStatic
    fun resolvePrimary(active: List<Subscription>, defaultDataSubscriptionId: Int): Int = when {
        active.any { it.id == defaultDataSubscriptionId } -> defaultDataSubscriptionId
        active.size == 1 -> active[0].id
        else -> -1
    }

    /** Mirrors the runtime's slot-different preference and same-slot fallback. */
    @JvmStatic
    fun resolveSecondary(active: List<Subscription>, primarySubscriptionId: Int): Int {
        val primarySlot = active.firstOrNull { it.id == primarySubscriptionId }?.slot ?: -1
        var fallback = -1
        for (subscription in active) {
            if (subscription.id == primarySubscriptionId) continue
            if (fallback < 0) fallback = subscription.id
            if (subscription.slot != primarySlot) return subscription.id
        }
        return fallback
    }
}
