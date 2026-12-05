package com.cyzah.circular.core.graphics.geometry

import org.junit.Assert
import org.junit.Test

class CapsuleGeometryTest {
    @Test
    fun singleCardCapsuleClosesItsUpperSignalOpening() {
        Assert.assertEquals(0.0f, CapsuleGeometry.signalTopHalfOpening(false, 18.0f), 0.0f)
        Assert.assertEquals(18.0f, CapsuleGeometry.signalTopHalfOpening(true, 18.0f), 0.0f)
    }

    @Test
    fun contentWidthExcludesTheRemovedChargingBolt() {
        Assert.assertEquals(
            60.0f,
            CapsuleGeometry.contentWidth(
                10.0f,
                20.0f,
                30.0f
            ),
            0.001f
        )
        Assert.assertEquals(
            30.0f,
            CapsuleGeometry.contentWidth(
                10.0f,
                0.0f,
                30.0f
            ),
            0.001f
        )
    }

    @Test
    fun minimumWidthGrowsWithHeavySignalDots() {
        Assert.assertEquals(202.8f, CapsuleGeometry.minimumBodyWidth(1.0f), 0.001f)
        Assert.assertEquals(219.232f, CapsuleGeometry.minimumBodyWidth(2.0f), 0.001f)
    }

    @Test
    fun technologyAndBatteryDigitsKeepTheirFullMeasuredWidth() {
        val contentWidth = CapsuleGeometry.contentWidth(10.0f, 70.0f, 120.0f)

        Assert.assertEquals(262.4f, CapsuleGeometry.bodyWidth(contentWidth, 1.0f), 0.001f)
    }

    @Test
    fun reservationIncludesUncompressedContentAndBodyPadding() {
        val bodyWidth = CapsuleGeometry.bodyWidth(200.0f, 1.0f)

        Assert.assertEquals(288.936f, CapsuleGeometry.reserveWidth(bodyWidth, 1.0f), 0.001f)
    }

    @Test
    fun scaleNeverUpscalesAndHonoursAspectLimit() {
        Assert.assertEquals(1.0f, CapsuleGeometry.scale(240.0f, 2.7f), 0.001f)
        Assert.assertEquals(0.81f, CapsuleGeometry.scale(400.0f, 2.7f), 0.001f)
    }

    @Test
    fun reserveWidthIncludesStrokeShiftAndSideGap() {
        Assert.assertEquals(
            326.536f,
            CapsuleGeometry.reserveWidth(300.0f, 1.0f),
            0.001f
        )
    }

    @Test
    fun dualCapsuleViewportContainsTheOutlineAndSignalDotsOutsideTheIconSquare() {
        val bounds = FloatArray(4)

        Assert.assertTrue(
            CapsuleGeometry.dualSignalViewportBounds(
                bodyLeft = -90.8f,
                bodyTop = 10f,
                bodyRight = 112f,
                bodyBottom = 110f,
                strokeInset = 3.4f,
                firstTopX = -11.55f,
                topStep = 24f,
                topY = 30f,
                firstBottomX = -15f,
                bottomStep = 24f,
                bottomY = 90f,
                dotRadius = 4.9f,
                out = bounds
            )
        )

        Assert.assertEquals(-94.2f, bounds[0], 0.001f)
        Assert.assertEquals(6.6f, bounds[1], 0.001f)
        Assert.assertEquals(115.4f, bounds[2], 0.001f)
        Assert.assertEquals(113.4f, bounds[3], 0.001f)
        Assert.assertTrue("Capsule dots start outside the centred 120-unit square", bounds[0] < 0f)
        for (dot in 0..2) {
            val topX = -11.55f + dot * 24f
            val bottomX = -15f + dot * 24f
            Assert.assertTrue(topX - 4.9f >= bounds[0])
            Assert.assertTrue(topX + 4.9f <= bounds[2])
            Assert.assertTrue(bottomX - 4.9f >= bounds[0])
            Assert.assertTrue(bottomX + 4.9f <= bounds[2])
        }
    }

    @Test
    fun wifiScaleIsZeroWhenGlyphBoundsAreUnavailable() {
        Assert.assertEquals(
            2.0f,
            CapsuleGeometry.wifiScale(20.0f, 10.0f, 1.0f),
            0.001f
        )
        Assert.assertEquals(
            0.0f,
            CapsuleGeometry.wifiScale(20.0f, 0.0f, 1.0f),
            0.0f
        )
        Assert.assertEquals(
            0.0f,
            CapsuleGeometry.wifiScale(20.0f, Float.NaN, 1.0f),
            0.0f
        )
    }
}
