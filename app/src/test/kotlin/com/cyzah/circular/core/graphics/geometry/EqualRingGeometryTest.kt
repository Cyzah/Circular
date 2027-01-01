package com.cyzah.circular.core.graphics.geometry

import com.cyzah.circular.domain.settings.DualStyle
import org.junit.Assert
import org.junit.Test

class EqualRingGeometryTest {
    @Test
    fun singleSignalRingUsesFourEqualSegmentsWithFourteenDegreeGaps() {
        val centers = EqualRingGeometry.segmentCenters(false, false)
        Assert.assertEquals(4, centers.size)
        Assert.assertArrayEquals(floatArrayOf(135f, 225f, 315f, 45f), centers, EPSILON)
        Assert.assertEquals(38f, EqualRingGeometry.halfSpan(false), EPSILON)
        val sweep = EqualRingGeometry.halfSpan(false) * 2f
        Assert.assertEquals(76f, sweep, EPSILON)
        Assert.assertEquals(14f, 90f - sweep, EPSILON)
    }

    @Test
    fun customGapChangesArcSweepAndClampsToSafeRange() {
        Assert.assertEquals(35f, EqualRingGeometry.halfSpan(false, 20f), EPSILON)
        Assert.assertEquals(70f, EqualRingGeometry.halfSpan(false, 20f) * 2f, EPSILON)
        Assert.assertEquals(20f, 90f - EqualRingGeometry.halfSpan(false, 20f) * 2f, EPSILON)
        Assert.assertEquals(10f, EqualRingGeometry.halfSpan(true, 25f), EPSILON)
        Assert.assertEquals(20f, EqualRingGeometry.halfSpan(true, 25f) * 2f, EPSILON)
        Assert.assertEquals(25f, 45f - EqualRingGeometry.halfSpan(true, 25f) * 2f, EPSILON)

        Assert.assertEquals(8, EqualRingGeometry.clampGapDegrees(0))
        Assert.assertEquals(30, EqualRingGeometry.clampGapDegrees(99))
        Assert.assertEquals(14, EqualRingGeometry.clampGapDegrees(14))
        Assert.assertEquals(8f, 90f - EqualRingGeometry.halfSpan(false, 0f) * 2f, EPSILON)
        Assert.assertEquals(30f, 90f - EqualRingGeometry.halfSpan(false, 100f) * 2f, EPSILON)
        Assert.assertEquals(8f, 45f - EqualRingGeometry.halfSpan(true, 0f) * 2f, EPSILON)
        Assert.assertEquals(30f, 45f - EqualRingGeometry.halfSpan(true, 100f) * 2f, EPSILON)
    }

    @Test
    fun dualSignalRingSplitsIntoEightEqualSegmentsWithFifteenDegreeGaps() {
        val primary = EqualRingGeometry.segmentCenters(true, false)
        val secondary = EqualRingGeometry.segmentCenters(true, true)
        Assert.assertArrayEquals(floatArrayOf(112.5f, 157.5f, 202.5f, 247.5f), primary, EPSILON)
        Assert.assertArrayEquals(floatArrayOf(67.5f, 22.5f, 337.5f, 292.5f), secondary, EPSILON)
        Assert.assertEquals(15f, EqualRingGeometry.halfSpan(true), EPSILON)
        val sweep = EqualRingGeometry.halfSpan(true) * 2f
        Assert.assertEquals(30f, sweep, EPSILON)
        Assert.assertEquals(15f, 45f - sweep, EPSILON)
    }

    @Test
    fun dualCardsFillFromBottomToTopOnTheirOwnHalves() {
        val primary = EqualRingGeometry.segmentCenters(true, false)
        val secondary = EqualRingGeometry.segmentCenters(true, true)
        for (i in 0..3) {
            val px = EqualRingGeometry.pointX(0f, EqualRingGeometry.SIGNAL_RADIUS, primary[i])
            val py = EqualRingGeometry.pointY(0f, EqualRingGeometry.SIGNAL_RADIUS, primary[i])
            val sx = EqualRingGeometry.pointX(0f, EqualRingGeometry.SIGNAL_RADIUS, secondary[i])
            val sy = EqualRingGeometry.pointY(0f, EqualRingGeometry.SIGNAL_RADIUS, secondary[i])
            Assert.assertTrue("primary card stays left", px < 0f)
            Assert.assertTrue("secondary card stays right", sx > 0f)
            if (i > 0) {
                val previousPrimaryY = EqualRingGeometry.pointY(0f, EqualRingGeometry.SIGNAL_RADIUS, primary[i - 1])
                val previousSecondaryY = EqualRingGeometry.pointY(0f, EqualRingGeometry.SIGNAL_RADIUS, secondary[i - 1])
                Assert.assertTrue("left half lights bottom to top", py < previousPrimaryY)
                Assert.assertTrue("right half lights bottom to top", sy < previousSecondaryY)
            }
        }
    }

    @Test
    fun verticalDualCardsFillLeftToRightOnTopAndBottomHalves() {
        val top = EqualRingGeometry.segmentCenters(true, false, true)
        val bottom = EqualRingGeometry.segmentCenters(true, true, true)
        Assert.assertArrayEquals(floatArrayOf(202.5f, 247.5f, 292.5f, 337.5f), top, EPSILON)
        Assert.assertArrayEquals(floatArrayOf(157.5f, 112.5f, 67.5f, 22.5f), bottom, EPSILON)
        for (i in 0..3) {
            val topX = EqualRingGeometry.pointX(0f, EqualRingGeometry.SIGNAL_RADIUS, top[i])
            val topY = EqualRingGeometry.pointY(0f, EqualRingGeometry.SIGNAL_RADIUS, top[i])
            val bottomX = EqualRingGeometry.pointX(0f, EqualRingGeometry.SIGNAL_RADIUS, bottom[i])
            val bottomY = EqualRingGeometry.pointY(0f, EqualRingGeometry.SIGNAL_RADIUS, bottom[i])
            Assert.assertTrue("top card stays above the ring centre", topY < 0f)
            Assert.assertTrue("bottom card stays below the ring centre", bottomY > 0f)
            if (i > 0) {
                val previousTopX = EqualRingGeometry.pointX(0f, EqualRingGeometry.SIGNAL_RADIUS, top[i - 1])
                val previousBottomX = EqualRingGeometry.pointX(0f, EqualRingGeometry.SIGNAL_RADIUS, bottom[i - 1])
                Assert.assertTrue("top card lights left to right", topX > previousTopX)
                Assert.assertTrue("bottom card lights left to right", bottomX > previousBottomX)
            }
        }
        val topBounds = EqualRingGeometry.arcBounds(true, false, 60f, 58f, 5.8f, true)
        val bottomBounds = EqualRingGeometry.arcBounds(true, true, 60f, 58f, 5.8f, true)
        Assert.assertTrue("top card occupies the upper half", topBounds[3] < 58f)
        Assert.assertTrue("bottom card occupies the lower half", bottomBounds[1] > 58f)
    }

    @Test
    fun dataCardRowMapsToTheChosenEndSideAndOtherCardTakesTheOppositeSide() {
        // Row 0 is the data card.
        Assert.assertFalse(EqualRingGeometry.endSideForRow(0, 0, false))
        Assert.assertTrue(EqualRingGeometry.endSideForRow(1, 0, false))
        Assert.assertTrue(EqualRingGeometry.endSideForRow(0, 0, true))
        Assert.assertFalse(EqualRingGeometry.endSideForRow(1, 0, true))
        // Row 1 is the data card.
        Assert.assertTrue(EqualRingGeometry.endSideForRow(0, 1, false))
        Assert.assertFalse(EqualRingGeometry.endSideForRow(1, 1, false))
        Assert.assertFalse(EqualRingGeometry.endSideForRow(0, 1, true))
        Assert.assertTrue(EqualRingGeometry.endSideForRow(1, 1, true))
    }

    @Test
    fun roundCapExtensionKeepsBatteryRingZeroInkOnBottomAxis() {
        val extension = EqualRingGeometry.roundCapExtensionDegrees(7.5f, 50f)
        Assert.assertEquals(4.30f, extension, 0.02f)
        Assert.assertTrue(EqualRingGeometry.roundCapExtensionDegrees(9f, 50f) > extension)
        Assert.assertEquals(0f, EqualRingGeometry.roundCapExtensionDegrees(0f, 50f), EPSILON)
        Assert.assertEquals(0f, EqualRingGeometry.roundCapExtensionDegrees(7.5f, 0f), EPSILON)
    }

    @Test
    fun equalRingFillStartOffsetAppliesToClosedRingOnly() {
        val extension = EqualRingGeometry.roundCapExtensionDegrees(7.5f, 50f)
        Assert.assertEquals(
            extension,
            EqualRingGeometry.fillStartOffsetDegrees(DualStyle.EQUAL_RING, true, 7.5f, 50f),
            EPSILON
        )
        Assert.assertEquals(
            0f,
            EqualRingGeometry.fillStartOffsetDegrees(DualStyle.EQUAL_RING, false, 7.5f, 50f),
            EPSILON
        )
        Assert.assertEquals(
            0f,
            EqualRingGeometry.fillStartOffsetDegrees(DualStyle.LAYERED, true, 7.5f, 50f),
            EPSILON
        )
        Assert.assertEquals(
            0f,
            EqualRingGeometry.fillStartOffsetDegrees(null, true, 7.5f, 50f),
            EPSILON
        )
        Assert.assertTrue(
            EqualRingGeometry.fillStartOffsetDegrees(DualStyle.EQUAL_RING, true, 9f, 50f) > extension
        )
    }

    @Test
    fun crossAnglesFollowSingleAndDualArrangement() {
        Assert.assertEquals(90f, EqualRingGeometry.crossAngle(false, false, false), EPSILON)
        Assert.assertEquals(90f, EqualRingGeometry.crossAngle(false, true, false), EPSILON)
        Assert.assertEquals(180f, EqualRingGeometry.crossAngle(true, false, false), EPSILON)
        Assert.assertEquals(0f, EqualRingGeometry.crossAngle(true, false, true), EPSILON)
        Assert.assertEquals(270f, EqualRingGeometry.crossAngle(true, true, false), EPSILON)
        Assert.assertEquals(90f, EqualRingGeometry.crossAngle(true, true, true), EPSILON)
    }

    @Test
    fun signalStrokeAndAlphaFollowConfiguredWeightAndSoftenSecondaryCard() {
        Assert.assertEquals(5.8f, EqualRingGeometry.signalStroke(1.2f), EPSILON)
        Assert.assertEquals(4.8333f, EqualRingGeometry.signalStroke(1.0f), 0.001f)
        Assert.assertEquals(0.72f, EqualRingGeometry.SECONDARY_LIT_ALPHA, EPSILON)
        Assert.assertEquals(0.17f, EqualRingGeometry.UNLIT_ALPHA, EPSILON)
        Assert.assertEquals(0, EqualRingGeometry.litCount(-1))
        Assert.assertEquals(3, EqualRingGeometry.litCount(3))
        Assert.assertEquals(4, EqualRingGeometry.litCount(9))
    }

    @Test
    fun arcBoundsStayInsideTheSignalRingForEachCard() {
        val single = EqualRingGeometry.arcBounds(false, false, 60f, 58f, 5.8f)
        Assert.assertTrue(single[0] < 25f && single[2] > 95f)
        Assert.assertTrue(single[1] < 20f && single[3] > 90f)

        val primary = EqualRingGeometry.arcBounds(true, false, 60f, 58f, 5.8f)
        val secondary = EqualRingGeometry.arcBounds(true, true, 60f, 58f, 5.8f)
        Assert.assertTrue("primary card occupies the left half", primary[2] < 62f)
        Assert.assertTrue("secondary card occupies the right half", secondary[0] > 58f)
        Assert.assertTrue(primary[0] < secondary[0])
    }

    @Test
    fun centreStackOffsetsAndReadoutLimitAreFixed() {
        Assert.assertEquals(60f, EqualRingGeometry.CENTER_X, EPSILON)
        Assert.assertEquals(58f, EqualRingGeometry.CENTER_Y, EPSILON)
        Assert.assertEquals(-18.5f, EqualRingGeometry.WIFI_EYEBROW_DY, EPSILON)
        Assert.assertEquals(-17f, EqualRingGeometry.TECH_EYEBROW_DY, EPSILON)
        Assert.assertEquals(9.5f, EqualRingGeometry.DIGITS_DY, EPSILON)
        Assert.assertEquals(54f, EqualRingGeometry.READOUT_MAX_WIDTH, EPSILON)
        Assert.assertEquals(39.5f, EqualRingGeometry.wifiEyebrowY(58f), EPSILON)
        Assert.assertEquals(41f, EqualRingGeometry.techEyebrowY(58f), EPSILON)
        Assert.assertEquals(67.5f, EqualRingGeometry.digitsY(58f), EPSILON)
    }

    @Test
    fun threeDigitReadoutShrinksToTheConfiguredLimitWhileTwoDigitsStayUnchanged() {
        val shrunk = EqualRingGeometry.fitReadoutWidth(37.8f, 54f) { size -> size * 1.8f }
        Assert.assertEquals(54f / 1.8f, shrunk, EPSILON)
        val unchanged = EqualRingGeometry.fitReadoutWidth(37.8f, 54f) { size -> size * 1.2f }
        Assert.assertEquals(37.8f, unchanged, EPSILON)
    }

    companion object {
        private const val EPSILON = 0.001f
    }
}
