package com.cyzah.circular.framework.device

import org.junit.Assert
import org.junit.Test

class ActiveSubscriptionTopologyTest {
    @Test
    fun oneActiveSubscriptionMatchesRuntimeSingleSimDecision() {
        val topology = ActiveSubscriptionTopology.resolve(
            listOf(ActiveSubscriptionTopology.Subscription(41, 0)),
            defaultDataSubscriptionId = 41
        )

        Assert.assertEquals(41, topology.primarySubscriptionId)
        Assert.assertEquals(-1, topology.secondarySubscriptionId)
        Assert.assertFalse(topology.dualSim)
    }

    @Test
    fun twoActiveSubscriptionsMatchRuntimeDualSimDecision() {
        val topology = ActiveSubscriptionTopology.resolve(
            listOf(
                ActiveSubscriptionTopology.Subscription(41, 0),
                ActiveSubscriptionTopology.Subscription(52, 1)
            ),
            defaultDataSubscriptionId = 41
        )

        Assert.assertEquals(41, topology.primarySubscriptionId)
        Assert.assertEquals(52, topology.secondarySubscriptionId)
        Assert.assertTrue(topology.dualSim)
    }

    @Test
    fun unresolvedDefaultWithMultipleActiveSubscriptionsUsesRuntimeFallbackTopology() {
        val topology = ActiveSubscriptionTopology.resolve(
            listOf(
                ActiveSubscriptionTopology.Subscription(41, 0),
                ActiveSubscriptionTopology.Subscription(52, 1)
            ),
            defaultDataSubscriptionId = -1
        )

        Assert.assertEquals(-1, topology.primarySubscriptionId)
        Assert.assertEquals(41, topology.secondarySubscriptionId)
        Assert.assertTrue(topology.dualSim)
    }

    @Test
    fun oneActiveSubscriptionFallsBackAsPrimaryWhenDefaultIsUnavailable() {
        val topology = ActiveSubscriptionTopology.resolve(
            listOf(ActiveSubscriptionTopology.Subscription(41, 0)),
            defaultDataSubscriptionId = -1
        )

        Assert.assertEquals(41, topology.primarySubscriptionId)
        Assert.assertEquals(-1, topology.secondarySubscriptionId)
        Assert.assertFalse(topology.dualSim)
    }

    @Test
    fun secondarySelectionPrefersDifferentSlotOverEarlierSameSlotSubscription() {
        val secondary = ActiveSubscriptionTopology.resolveSecondary(
            listOf(
                ActiveSubscriptionTopology.Subscription(41, 0),
                ActiveSubscriptionTopology.Subscription(42, 0),
                ActiveSubscriptionTopology.Subscription(52, 1)
            ),
            primarySubscriptionId = 41
        )

        Assert.assertEquals(52, secondary)
    }
}
