package com.cyzah.circular.core.network

/** Projects one native subscription into the module's existing single-card glyph. */
object SingleSubscriptionSignalState {
    @JvmStatic
    fun project(source: IconState, subscriptionId: Int, out: IconState): Boolean {
        if (subscriptionId < 0) return false
        val primary = subscriptionId == source.subId
        val secondary = subscriptionId == source.secondarySubId
        if (!primary && !secondary) return false

        out.copyFrom(source)
        out.simPresent = if (primary) source.simPresent else source.secondarySimPresent
        out.mobileKnown = if (primary) source.mobileKnown else source.secondaryKnown
        out.inService = if (primary) source.inService else source.secondaryInService
        out.mobileLevel = if (primary) source.mobileLevel else source.secondaryLevel
        out.rawMobileLevel = if (primary) source.rawMobileLevel else source.secondaryRawLevel
        out.subId = subscriptionId
        out.secondarySimPresent = false
        out.secondaryKnown = false
        out.secondaryInService = false
        out.secondaryLevel = -1
        out.secondaryRawLevel = -1
        out.secondarySubId = -1
        out.secondarySlot = -1
        out.mobileSlot = 0
        return true
    }
}
