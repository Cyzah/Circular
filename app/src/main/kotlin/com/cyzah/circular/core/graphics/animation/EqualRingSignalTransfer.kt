package com.cyzah.circular.core.graphics.animation

/**
 * Geometry shared by the equal-ring signal sweep and the outer battery ring transfer.
 * Progress 0..1 mirrors [BatteryTransferState]'s counter-clockwise trace and
 * clockwise restore phases, so every signal segment finishes with the battery ring.
 */
object EqualRingSignalTransfer {
    /** Degrees drawn so far by the counter-clockwise trace, growing from the clockwise end. */
    @JvmStatic fun traceSweepDegrees(halfSpan: Float, progress: Float): Float {
        val half = if (halfSpan.isFinite() && halfSpan > 0f) halfSpan else 0f
        return half * 2.0f * Motion.clamp(progress)
    }

    /** Android arc start angle of the trace portion; the trailing edge moves counter-clockwise. */
    @JvmStatic fun traceStartDegrees(centerDegrees: Float, halfSpan: Float, progress: Float): Float {
        return centerDegrees + halfSpan - traceSweepDegrees(halfSpan, progress)
    }

    /** Degrees refilled clockwise from the counter-clockwise end. */
    @JvmStatic fun fillSweepDegrees(halfSpan: Float, progress: Float): Float {
        val half = if (halfSpan.isFinite() && halfSpan > 0f) halfSpan else 0f
        return half * 2.0f * Motion.clamp(progress)
    }

    @JvmStatic fun fillStartDegrees(centerDegrees: Float, halfSpan: Float): Float {
        return centerDegrees - halfSpan
    }

    @JvmStatic fun remainderStartDegrees(
        centerDegrees: Float,
        halfSpan: Float,
        progress: Float
    ): Float {
        return centerDegrees - halfSpan + fillSweepDegrees(halfSpan, progress)
    }
}
