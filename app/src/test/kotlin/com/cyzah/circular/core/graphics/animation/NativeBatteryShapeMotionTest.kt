package com.cyzah.circular.core.graphics.animation

import com.cyzah.circular.core.graphics.geometry.BatteryShapeGeometry
import com.cyzah.circular.core.graphics.geometry.RingGeometry
import com.cyzah.circular.domain.settings.DualStyle
import org.junit.Assert
import org.junit.Test

class NativeBatteryShapeMotionTest {
    @Test
    fun openingWaitsForTheRingToReachTheSharedPointBeforeExpandingTheBattery() {
        val source = NativeClosingMotion.Bounds(14f, 8f, 42f, 24f)
        val target = NativeClosingMotion.Bounds(99.55127f, 81.25f, 107.05127f, 88.75f)
        val shape = BatteryShapeGeometry()
        for (expansion in listOf(0f, .1f, .24999f, .25f)) {
            Assert.assertEquals(0f, NativeBatteryShapeMotion.openingBatteryProgress(expansion), EPSILON)
            Assert.assertTrue(NativeBatteryShapeMotion.updateOpening(
                shape, source, target, expansion, 7.5f, 7.5f))
            Assert.assertEquals(BatteryShapeGeometry.Stage.POINT, shape.stage)
            Assert.assertEquals(103.30127f, shape.centreX, EPSILON)
            Assert.assertEquals(85f, shape.centreY, EPSILON)
            Assert.assertEquals(7.5f, shape.width, EPSILON)
            Assert.assertEquals(7.5f, shape.height, EPSILON)
        }
        Assert.assertTrue(NativeBatteryShapeMotion.updateOpening(
            shape, source, target, .625f, 7.5f, 7.5f))
        Assert.assertEquals(.5f, NativeBatteryShapeMotion.openingBatteryProgress(.625f), EPSILON)
        val middleWidth = shape.width
        Assert.assertTrue(middleWidth > 7.5f && middleWidth < 28f)
        Assert.assertTrue(NativeBatteryShapeMotion.updateOpening(
            shape, source, target, 1f, 7.5f, 7.5f))
        Assert.assertEquals(BatteryShapeGeometry.Stage.COMPLETE, shape.stage)
        Assert.assertEquals(1f, NativeBatteryShapeMotion.openingBatteryProgress(1f), EPSILON)
        Assert.assertEquals(28f, shape.width, EPSILON)
        Assert.assertEquals(16f, shape.height, EPSILON)
        Assert.assertTrue(NativeBatteryShapeMotion.updateOpening(
            shape, source, target, .625f, 7.5f, 7.5f))
        Assert.assertEquals(middleWidth, shape.width, EPSILON)
        Assert.assertEquals(0f, NativeBatteryShapeMotion.openingRingProgress(0f), EPSILON)
        Assert.assertEquals(.5f, NativeBatteryShapeMotion.openingRingProgress(.125f), EPSILON)
        Assert.assertEquals(1f, NativeBatteryShapeMotion.openingRingProgress(.25f), EPSILON)
    }

    @Test
    fun openingErasesTheRingCounterclockwiseThenCrossesItsLowerGapToTheRightCap() {
        val ring = RingGeometry()
        ring.setCircular(DualStyle.LAYERED, 10f, 10f, 110f, 110f, 0f, 60f, 7.5f)
        val frame = NativeBatteryShapeMotion.OpeningRingFrame()
        Assert.assertTrue(NativeBatteryShapeMotion.updateOpeningRing(ring, .25f, frame))
        Assert.assertEquals(.375f, frame.retraction, EPSILON)
        Assert.assertFalse(frame.pointVisible)
        Assert.assertEquals(85f, frame.pointX, EPSILON)
        Assert.assertEquals(16.69873f, frame.pointY, EPSILON)
        Assert.assertTrue(NativeBatteryShapeMotion.updateOpeningRing(ring, .5f, frame))
        Assert.assertEquals(.75f, frame.retraction, EPSILON)
        Assert.assertEquals(16.69873f, frame.pointX, EPSILON)
        Assert.assertEquals(35f, frame.pointY, EPSILON)
        Assert.assertTrue(NativeBatteryShapeMotion.updateOpeningRing(ring, 5f / 6f, frame))
        Assert.assertTrue(frame.pointVisible)
        Assert.assertEquals(1f, frame.retraction, EPSILON)
        Assert.assertEquals(60f, frame.pointX, EPSILON)
        Assert.assertEquals(110f, frame.pointY, EPSILON)
        Assert.assertTrue(NativeBatteryShapeMotion.updateOpeningRing(ring, 1f, frame))
        Assert.assertEquals(103.30127f, frame.pointX, EPSILON)
        Assert.assertEquals(85f, frame.pointY, EPSILON)
        Assert.assertTrue(NativeBatteryShapeMotion.updateOpeningRing(ring, .25f, frame))
        Assert.assertEquals(85f, frame.pointX, EPSILON)
        Assert.assertEquals(16.69873f, frame.pointY, EPSILON)
    }

    @Test
    fun capsuleOpeningCrossesTheActualBottomEdgeAndZeroOpeningDoesNotDivideByZero() {
        val ring = RingGeometry()
        ring.setCapsule(180f, 80f, 20f, 30f, 8f, -30f, 20f, 1f)
        val frame = NativeBatteryShapeMotion.OpeningRingFrame()
        Assert.assertTrue(NativeBatteryShapeMotion.updateOpeningRing(ring, .9270654f, frame))
        Assert.assertTrue(frame.pointVisible)
        Assert.assertEquals(60f, frame.pointX, EPSILON)
        Assert.assertEquals(100f, frame.pointY, EPSILON)
        Assert.assertTrue(NativeBatteryShapeMotion.updateOpeningRing(ring, 1f, frame))
        Assert.assertEquals(90f, frame.pointX, EPSILON)
        Assert.assertEquals(100f, frame.pointY, EPSILON)
        ring.setCircular(DualStyle.LAYERED, 10f, 10f, 110f, 110f, 20f, 0f, 7.5f)
        Assert.assertTrue(NativeBatteryShapeMotion.updateOpeningRing(ring, 1f, frame))
        Assert.assertEquals(60f, frame.pointX, EPSILON)
        Assert.assertEquals(110f, frame.pointY, EPSILON)
        Assert.assertFalse(NativeBatteryShapeMotion.updateOpeningRing(ring, Float.NaN, frame))
        Assert.assertFalse(frame.pointVisible)
        Assert.assertFalse(NativeBatteryShapeMotion.updateOpeningRing(RingGeometry(), .5f, frame))
    }

    @Test
    fun nativeBatteryUsesTheConfiguredLowerRightRingEndpointInBothDirections() {
        val ring = RingGeometry()
        ring.setCircularOpenings(DualStyle.LAYERED, 10f, 10f, 110f, 110f,
            20f, 40f, 30f, 60f, 7.5f)
        val point = requireNotNull(NativeBatteryShapeMotion.ringPoint(ring))
        val shape = BatteryShapeGeometry()
        val source = NativeClosingMotion.Bounds(14f, 8f, 42f, 24f)

        for (progress in listOf(1f, 0.6f, 0.2f, 0.6f, 1f)) {
            Assert.assertTrue(NativeBatteryShapeMotion.update(shape, source, point,
                progress, 7.5f, 7.5f))
            if (progress == 1f) {
                Assert.assertEquals(103.30127f, shape.centreX, EPSILON)
                Assert.assertEquals(85f, shape.centreY, EPSILON)
                Assert.assertEquals(7.5f, shape.width, EPSILON)
                Assert.assertEquals(7.5f, shape.height, EPSILON)
            }
        }
        ring.setCircularOpenings(DualStyle.LAYERED, 10f, 10f, 110f, 110f,
            20f, 40f, 30f, 30f, 7.5f)
        val changedPoint = requireNotNull(NativeBatteryShapeMotion.ringPoint(ring))
        Assert.assertTrue(NativeBatteryShapeMotion.update(shape, source, changedPoint,
            1f, 7.5f, 7.5f))
        Assert.assertEquals(85f, shape.centreX, EPSILON)
        Assert.assertEquals(103.30127f, shape.centreY, EPSILON)
    }

    @Test
    fun capsuleBatteryPointUsesItsGapEndpointAndStrokeInsteadOfTheFrameCenter() {
        val ring = RingGeometry()
        ring.setCapsule(180f, 80f, 20f, 30f, 8f, -30f, 20f, 1f)
        val point = requireNotNull(NativeBatteryShapeMotion.ringPoint(ring))
        Assert.assertEquals(NativeClosingMotion.Bounds(86f, 96f, 94f, 104f), point)
        Assert.assertNull(NativeBatteryShapeMotion.ringPoint(RingGeometry()))
    }

    @Test
    fun sourceFrameUsesTheNativeGlyphBoundsWithoutResizingItsOpeningFrame() {
        val source = NativeClosingMotion.Bounds(14f, 8f, 42f, 24f)
        val target = NativeClosingMotion.Bounds(95f, 75f, 119f, 99f)
        val shape = BatteryShapeGeometry()

        Assert.assertTrue(
            NativeBatteryShapeMotion.update(shape, source, target, 0f, 4.8f, 4.8f)
        )

        Assert.assertEquals(source.right - source.left, shape.width, EPSILON)
        Assert.assertEquals(source.bottom - source.top, shape.height, EPSILON)
        Assert.assertEquals((source.left + source.right) / 2f, shape.centreX, EPSILON)
        Assert.assertEquals((source.top + source.bottom) / 2f, shape.centreY, EPSILON)
        Assert.assertEquals(BatteryShapeGeometry.Stage.COMPLETE, shape.stage)
    }

    @Test
    fun batteryFollowsReplacementCollapseAndLandsOnTheMergedRingPoint() {
        val source = NativeClosingMotion.Bounds(14f, 8f, 42f, 24f)
        val target = NativeClosingMotion.Bounds(95f, 75f, 119f, 99f)
        val shape = BatteryShapeGeometry()

        Assert.assertTrue(
            NativeBatteryShapeMotion.update(shape, source, target, 1f, 4.8f, 4.8f)
        )

        Assert.assertEquals(BatteryTransferPolicy.stagedBatteryCollapse(1f), shape.collapse, EPSILON)
        Assert.assertEquals((target.left + target.right) / 2f, shape.centreX, EPSILON)
        Assert.assertEquals((target.top + target.bottom) / 2f, shape.centreY, EPSILON)
        Assert.assertEquals(4.8f, shape.width, EPSILON)
        Assert.assertEquals(shape.width, shape.height, EPSILON)
        Assert.assertEquals(BatteryShapeGeometry.Stage.POINT, shape.stage)
    }

    @Test
    fun partialProgressUsesTheSameStagedCollapseCurveAsReplacementMode() {
        val source = NativeClosingMotion.Bounds(14f, 8f, 42f, 24f)
        val target = NativeClosingMotion.Bounds(95f, 75f, 119f, 99f)
        val shape = BatteryShapeGeometry()
        val progress = 0.5f

        Assert.assertTrue(
            NativeBatteryShapeMotion.update(shape, source, target, progress, 4.8f, 4.8f)
        )

        Assert.assertEquals(BatteryTransferPolicy.stagedBatteryCollapse(progress), shape.collapse, EPSILON)
        Assert.assertTrue(shape.width > 4.8f)
        Assert.assertTrue(shape.height > 4.8f)
        Assert.assertTrue(shape.centreX > (source.left + source.right) / 2f)
        Assert.assertTrue(shape.centreY > (source.top + source.bottom) / 2f)
    }

    companion object {
        private const val EPSILON = 0.001f
    }
}
