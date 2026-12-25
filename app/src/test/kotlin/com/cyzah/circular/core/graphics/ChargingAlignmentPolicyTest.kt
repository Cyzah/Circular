package com.cyzah.circular.core.graphics

import org.junit.Assert
import org.junit.Test

class ChargingAlignmentPolicyTest {
    @Test
    fun closedChargingOffsetIsCapturedAndHeldDuringExpansion() {
        val policy = ChargingAlignmentPolicy()

        Assert.assertEquals(29, policy.resolve(29, true, true))
        Assert.assertEquals(29, policy.resolve(0, true, false))
        Assert.assertEquals(29, policy.resolve(100, true, false))
        Assert.assertEquals(29, policy.resolve(0, true, true))
    }

    @Test
    fun openPanelTransientsAreNotCapturedAsChargingOffset() {
        val policy = ChargingAlignmentPolicy()

        Assert.assertNull(policy.resolve(1, true, false))
        Assert.assertNull(policy.resolve(100, true, false))
        Assert.assertEquals(29, policy.resolve(29, true, true))
    }

    @Test
    fun closedChargingAlignmentIsHeldDuringDualRowPanelMotion() {
        val policy = ChargingAlignmentPolicy()

        Assert.assertEquals(29, policy.resolve(29, true, true))
        Assert.assertEquals(29, policy.resolve(100, true, false))
    }

    @Test
    fun dischargingRestoresRawAlignmentAndClearsCapture() {
        val policy = ChargingAlignmentPolicy()

        Assert.assertEquals(29, policy.resolve(29, true, true))
        Assert.assertEquals(17, policy.resolve(17, false, true))
        Assert.assertNull(policy.resolve(0, true, true))
        Assert.assertEquals(29, policy.resolve(29, true, true))
    }

    @Test
    fun closedChargingFramesRefreshNonzeroOffsetAndOpenFramesHoldIt() {
        val policy = ChargingAlignmentPolicy()

        Assert.assertEquals(29, policy.resolve(29, true, true))
        Assert.assertEquals(29, policy.resolve(100, true, false))
        Assert.assertEquals(29, policy.resolve(0, true, true))
        Assert.assertEquals(-23, policy.resolve(-23, true, true))
        Assert.assertEquals(-23, policy.resolve(100, true, false))
    }

    @Test
    fun closedGeometryChangeDropsOldCaptureUntilFreshNonzeroSample() {
        val policy = ChargingAlignmentPolicy()
        val sourceHost = Any()
        val panelHost = Any()
        val controller = Any()
        val originalGeometry = ChargingAlignmentPolicy.GeometryKey(
            controller, sourceHost, panelHost, 100, 129, 300, 0, 0, 0, 0
        )
        val changedGeometry = ChargingAlignmentPolicy.GeometryKey(
            controller, sourceHost, panelHost, 100, 100, 300, 0, 0, 0, 0
        )

        Assert.assertEquals(29, policy.resolve(29, true, true, originalGeometry))
        Assert.assertEquals(29, policy.resolve(100, true, false, changedGeometry))
        Assert.assertNull(policy.resolve(0, true, true, changedGeometry))
        Assert.assertEquals(-23, policy.resolve(-23, true, true, changedGeometry))
        Assert.assertEquals(-23, policy.resolve(100, true, false, changedGeometry))
    }
}
