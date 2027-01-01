package com.cyzah.circular.core.graphics.animation

import com.cyzah.circular.core.graphics.geometry.EqualRingGeometry

/**
 * Timing shared by the equal-ring signal segments when morphing into the expanded rows.
 * Progress 0 is the collapsed ring, 1 is the expanded stacked rows; collapse reuses the
 * same pure functions in reverse, so both directions end exactly on their static frames.
 */
object EqualRingSignalMotion {
    const val ARC_END: Float = 0.34f
    const val TRAVEL_START: Float = 0.34f
    const val TRAVEL_END: Float = 0.90f
    const val GROW_START: Float = 0.62f

    @JvmStatic fun arcExtent(progress: Float): Float {
        return 1.0f - smooth(progress, 0.0f, ARC_END)
    }

    @JvmStatic fun travel(progress: Float): Float {
        return smooth(progress, TRAVEL_START, TRAVEL_END)
    }

    @JvmStatic fun grow(progress: Float): Float {
        return smooth(progress, GROW_START, 1.0f)
    }

    @JvmStatic fun arcSweepDegrees(halfSpan: Float, progress: Float): Float {
        return halfSpan * 2.0f * arcExtent(progress)
    }

    @JvmStatic fun barWidth(seed: Float, destination: Float, progress: Float): Float {
        return Motion.mix(seed, destination, grow(progress))
    }

    @JvmStatic fun barHeight(seed: Float, destination: Float, progress: Float): Float {
        return Motion.mix(seed, destination, grow(progress))
    }

    @JvmStatic fun coordinate(source: Float, destination: Float, progress: Float): Float {
        return Motion.mix(source, destination, travel(progress))
    }

    @JvmStatic fun alpha(source: Float, destination: Float, progress: Float): Float {
        return Motion.mix(source, destination, grow(progress))
    }

    @JvmStatic fun arcAngle(
        dual: Boolean,
        dataOnly: Boolean,
        dataCardRow: Int,
        row: Int,
        slot: Int,
        vertical: Boolean = false,
        dataCardEnd: Boolean = false
    ): Float {
        if (!dual) {
            return EqualRingGeometry.SINGLE_CENTERS[slot]
        }
        if (dataOnly) {
            return if (row == dataCardRow) EqualRingGeometry.SINGLE_CENTERS[slot] else Float.NaN
        }
        val endSide = EqualRingGeometry.endSideForRow(row, dataCardRow, dataCardEnd)
        return EqualRingGeometry.segmentCenters(true, endSide, vertical)[slot]
    }

    private fun smooth(value: Float, start: Float, end: Float): Float {
        val safe = Motion.clamp(value)
        val normalized = if (end <= start) 0.0f else Motion.clamp((safe - start) / (end - start))
        return normalized * normalized * (3.0f - 2.0f * normalized)
    }
}
