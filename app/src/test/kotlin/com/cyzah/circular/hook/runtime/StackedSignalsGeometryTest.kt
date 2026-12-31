package com.cyzah.circular.hook.runtime

import com.cyzah.circular.core.graphics.StackedSignals
import com.cyzah.circular.core.graphics.animation.NativeClosingMotion
import com.cyzah.circular.hook.runtime.StackedSignalsGeometryTest
import com.cyzah.circular.ui.preview.PreviewRowGeometry
import org.junit.Assert
import org.junit.Test

class StackedSignalsGeometryTest {
    @Test
    fun nativeSignalBarsMapToTheSelectedCardSlotsAndReachExactMergedEndpoints() {
        val target = StackedSignals.Target()
        for (slot in 0..3) {
            target.x[slot] = 10f + slot * 10f
            target.y[slot] = 20f
            target.radius[slot] = 3f
            target.alpha[slot] = 0.8f
            target.x[slot + 4] = 110f + slot * 10f
            target.y[slot + 4] = 120f
            target.radius[slot + 4] = 5f
            target.alpha[slot + 4] = 0.6f
        }
        target.mergeFade[3] = true
        target.mergeFade[7] = true
        val frame = FloatArray(5)

        Assert.assertTrue(
            StackedSignals.nativeElementFrame(
                sourceLeft = 100f, sourceTop = 200f, sourceRight = 164.6f, sourceBottom = 242.03f,
                barIndex = 1, row = 1, progress = 1f,
                sourceFillAlpha = 1f, nativeAlpha = 0.7f,
                target = target, out = frame
            )
        )

        Assert.assertEquals(120f, frame[0], EPSILON)
        Assert.assertEquals(120f, frame[1], EPSILON)
        Assert.assertEquals(10f, frame[2], EPSILON)
        Assert.assertEquals(10f, frame[3], EPSILON)
        Assert.assertEquals(0.6f * 0.7f, frame[4], EPSILON)
    }

    @Test
    fun nativeSignalMergeFadeAndReversedProgressUseTheSameTargetFrame() {
        val target = StackedSignals.Target()
        for (slot in 0..3) {
            target.x[slot] = 30f + slot * 4f
            target.y[slot] = 40f
            target.radius[slot] = 2f
            target.alpha[slot] = 1f
            target.rowAnchorX[0] = 36f
            target.rowAnchorY[0] = 40f
        }
        target.mergeFade[3] = true
        val frame = FloatArray(5)

        Assert.assertTrue(
            StackedSignals.nativeElementFrame(
                sourceLeft = 0f, sourceTop = 0f, sourceRight = 64.6f, sourceBottom = 42.03f,
                barIndex = 3, row = 0, progress = 1f,
                sourceFillAlpha = 1f, nativeAlpha = 1f,
                target = target, out = frame
            )
        )
        Assert.assertEquals(42f, frame[0], EPSILON)
        Assert.assertEquals(40f, frame[1], EPSILON)
        Assert.assertEquals(0f, frame[4], EPSILON)

        val forward = FloatArray(5)
        val reverse = FloatArray(5)
        Assert.assertTrue(
            StackedSignals.nativeElementFrame(
                sourceLeft = 0f, sourceTop = 0f, sourceRight = 64.6f, sourceBottom = 42.03f,
                barIndex = 2, row = 0, progress = 0.35f,
                sourceFillAlpha = 0.25f, nativeAlpha = 0.8f,
                target = target, out = forward
            )
        )
        Assert.assertTrue(
            StackedSignals.nativeElementFrame(
                sourceLeft = 0f, sourceTop = 0f, sourceRight = 64.6f, sourceBottom = 42.03f,
                barIndex = 2, row = 0, progress = 0.35f,
                sourceFillAlpha = 0.25f, nativeAlpha = 0.8f,
                target = target, out = reverse
            )
        )
        Assert.assertArrayEquals(forward, reverse, EPSILON)
    }

    @Test
    fun nativeSignalTransitionKeepsEachNonMergedEndpointDotVisible() {
        val target = StackedSignals.Target()
        target.preserveRetainedDots = false
        target.rowAnchorX[0] = 35f
        target.rowAnchorY[0] = 30f
        for (slot in 0..3) {
            target.x[slot] = 20f + slot * 10f
            target.y[slot] = 30f
            target.radius[slot] = 4f
            target.width[slot] = 8f
            target.height[slot] = 8f
            target.alpha[slot] = 1f
            target.mergeFade[slot] = slot == 3
        }
        val frames = Array(3) { FloatArray(5) }

        for (slot in 0..2) {
            Assert.assertTrue(
                StackedSignals.nativeElementFrame(
                    sourceLeft = 0f, sourceTop = 0f, sourceRight = 64.6f, sourceBottom = 42.03f,
                    barIndex = slot, row = 0, progress = 0.75f,
                    sourceFillAlpha = 1f, nativeAlpha = 1f,
                    target = target, out = frames[slot]
                )
            )
            Assert.assertTrue("Unmerged signal slot $slot keeps visible area before endpoint spread", frames[slot][2] > 0f && frames[slot][3] > 0f)
            Assert.assertTrue("Unmerged signal slot $slot remains visible", frames[slot][4] > 0f)
        }

        Assert.assertTrue("Later signal bars follow the row-anchor compression stage", kotlin.math.abs(frames[2][0] - frames[1][0]) < 1f)

        val endpoint = FloatArray(5)
        Assert.assertTrue(
            StackedSignals.nativeElementFrame(
                sourceLeft = 0f, sourceTop = 0f, sourceRight = 64.6f, sourceBottom = 42.03f,
                barIndex = 0, row = 0, progress = 1f,
                sourceFillAlpha = 1f, nativeAlpha = 1f,
                target = target, out = endpoint
            )
        )
        Assert.assertEquals(8f, endpoint[2], EPSILON)
        Assert.assertEquals(8f, endpoint[3], EPSILON)
    }

    @Test
    fun retainedCapsuleSignalDotsKeepTheirIndependentTrajectories() {
        val target = StackedSignals.Target()
        target.preserveRetainedDots = true
        target.rowAnchorX[0] = 35f
        target.rowAnchorY[0] = 30f
        for (slot in 0..2) {
            target.x[slot] = 20f + slot * 10f
            target.y[slot] = 30f
            target.width[slot] = 8f
            target.height[slot] = 8f
            target.alpha[slot] = 1f
        }
        val frames = Array(3) { FloatArray(5) }

        for (slot in 0..2) {
            Assert.assertTrue(
                StackedSignals.nativeElementFrame(
                    sourceLeft = 0f, sourceTop = 0f, sourceRight = 64.6f, sourceBottom = 42.03f,
                    barIndex = slot, row = 0, progress = 0.75f,
                    sourceFillAlpha = 1f, nativeAlpha = 1f,
                    target = target, out = frames[slot]
                )
            )
            Assert.assertTrue("Capsule signal slot $slot stays visible", frames[slot][2] > 0f && frames[slot][3] > 0f)
        }

        Assert.assertTrue("Capsule dots retain separate trajectories", frames[1][0] - frames[0][0] > 2f)
        Assert.assertTrue("Capsule dots retain separate trajectories", frames[2][0] - frames[1][0] > 2f)
    }

    @Test
    fun everyNativeSignalBarRemainsInsideItsTransitionViewportAtEveryProgress() {
        val source = NativeClosingMotion.Bounds(179f, 70f, 228.75f, 110f)
        val targetViewport = NativeClosingMotion.Bounds(378f, 100f, 469f, 200f)
        val target = StackedSignals.Target()
        target.preserveRetainedDots = false
        target.rowAnchorX[0] = 435f
        target.rowAnchorY[0] = 150f
        for (slot in 0..3) {
            target.x[slot] = 410f + slot * 8f
            target.y[slot] = 150f
            target.width[slot] = 8f
            target.height[slot] = 8f
            target.alpha[slot] = 1f
            target.mergeFade[slot] = false
        }
        val frame = FloatArray(5)

        for (step in 0..20) {
            val progress = step / 20f
            val clip = NativeClosingMotion.signalComponentViewport(source, targetViewport)
            for (slot in 0..3) {
                Assert.assertTrue(
                    "Signal bar $slot should render at progress $progress",
                    StackedSignals.nativeElementFrame(
                        sourceLeft = source.left, sourceTop = source.top,
                        sourceRight = source.right, sourceBottom = source.bottom,
                        barIndex = slot, row = 0, progress = progress,
                        sourceFillAlpha = 1f, nativeAlpha = 1f,
                        target = target, out = frame
                    )
                )
                val halfWidth = frame[2] / 2f
                val halfHeight = frame[3] / 2f
                Assert.assertTrue(
                    "Clip at progress $progress must contain visible bar $slot: " +
                            "${frame[0] - halfWidth}..${frame[0] + halfWidth}",
                    frame[0] - halfWidth >= clip.left - EPSILON
                            && frame[0] + halfWidth <= clip.right + EPSILON
                            && frame[1] - halfHeight >= clip.top - EPSILON
                            && frame[1] + halfHeight <= clip.bottom + EPSILON
                )
            }
        }
    }

    @Test
    fun lateFadeRowStaysAtItsControlCenterSlotAndFadesOutAtTheEndpoint() {
        val target = StackedSignals.Target()
        target.lateFadeRow = 1
        target.lateFadeAlpha = 0.5f
        for (slot in 0..3) {
            target.x[slot + 4] = 10f
            target.y[slot + 4] = 20f
            target.radius[slot + 4] = 3f
            target.alpha[slot + 4] = 0f
        }
        val open = FloatArray(5)
        val closed = FloatArray(5)

        Assert.assertTrue(
            StackedSignals.nativeElementFrame(
                sourceLeft = 100f, sourceTop = 200f, sourceRight = 164.6f, sourceBottom = 242.03f,
                barIndex = 1, row = 1, progress = 0f,
                sourceFillAlpha = 1f, nativeAlpha = 1f,
                target = target, out = open
            )
        )
        Assert.assertTrue("The fading card row keeps its control-center position", open[2] > 0f && open[3] > 0f)
        Assert.assertTrue("The fading card row is visible while the panel is open", open[4] > 0.5f)
        Assert.assertTrue(
            StackedSignals.nativeElementFrame(
                sourceLeft = 100f, sourceTop = 200f, sourceRight = 164.6f, sourceBottom = 242.03f,
                barIndex = 1, row = 1, progress = 1f,
                sourceFillAlpha = 1f, nativeAlpha = 1f,
                target = target, out = closed
            )
        )
        Assert.assertEquals(open[0], closed[0], EPSILON)
        Assert.assertEquals(open[1], closed[1], EPSILON)
        Assert.assertEquals(0f, closed[4], EPSILON)
    }

    @Test
    fun expandedRowsOccupyThirteenDpAcrossDisplayDensities() {
        Assert.assertEquals(
            6.5f,
            StackedSignals.Companion.sourceVisualBottomOffset(2, 1.0f), EPSILON
        )
        Assert.assertEquals(
            19.5f,
            StackedSignals.Companion.sourceVisualBottomOffset(2, 3.0f), EPSILON
        )
        Assert.assertEquals(
            5.75f,
            StackedSignals.Companion.sourceVisualBottomOffset(1, 1.0f), EPSILON
        )
    }

    @Test
    fun enlargedBarsKeepTheirProportionsAndPhysicalSpacing() {
        Assert.assertEquals(
            15.816667f,
            StackedSignals.sourceVisualRightOffset(1.0f)
                    - StackedSignals.sourceVisualLeftOffset(1.0f), EPSILON
        )
        Assert.assertEquals(3.0f, StackedSignals.Companion.TEXT_GAP_DP, EPSILON)
        Assert.assertEquals(3.5f, StackedSignals.Companion.LEFT_PAD_DP, EPSILON)
        Assert.assertEquals(7.0f, StackedSignals.Companion.labelSize(), EPSILON)
    }

    @Test
    fun cellularReservationIncludesEnlargedBarsAndUnscaledPadding() {
        Assert.assertEquals(
            104.633333f,
            StackedSignals.fillWidthPx(60.0f, 2.0f), EPSILON
        )
        Assert.assertEquals(
            47.3f,
            StackedSignals.fillWidthPx(0.0f, 2.0f), EPSILON
        )
    }

    @Test
    fun singleRowReservationMatchesTheStackedLabelAndSignalGeometry() {
        val labelWidth = 20.0f
        val density = 2.0f
        val width = StackedSignals.Companion.singleRowFillWidthPx(labelWidth, density)
        val left = 20.0f
        val right = left + width
        val barLeft = StackedSignals.Companion.singleRowBarLeft(
            left, right, density, false, labelWidth
        )
        val shortestBarCentre = StackedSignals.Companion.singleRowShortestBarCentreX(
            barLeft, density, false
        )

        Assert.assertEquals(30.0f, shortestBarCentre, EPSILON)
        Assert.assertEquals(42.478f, width, EPSILON)
        Assert.assertEquals(35.3509f, StackedSignals.Companion.singleRowFillWidthPx(0.0f, density), EPSILON)
    }

    @Test
    fun previewReservesTheEnlargedCellularWidth() {
        val geometry = PreviewRowGeometry()

        Assert.assertTrue(
            geometry.update(
                196.168f, 49.0f, StackedSignals.fillWidthPx(0.0f, 3.0f),
                true, true, true, 3.0f
            )
        )

        Assert.assertEquals(
            70.95f,
            geometry.width(ControlCenterRowComponent.CELLULAR), EPSILON
        )
        Assert.assertEquals(346.118f, geometry.rowWidth(), EPSILON)
        Assert.assertEquals(
            12.0f,
            geometry.left(ControlCenterRowComponent.WIFI)
                    - geometry.right(ControlCenterRowComponent.CELLULAR), EPSILON
        )
    }

    companion object {
        private const val EPSILON = 0.001f
    }
}
