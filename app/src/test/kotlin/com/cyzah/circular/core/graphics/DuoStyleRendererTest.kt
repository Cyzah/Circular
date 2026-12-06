package com.cyzah.circular.core.graphics

import com.cyzah.circular.core.graphics.geometry.DuoLayout
import org.junit.Assert
import org.junit.Test

class DuoStyleRendererTest {
    @Test
    fun singleDuoStartsWithTheExistingFourBarsCenteredInsideTheRing() {
        val expectedX = floatArrayOf(43.69f, 54.56f, 65.43f, 76.31f)
        val expectedTop = floatArrayOf(56.25f, 53.25f, 49.25f, 45.75f)
        Assert.assertEquals(6.5f, DuoLayout.singleSignalWidth(1.2f), 0.001f)
        Assert.assertEquals(64.25f, DuoLayout.singleSignalBottom(0f, 1.2f), 0.001f)
        for (bar in 0..3) {
            Assert.assertEquals(expectedX[bar], DuoLayout.singleSignalX(bar, 1.2f), 0.001f)
            Assert.assertEquals(expectedTop[bar], DuoLayout.singleSignalTop(bar, 0f, 1.2f), 0.001f)
        }
    }

    @Test
    fun singleDuoVerticallyCompressesBarsIntoFourSeparateBottomDots() {
        for (weight in floatArrayOf(.96f, 1.2f, 2.16f)) {
            val radius = DuoLayout.singleSignalWidth(weight) / 2f
            for (bar in 0..3) {
                Assert.assertEquals(108f, DuoLayout.singleSignalTop(bar, 1f, weight), 0.001f)
                Assert.assertEquals(108f, DuoLayout.singleSignalBottom(1f, weight), 0.001f)
                val halfwayLength = DuoLayout.singleSignalBottom(.5f, weight) -
                        DuoLayout.singleSignalTop(bar, .5f, weight)
                val originalLength = DuoLayout.singleSignalBottom(0f, weight) -
                        DuoLayout.singleSignalTop(bar, 0f, weight)
                Assert.assertEquals(originalLength / 2f, halfwayLength, 0.001f)
                if (bar > 0) Assert.assertTrue(
                    DuoLayout.singleSignalX(bar, weight) - DuoLayout.singleSignalX(bar - 1, weight) > 2f * radius
                )
            }
        }
    }

    @Test
    fun singleDuoClampsInterruptedTransitionProgress() {
        for (progress in floatArrayOf(-1f, Float.NaN, Float.NEGATIVE_INFINITY)) {
            Assert.assertEquals(45.75f, DuoLayout.singleSignalTop(3, progress, 1.2f), 0.001f)
            Assert.assertEquals(64.25f, DuoLayout.singleSignalBottom(progress, 1.2f), 0.001f)
        }
        Assert.assertEquals(108f, DuoLayout.singleSignalTop(3, 2f, 1.2f), 0.001f)
        Assert.assertEquals(108f, DuoLayout.singleSignalBottom(2f, 1.2f), 0.001f)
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
