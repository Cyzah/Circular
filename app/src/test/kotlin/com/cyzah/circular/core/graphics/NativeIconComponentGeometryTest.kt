package com.cyzah.circular.core.graphics

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class NativeIconComponentGeometryTest {
    @Test
    fun iconUnitKeepsRequestedSizeEvenWhenTheHostSlotIsShorter() {
        assertEquals(100f / 120f, NativeIconComponentGeometry.iconUnit(100f, 91, 150), 0.0001f)
        assertEquals(100f / 120f, NativeIconComponentGeometry.iconUnit(100f, 150, 91), 0.0001f)
        assertEquals(80f / 120f, NativeIconComponentGeometry.iconUnit(80f, 150, 150), 0.0001f)
        assertEquals(0f, NativeIconComponentGeometry.iconUnit(80f, 0, 150), 0f)
    }

    @Test
    fun signalEndpointUsesTheRealWideCapsuleFrameRatherThanTheFinalHostCentre() {
        val frame = NativeIconComponentGeometry.EndpointFrame()
        assertTrue(NativeIconComponentGeometry.endpointFrame(
            250, 100, .6f, true, 178f, 14f, .6f, .6f, frame
        ))

        assertTrue(frame.projected)
        assertEquals(178f, frame.originX, .0001f)
        assertEquals(14f, frame.originY, .0001f)
        assertEquals(190f, frame.originX + 20f * frame.unitX, .0001f)
    }

    @Test
    fun signalEndpointKeepsTheMeasuredRtlAndDriftOrigin() {
        val frame = NativeIconComponentGeometry.EndpointFrame()
        assertTrue(NativeIconComponentGeometry.endpointFrame(
            250, 100, .6f, true, 2.5f, 12.5f, .6f, .6f, frame
        ))

        assertTrue(frame.projected)
        assertEquals(2.5f, frame.originX, .0001f)
        assertEquals(12.5f, frame.originY, .0001f)
        assertEquals(14.5f, frame.originX + 20f * frame.unitX, .0001f)
    }

    @Test
    fun signalEndpointPreservesTheSameIndependentAxesAsTheProjectedRing() {
        val frame = NativeIconComponentGeometry.EndpointFrame()
        assertTrue(NativeIconComponentGeometry.endpointFrame(
            160, 48, .4f, true, 17.25f, -8.75f, .625f, .8f, frame
        ))

        assertEquals(29.75f, frame.originX + 20f * frame.unitX, .0001f)
        assertEquals(15.25f, frame.originY + 30f * frame.unitY, .0001f)
    }

    @Test
    fun absentStatusProjectionKeepsTheExistingLocalFallback() {
        val frame = NativeIconComponentGeometry.EndpointFrame()
        assertTrue(NativeIconComponentGeometry.endpointFrame(
            160, 48, .4f, false, Float.NaN, Float.NaN, 0f, 0f, frame
        ))

        assertFalse(frame.projected)
        assertEquals(56f, frame.originX, .0001f)
        assertEquals(0f, frame.originY, .0001f)
        assertEquals(.4f, frame.unitX, .0001f)
        assertEquals(.4f, frame.unitY, .0001f)
    }

    @Test
    fun projectedClosedFrameRemainsAvailableAfterTheFinalHostDisappears() {
        val frame = NativeIconComponentGeometry.EndpointFrame()
        assertTrue(NativeIconComponentGeometry.endpointFrame(
            0, 0, 0f, true, 17.25f, -8.75f, .625f, .8f, frame
        ))

        assertTrue(frame.projected)
        assertEquals(17.25f, frame.originX, .0001f)
        assertEquals(-8.75f, frame.originY, .0001f)
        assertEquals(.625f, frame.unitX, .0001f)
        assertEquals(.8f, frame.unitY, .0001f)
    }
}
