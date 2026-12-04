package com.cyzah.circular.core.graphics

import org.junit.Assert
import org.junit.Test

class ChargingAlignmentPolicyTest {
    @Test
    fun closedChargingOffsetIsCapturedAndHeldDuringExpansion() {
        val policy = ChargingAlignmentPolicy()

        Assert.assertEquals(29, policy.resolve(29, true, false, true))
        Assert.assertEquals(29, policy.resolve(0, true, false, false))
        Assert.assertEquals(29, policy.resolve(100, true, false, false))
        Assert.assertEquals(29, policy.resolve(0, true, false, true))
    }

    @Test
    fun openPanelTransientsAreNotCapturedAsChargingOffset() {
        val policy = ChargingAlignmentPolicy()

        Assert.assertNull(policy.resolve(1, true, false, false))
        Assert.assertNull(policy.resolve(100, true, false, false))
        Assert.assertEquals(29, policy.resolve(29, true, false, true))
    }

    @Test
    fun dualRowModeKeepsChargingAlignmentDisabled() {
        val policy = ChargingAlignmentPolicy()

        Assert.assertEquals(0, policy.resolve(29, true, true, true))
        Assert.assertNull(policy.resolve(0, true, false, true))
    }

    @Test
    fun dischargingRestoresRawAlignmentAndClearsCapture() {
        val policy = ChargingAlignmentPolicy()

        Assert.assertEquals(29, policy.resolve(29, true, false, true))
        Assert.assertEquals(17, policy.resolve(17, false, false, true))
        Assert.assertNull(policy.resolve(0, true, false, true))
        Assert.assertEquals(29, policy.resolve(29, true, false, true))
    }

    @Test
    fun disablingDualRowWhileChargingLeavesNativeAlignmentUntilAStableCapture() {
        val policy = ChargingAlignmentPolicy()

        Assert.assertEquals(29, policy.resolve(29, true, false, true))
        Assert.assertEquals(0, policy.resolve(29, true, true, true))
        Assert.assertNull(policy.resolve(100, true, false, false))
        Assert.assertNull(policy.resolve(0, true, false, true))
        Assert.assertEquals(-23, policy.resolve(-23, true, false, true))
        Assert.assertEquals(-23, policy.resolve(100, true, false, false))
    }
}
