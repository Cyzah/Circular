package com.cyzah.circular.core.network

import org.junit.Assert
import org.junit.Test

class IconStateTest {
    @Test
    fun replacementReadinessAcceptsSingleSimAndItsSingleRowBars() {
        val state = IconState()
        state.simPresent = true
        state.mobileKnown = true
        state.inService = true
        state.mobileLevel = 3

        Assert.assertFalse(state.dualSim())
        Assert.assertTrue(state.stackedReady())
        Assert.assertEquals(3, state.singleBars())
    }

    @Test
    fun dataOnlyDualKeepsPhysicalDualForControlCenterButDrawsSingleIcon() {
        val state = IconState()
        state.simPresent = true
        state.secondarySimPresent = true
        state.mobileKnown = true
        state.secondaryKnown = true
        state.inService = true
        state.secondaryInService = true
        state.mobileLevel = 3
        state.secondaryLevel = 4

        Assert.assertTrue(state.dualSim())
        Assert.assertTrue(state.iconDualSim())
        state.dataOnlyDual = true
        Assert.assertTrue(state.dualSim())
        Assert.assertFalse(state.iconDualSim())
        Assert.assertEquals(3, state.singleBars())
        Assert.assertTrue(state.stackedReady())

        state.secondaryInService = false
        Assert.assertTrue("Data-only display only requires the default data card", state.stackedReady())

        val copy = IconState()
        Assert.assertTrue(copy.copyFrom(state))
        Assert.assertTrue(copy.dataOnlyDual)
        Assert.assertFalse(copy.iconDualSim())
    }

    @Test
    fun singleCardCrossIsShownForNoServiceOrAirplaneMode() {
        val state = IconState()
        state.simPresent = true
        state.mobileKnown = true
        state.inService = false

        Assert.assertTrue(state.showMobileCross())

        state.inService = true
        state.airplane = true
        Assert.assertTrue(state.showMobileCross())

        state.airplane = false
        Assert.assertFalse(state.showMobileCross())

        state.simPresent = false
        Assert.assertFalse(state.showMobileCross())
    }

    @Test
    fun copyFromSnapshotsEverySignalTopologyField() {
        val source = IconState()
        source.airplane = true
        source.charging = true
        source.inService = true
        source.mobileKnown = true
        source.nativeMobile = true
        source.performanceMode = true
        source.powerSave = true
        source.simPresent = true
        source.wifiConnected = true
        source.wifiEnabled = true
        source.wifiKnown = true
        source.dataEnabled = false
        source.secondaryKnown = true
        source.secondarySimPresent = true
        source.secondaryInService = true
        source.secondaryLevel = 3
        source.secondaryRawLevel = 4
        source.secondarySubId = 22
        source.mobileSlot = 1
        source.secondarySlot = 0
        source.battery = 9
        source.wifiLevel = 2
        source.mobileLevel = 3
        source.subId = 11
        source.rawMobileLevel = 4
        source.mobileTechnology = "5G"
        val copy = IconState()

        Assert.assertTrue(copy.copyFrom(source))
        source.airplane = false
        source.secondarySimPresent = false
        source.battery = 10
        source.mobileTechnology = "5G+"

        Assert.assertTrue(copy.airplane)
        Assert.assertTrue(copy.secondarySimPresent)
        Assert.assertTrue(copy.dualSim())
        Assert.assertEquals(9, copy.battery.toLong())
        Assert.assertEquals("5G", copy.mobileTechnology)
        Assert.assertFalse(copy.dataEnabled)
        Assert.assertTrue(copy.copyFrom(copy))
    }

    @Test
    fun nativeSubscriptionProjectionProducesTwoIndependentSingleCardStates() {
        val source = IconState()
        source.airplane = false
        source.mobileSlot = 1
        source.subId = 11
        source.mobileKnown = true
        source.simPresent = true
        source.inService = true
        source.mobileLevel = 2
        source.rawMobileLevel = 3
        source.secondarySubId = 22
        source.secondaryKnown = true
        source.secondarySimPresent = true
        source.secondaryInService = true
        source.secondaryLevel = 4
        source.secondaryRawLevel = 5
        val first = IconState()
        val second = IconState()

        Assert.assertTrue(SingleSubscriptionSignalState.project(source, 11, first))
        Assert.assertTrue(SingleSubscriptionSignalState.project(source, 22, second))

        Assert.assertFalse(first.dualSim())
        Assert.assertEquals(2, first.mobileLevel)
        Assert.assertEquals(3, first.rawMobileLevel)
        Assert.assertEquals(11, first.subId)
        Assert.assertFalse(second.dualSim())
        Assert.assertEquals(4, second.mobileLevel)
        Assert.assertEquals(5, second.rawMobileLevel)
        Assert.assertEquals(22, second.subId)
        Assert.assertEquals(2, source.mobileLevel)
        Assert.assertEquals(4, source.secondaryLevel)
        Assert.assertFalse(SingleSubscriptionSignalState.project(source, 33, IconState()))
    }
}
