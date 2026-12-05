package com.cyzah.circular.core.graphics.animation

import com.cyzah.circular.core.graphics.geometry.BatteryShapeGeometry
import org.junit.Assert
import org.junit.Test

class NativeBatteryShapeMotionTest {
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
