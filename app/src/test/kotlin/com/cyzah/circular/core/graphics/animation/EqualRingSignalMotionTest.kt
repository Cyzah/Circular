package com.cyzah.circular.core.graphics.animation

import com.cyzah.circular.core.graphics.geometry.EqualRingGeometry
import org.junit.Assert
import org.junit.Test

class EqualRingSignalMotionTest {
    @Test
    fun collapsedEndpointKeepsFullArcsAndExpandedEndpointMatchesStaticBars() {
        Assert.assertEquals(1f, EqualRingSignalMotion.arcExtent(0f), EPSILON)
        Assert.assertEquals(76f, EqualRingSignalMotion.arcSweepDegrees(38f, 0f), EPSILON)
        Assert.assertEquals(0f, EqualRingSignalMotion.travel(0f), EPSILON)
        Assert.assertEquals(0f, EqualRingSignalMotion.grow(0f), EPSILON)

        Assert.assertEquals(0f, EqualRingSignalMotion.arcExtent(1f), EPSILON)
        Assert.assertEquals(0f, EqualRingSignalMotion.arcSweepDegrees(15f, 1f), EPSILON)
        Assert.assertEquals(1f, EqualRingSignalMotion.travel(1f), EPSILON)
        Assert.assertEquals(1f, EqualRingSignalMotion.grow(1f), EPSILON)
        Assert.assertEquals(13f, EqualRingSignalMotion.barWidth(5.8f, 13f, 1f), EPSILON)
        Assert.assertEquals(8f, EqualRingSignalMotion.barHeight(5.8f, 8f, 1f), EPSILON)
        Assert.assertEquals(42f, EqualRingSignalMotion.coordinate(10f, 42f, 1f), EPSILON)
        Assert.assertEquals(0.25f, EqualRingSignalMotion.alpha(0.17f, 0.25f, 1f), EPSILON)
    }

    @Test
    fun arcsShrinkBeforeSeedsTravelAndGrowIntoBars() {
        // Arc shrinkage finishes early, travel starts while arcs are almost closed,
        // and bars only grow after seeds have started moving.
        Assert.assertTrue(EqualRingSignalMotion.arcExtent(0.2f) < EqualRingSignalMotion.arcExtent(0.1f))
        Assert.assertTrue(EqualRingSignalMotion.travel(0.1f) == 0f)
        Assert.assertTrue(EqualRingSignalMotion.travel(0.5f) > 0f && EqualRingSignalMotion.travel(0.5f) < 1f)
        Assert.assertTrue(EqualRingSignalMotion.grow(0.4f) == 0f)
        Assert.assertTrue(EqualRingSignalMotion.grow(0.7f) > 0f)
    }

    @Test
    fun collapseIsTheExactReverseOfExpansionBecauseEveryFrameIsAFunctionOfProgress() {
        val source = 12f
        val destination = 84f
        val forward = FloatArray(11)
        val reverse = FloatArray(11)
        for (i in 0..10) {
            forward[i] = EqualRingSignalMotion.coordinate(source, destination, i / 10f)
            reverse[10 - i] = EqualRingSignalMotion.coordinate(source, destination, 1f - i / 10f)
        }
        Assert.assertArrayEquals(forward, reverse, EPSILON)
        Assert.assertEquals(source, forward[0], EPSILON)
        Assert.assertEquals(destination, forward[10], EPSILON)
        for (i in 1..10) {
            Assert.assertTrue("progress stays monotonic", forward[i] >= forward[i - 1])
        }
    }

    @Test
    fun elementArcAnglesMapSingleDualAndDataOnlyRows() {
        Assert.assertEquals(135f, EqualRingSignalMotion.arcAngle(false, false, 0, 0, 0), EPSILON)
        Assert.assertEquals(45f, EqualRingSignalMotion.arcAngle(false, false, 0, 0, 3), EPSILON)

        Assert.assertEquals(112.5f, EqualRingSignalMotion.arcAngle(true, false, 0, 0, 0), EPSILON)
        Assert.assertEquals(247.5f, EqualRingSignalMotion.arcAngle(true, false, 0, 0, 3), EPSILON)
        Assert.assertEquals(67.5f, EqualRingSignalMotion.arcAngle(true, false, 0, 1, 0), EPSILON)
        Assert.assertEquals(292.5f, EqualRingSignalMotion.arcAngle(true, false, 0, 1, 3), EPSILON)

        // Data-only dual collapses into the single-card four segments on the data card's row.
        Assert.assertEquals(135f, EqualRingSignalMotion.arcAngle(true, true, 1, 1, 0), EPSILON)
        Assert.assertTrue(EqualRingSignalMotion.arcAngle(true, true, 1, 0, 0).isNaN())

        // Vertically arranged dual lays card one on top and card two on bottom.
        Assert.assertEquals(202.5f, EqualRingSignalMotion.arcAngle(true, false, 0, 0, 0, true), EPSILON)
        Assert.assertEquals(337.5f, EqualRingSignalMotion.arcAngle(true, false, 0, 0, 3, true), EPSILON)
        Assert.assertEquals(157.5f, EqualRingSignalMotion.arcAngle(true, false, 0, 1, 0, true), EPSILON)
        Assert.assertEquals(22.5f, EqualRingSignalMotion.arcAngle(true, false, 0, 1, 3, true), EPSILON)
        Assert.assertEquals(135f, EqualRingSignalMotion.arcAngle(true, true, 1, 1, 0, true), EPSILON)
        Assert.assertTrue(EqualRingSignalMotion.arcAngle(true, true, 1, 0, 0, true).isNaN())

        // Horizontal layout with the data card on the right swaps the two card sides.
        Assert.assertEquals(67.5f, EqualRingSignalMotion.arcAngle(true, false, 0, 0, 0, false, true), EPSILON)
        Assert.assertEquals(292.5f, EqualRingSignalMotion.arcAngle(true, false, 0, 0, 3, false, true), EPSILON)
        Assert.assertEquals(112.5f, EqualRingSignalMotion.arcAngle(true, false, 0, 1, 0, false, true), EPSILON)
        Assert.assertEquals(247.5f, EqualRingSignalMotion.arcAngle(true, false, 0, 1, 3, false, true), EPSILON)

        // Row 1 is the data card: it takes the selected side and the other physical row moves opposite.
        Assert.assertEquals(67.5f, EqualRingSignalMotion.arcAngle(true, false, 1, 0, 0, false, false), EPSILON)
        Assert.assertEquals(112.5f, EqualRingSignalMotion.arcAngle(true, false, 1, 1, 0, false, false), EPSILON)
        Assert.assertEquals(112.5f, EqualRingSignalMotion.arcAngle(true, false, 1, 0, 0, false, true), EPSILON)
        Assert.assertEquals(67.5f, EqualRingSignalMotion.arcAngle(true, false, 1, 1, 0, false, true), EPSILON)

        // Vertical layout with the data card at the bottom puts its row on the lower half.
        Assert.assertEquals(157.5f, EqualRingSignalMotion.arcAngle(true, false, 0, 0, 0, true, true), EPSILON)
        Assert.assertEquals(22.5f, EqualRingSignalMotion.arcAngle(true, false, 0, 0, 3, true, true), EPSILON)
        Assert.assertEquals(202.5f, EqualRingSignalMotion.arcAngle(true, false, 0, 1, 0, true, true), EPSILON)
        Assert.assertEquals(337.5f, EqualRingSignalMotion.arcAngle(true, false, 0, 1, 3, true, true), EPSILON)
        Assert.assertEquals(157.5f, EqualRingSignalMotion.arcAngle(true, false, 1, 0, 0, true, false), EPSILON)
        Assert.assertEquals(202.5f, EqualRingSignalMotion.arcAngle(true, false, 1, 1, 0, true, false), EPSILON)
    }

    @Test
    fun fourAndEightSegmentSweepsMatchTheDesignedGaps() {
        Assert.assertEquals(360f - 4f * 76f, 4f * 14f, EPSILON)
        Assert.assertEquals(360f - 8f * 30f, 8f * 15f, EPSILON)
        Assert.assertEquals(76f, EqualRingSignalMotion.arcSweepDegrees(EqualRingGeometry.SINGLE_HALF_SPAN, 0f), EPSILON)
        Assert.assertEquals(30f, EqualRingSignalMotion.arcSweepDegrees(EqualRingGeometry.DUAL_HALF_SPAN, 0f), EPSILON)
    }

    companion object {
        private const val EPSILON = 0.001f
    }
}
