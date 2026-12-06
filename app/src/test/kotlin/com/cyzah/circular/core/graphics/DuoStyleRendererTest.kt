package com.cyzah.circular.core.graphics

import com.cyzah.circular.core.graphics.geometry.DuoLayout
import org.junit.Assert
import org.junit.Test

class DuoStyleRendererTest {
    @Test
    fun singleDuoStartsWithTheExistingFourBarsCenteredInsideTheRing() {
        val expectedX = floatArrayOf(43.69f, 54.56f, 65.43f, 76.31f)
        val expectedTop = floatArrayOf(56.25f, 53.25f, 49.25f, 45.75f)
        for (dotWeight in floatArrayOf(.96f, 1.2f, 2.16f)) {
            Assert.assertEquals(6.5f, DuoLayout.singleSignalWidth(0f, 1.2f, dotWeight), 0.001f)
            for (bar in 0..3) {
                Assert.assertEquals(expectedX[bar], DuoLayout.singleSignalX(bar, 0f, 1.2f, dotWeight), 0.001f)
                Assert.assertEquals(expectedTop[bar], DuoLayout.singleSignalTop(bar, 0f, 1.2f, dotWeight), 0.001f)
                Assert.assertEquals(64.25f, DuoLayout.singleSignalBottom(bar, 0f, 1.2f, dotWeight), 0.001f)
            }
        }
        Assert.assertEquals(5.2f, DuoLayout.singleSignalWidth(0f, .96f, 2.16f), 0.001f)
        Assert.assertEquals(11.7f, DuoLayout.singleSignalWidth(0f, 2.16f, .96f), 0.001f)
    }

    @Test
    fun singleDuoEndsOnTheMinimalRingCircleRegardlessOfBarWeight() {
        val expectedX = floatArrayOf(33.28373f, 50.66003f, 69.33997f, 86.71627f)
        val expectedY = floatArrayOf(100.26394f, 107.11990f, 107.11990f, 100.26394f)
        for (barWeight in floatArrayOf(.96f, 1.2f, 2.16f)) {
            Assert.assertEquals(11.76f, DuoLayout.singleSignalWidth(1f, barWeight, 1.2f), 0.001f)
            for (dot in 0..3) {
                Assert.assertEquals(expectedX[dot], DuoLayout.singleSignalX(dot, 1f, barWeight, 1.2f), 0.001f)
                Assert.assertEquals(expectedY[dot], DuoLayout.singleSignalTop(dot, 1f, barWeight, 1.2f), 0.001f)
                Assert.assertEquals(expectedY[dot], DuoLayout.singleSignalBottom(dot, 1f, barWeight, 1.2f), 0.001f)
            }
        }
    }

    @Test
    fun independentBottomDotWeightsKeepFourDistinctSymmetricCirclePoints() {
        for ((dotWeight, diameter) in arrayOf(.96f to 9.408f, 1.2f to 11.76f, 2.16f to 21.168f)) {
            for (barWeight in floatArrayOf(.96f, 2.16f)) {
                Assert.assertEquals(diameter, DuoLayout.singleSignalWidth(1f, barWeight, dotWeight), 0.001f)
                var previousX = 0f
                var previousY = 0f
                for (dot in 0..3) {
                    val x = DuoLayout.singleSignalX(dot, 1f, barWeight, dotWeight)
                    val y = DuoLayout.singleSignalTop(dot, 1f, barWeight, dotWeight)
                    Assert.assertEquals(y, DuoLayout.singleSignalBottom(dot, 1f, barWeight, dotWeight), 0.001f)
                    Assert.assertEquals(50.0, Math.hypot((x - 60f).toDouble(), (y - 58f).toDouble()), 0.001)
                    Assert.assertEquals(120f - x, DuoLayout.singleSignalX(3 - dot, 1f, barWeight, dotWeight), 0.001f)
                    Assert.assertEquals(y, DuoLayout.singleSignalTop(3 - dot, 1f, barWeight, dotWeight), 0.001f)
                    if (dot > 0) {
                        Assert.assertTrue(x > previousX)
                        Assert.assertTrue(Math.hypot((x - previousX).toDouble(), (y - previousY).toDouble()) > diameter)
                    }
                    previousX = x
                    previousY = y
                }
            }
        }
    }

    @Test
    fun singleDuoMorphRemainsContinuousWhenProgressReverses() {
        val samples = arrayOf(
            floatArrayOf(0f, 6.5f, 76.31f, 45.75f, 64.25f),
            floatArrayOf(.25f, 7.815f, 78.91157f, 59.37849f, 73.25349f),
            floatArrayOf(.5f, 9.13f, 81.51313f, 73.00697f, 82.25697f),
            floatArrayOf(.75f, 10.445f, 84.11470f, 86.63546f, 91.26046f),
            floatArrayOf(1f, 11.76f, 86.71627f, 100.26394f, 100.26394f)
        )
        for (sample in samples + samples.reversed()) {
            val progress = sample[0]
            Assert.assertEquals(sample[1], DuoLayout.singleSignalWidth(progress, 1.2f, 1.2f), 0.001f)
            Assert.assertEquals(sample[2], DuoLayout.singleSignalX(3, progress, 1.2f, 1.2f), 0.001f)
            Assert.assertEquals(sample[3], DuoLayout.singleSignalTop(3, progress, 1.2f, 1.2f), 0.001f)
            Assert.assertEquals(sample[4], DuoLayout.singleSignalBottom(3, progress, 1.2f, 1.2f), 0.001f)
        }
    }

    @Test
    fun singleDuoClampsInterruptedTransitionProgress() {
        for (progress in floatArrayOf(-1f, Float.NaN, Float.NEGATIVE_INFINITY, Float.POSITIVE_INFINITY)) {
            Assert.assertEquals(6.5f, DuoLayout.singleSignalWidth(progress, 1.2f, 2.16f), 0.001f)
            Assert.assertEquals(76.31f, DuoLayout.singleSignalX(3, progress, 1.2f, 2.16f), 0.001f)
            Assert.assertEquals(45.75f, DuoLayout.singleSignalTop(3, progress, 1.2f, 2.16f), 0.001f)
            Assert.assertEquals(64.25f, DuoLayout.singleSignalBottom(3, progress, 1.2f, 2.16f), 0.001f)
        }
        Assert.assertEquals(11.76f, DuoLayout.singleSignalWidth(2f, .96f, 1.2f), 0.001f)
        Assert.assertEquals(86.71627f, DuoLayout.singleSignalX(3, 2f, .96f, 1.2f), 0.001f)
        Assert.assertEquals(100.26394f, DuoLayout.singleSignalTop(3, 2f, .96f, 1.2f), 0.001f)
        Assert.assertEquals(100.26394f, DuoLayout.singleSignalBottom(3, 2f, .96f, 1.2f), 0.001f)
    }

    @Test
    fun batteryMovesBelowOnlyWhenWifiAndDataAreUnavailable() {
        Assert.assertTrue(DuoStyleRenderer.Companion.batteryBelowWanted(false, false))
        Assert.assertFalse(DuoStyleRenderer.Companion.batteryBelowWanted(true, false))
        Assert.assertFalse(DuoStyleRenderer.Companion.batteryBelowWanted(false, true))
        Assert.assertFalse(DuoStyleRenderer.Companion.batteryBelowWanted(true, true))
    }

    @Test
    fun dataIsAvailableOnlyForKnownPresentConnectedNonAirplaneSim() {
        Assert.assertTrue(DuoStyleRenderer.Companion.dataAvailable(true, true, true, true, false))
        Assert.assertFalse(DuoStyleRenderer.Companion.dataAvailable(false, true, true, true, false))
        Assert.assertFalse(DuoStyleRenderer.Companion.dataAvailable(true, false, true, true, false))
        Assert.assertFalse(DuoStyleRenderer.Companion.dataAvailable(true, true, false, true, false))
        Assert.assertFalse(DuoStyleRenderer.Companion.dataAvailable(true, true, true, false, false))
        Assert.assertFalse(DuoStyleRenderer.Companion.dataAvailable(true, true, true, true, true))
    }

    @Test
    fun batteryBelowProgressMatchesFallbackAndWifiAnimation() {
        Assert.assertEquals(
            1.0f,
            DuoStyleRenderer.Companion.batteryBelowProgress(true, false, 0.0f),
            0.001f
        )
        Assert.assertEquals(
            0.0f,
            DuoStyleRenderer.Companion.batteryBelowProgress(false, true, 0.4f),
            0.001f
        )
        Assert.assertEquals(
            0.6f,
            DuoStyleRenderer.Companion.batteryBelowProgress(false, false, 0.4f),
            0.001f
        )
    }
}
