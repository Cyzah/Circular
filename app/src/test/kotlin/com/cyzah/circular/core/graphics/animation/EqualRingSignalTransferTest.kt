package com.cyzah.circular.core.graphics.animation

import org.junit.Assert
import org.junit.Test

class EqualRingSignalTransferTest {
    @Test
    fun traceStartsAtTheClockwiseEndAndSweepsCounterClockwise() {
        for (half in floatArrayOf(38f, 15f)) {
            val full = half * 2f
            Assert.assertEquals(0f, EqualRingSignalTransfer.traceSweepDegrees(half, 0f), EPSILON)
            Assert.assertEquals(half, EqualRingSignalTransfer.traceSweepDegrees(half, 0.5f), EPSILON)
            Assert.assertEquals(full, EqualRingSignalTransfer.traceSweepDegrees(half, 1f), EPSILON)

            val center = 112.5f
            Assert.assertEquals(
                center + half,
                EqualRingSignalTransfer.traceStartDegrees(center, half, 0f),
                EPSILON
            )
            Assert.assertEquals(
                center + half,
                EqualRingSignalTransfer.traceStartDegrees(center, half, 0.5f) +
                    EqualRingSignalTransfer.traceSweepDegrees(half, 0.5f),
                EPSILON
            )
            Assert.assertEquals(
                center - half,
                EqualRingSignalTransfer.traceStartDegrees(center, half, 1f),
                EPSILON
            )
        }
    }

    @Test
    fun fillStartsAtTheCounterClockwiseEndAndSweepsClockwise() {
        for (half in floatArrayOf(38f, 15f)) {
            val full = half * 2f
            val center = 202.5f
            Assert.assertEquals(0f, EqualRingSignalTransfer.fillSweepDegrees(half, 0f), EPSILON)
            Assert.assertEquals(half, EqualRingSignalTransfer.fillSweepDegrees(half, 0.5f), EPSILON)
            Assert.assertEquals(full, EqualRingSignalTransfer.fillSweepDegrees(half, 1f), EPSILON)
            Assert.assertEquals(center - half, EqualRingSignalTransfer.fillStartDegrees(center, half), EPSILON)
            Assert.assertEquals(
                center - half,
                EqualRingSignalTransfer.remainderStartDegrees(center, half, 0f),
                EPSILON
            )
            Assert.assertEquals(center, EqualRingSignalTransfer.remainderStartDegrees(center, half, 0.5f), EPSILON)
            Assert.assertEquals(
                center + half,
                EqualRingSignalTransfer.remainderStartDegrees(center, half, 1f),
                EPSILON
            )
        }
    }

    @Test
    fun progressIsClampedAtBothEnds() {
        Assert.assertEquals(0f, EqualRingSignalTransfer.traceSweepDegrees(38f, -1f), EPSILON)
        Assert.assertEquals(76f, EqualRingSignalTransfer.traceSweepDegrees(38f, 2f), EPSILON)
        Assert.assertEquals(0f, EqualRingSignalTransfer.fillSweepDegrees(15f, -1f), EPSILON)
        Assert.assertEquals(30f, EqualRingSignalTransfer.fillSweepDegrees(15f, 2f), EPSILON)
        Assert.assertEquals(0f, EqualRingSignalTransfer.fillSweepDegrees(15f, Float.NaN), EPSILON)
    }

    companion object {
        private const val EPSILON = 0.001f
    }
}
