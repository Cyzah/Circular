package com.cyzah.circular.framework.device

import android.content.Context
import android.telephony.SubscriptionManager

object DualSimCapability {
    @JvmStatic fun available(context: Context): Boolean {
        try {
            val subscriptions = context.getSystemService(
                SubscriptionManager::class.java
            ) ?: return false
            val active = subscriptions.activeSubscriptionInfoList.orEmpty().map {
                ActiveSubscriptionTopology.Subscription(
                    it.subscriptionId,
                    SubscriptionManager.getSlotIndex(it.subscriptionId)
                )
            }
            return ActiveSubscriptionTopology.resolve(
                active,
                SubscriptionManager.getDefaultDataSubscriptionId()
            ).dualSim
        } catch (ignored: Throwable) {
            return true
        }
    }
}
