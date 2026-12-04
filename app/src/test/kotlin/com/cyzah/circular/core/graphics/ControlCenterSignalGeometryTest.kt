package com.cyzah.circular.core.graphics

import org.junit.Assert
import org.junit.Test

class ControlCenterSignalGeometryTest {
    @Test
    fun roundCapsKeepTheFourBarsInsideTheArtworkViewBox() {
        val expectedCenters = floatArrayOf(5.25f, 23.28f, 41.32f, 59.35f)
        val expectedLineTops = floatArrayOf(28.27f, 21.53f, 13.53f, 5.25f)
        val strokeHalf = 10.5f / 2.0f

        Assert.assertEquals(64.6f, ControlCenterSignalGeometry.WIDTH, EPSILON)
        Assert.assertEquals(42.03f, ControlCenterSignalGeometry.HEIGHT, EPSILON)
        Assert.assertEquals(10.5f, ControlCenterSignalGeometry.STROKE_WIDTH, EPSILON)
        for (index in expectedCenters.indices) {
            val visibleTop = expectedLineTops[index] - strokeHalf
            Assert.assertEquals(expectedCenters[index], ControlCenterSignalGeometry.barCenterX(index), EPSILON)
            Assert.assertEquals(visibleTop, ControlCenterSignalGeometry.barTop(index), EPSILON)
            Assert.assertEquals(
                42.03f - visibleTop,
                ControlCenterSignalGeometry.barHeight(index),
                EPSILON
            )
        }
    }

    @Test
    fun barsUnderTheNoServiceCrossAreOmittedLikeTheCircularSingleCardPainter() {
        val expectedVisible = booleanArrayOf(true, false, false, true)
        for (index in expectedVisible.indices) {
            Assert.assertEquals(
                expectedVisible[index],
                ControlCenterSignalGeometry.shouldDrawBar(index, crossVisible = true, crossWeight = 1.0f)
            )
        }
        for (index in expectedVisible.indices) {
            Assert.assertTrue(
                ControlCenterSignalGeometry.shouldDrawBar(index, crossVisible = false, crossWeight = 1.0f)
            )
        }
    }

    companion object {
        private const val EPSILON = 0.0001f
    }
}
