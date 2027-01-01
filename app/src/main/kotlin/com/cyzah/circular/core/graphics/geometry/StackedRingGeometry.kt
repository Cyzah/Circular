package com.cyzah.circular.core.graphics.geometry

import kotlin.math.cos
import kotlin.math.sin

/** Geometry shared by the stacked ring icon, its hit bounds and control-center morph. */
object StackedRingGeometry {
    const val RING_RADIUS: Float = 46f
    const val RING_STROKE: Float = 7.5f
    const val CLEARANCE: Float = 8f
    const val WIFI_DY: Float = -1.5f
    const val TECH_DY: Float = -1.0f
    const val DIGIT_OFFSET: Float = -31.82f
    /** 默认条带右缘贴合环最右点、底缘贴合环最下点时的中心偏移（120 单位坐标系，信号栏粗细 115%）。 */
    const val DUAL_SIGNAL_OFFSET_X: Float = 22.2086f
    const val DUAL_SIGNAL_OFFSET_Y: Float = 26.4454f
    const val SINGLE_SIGNAL_OFFSET_X: Float = 19.4126f
    const val SINGLE_SIGNAL_OFFSET_Y: Float = 28.7017f
    const val BAR_SCALE: Float = 2.18f
    const val READOUT_MAX_WIDTH: Float = 54f
    const val READOUT_MAX_HEIGHT: Float = 40f
    const val UNLIT_ALPHA: Float = 0.25f

    @JvmStatic fun signalOffsetX(dualLayout: Boolean): Float {
        return if (dualLayout) DUAL_SIGNAL_OFFSET_X else SINGLE_SIGNAL_OFFSET_X
    }

    @JvmStatic fun signalOffsetY(dualLayout: Boolean): Float {
        return if (dualLayout) DUAL_SIGNAL_OFFSET_Y else SINGLE_SIGNAL_OFFSET_Y
    }

    @JvmStatic fun pointX(centerX: Float, radius: Float, degrees: Float): Float {
        return centerX + radius * cos(Math.toRadians(degrees.toDouble())).toFloat()
    }

    @JvmStatic fun pointY(centerY: Float, radius: Float, degrees: Float): Float {
        return centerY + radius * sin(Math.toRadians(degrees.toDouble())).toFloat()
    }

    @JvmStatic fun normalizeDegrees(degrees: Float): Float {
        var value = degrees % 360f
        if (value < 0f) value += 360f
        return value
    }

    @JvmStatic fun clockwiseDelta(fromDegrees: Float, toDegrees: Float): Float {
        val delta = normalizeDegrees(toDegrees) - normalizeDegrees(fromDegrees)
        return if (delta < 0f) delta + 360f else delta
    }

    /** Signed distance from a point to a rounded rectangle, negative inside the ink. */
    @JvmStatic fun roundedRectDistance(
        pointX: Float, pointY: Float,
        centerX: Float, centerY: Float,
        halfWidth: Float, halfHeight: Float,
        radius: Float
    ): Float {
        val r = radius.coerceIn(0f, minOf(halfWidth, halfHeight))
        val qx = kotlin.math.abs(pointX - centerX) - (halfWidth - r)
        val qy = kotlin.math.abs(pointY - centerY) - (halfHeight - r)
        val outside = kotlin.math.hypot(qx.coerceAtLeast(0f), qy.coerceAtLeast(0f))
        return outside + minOf(maxOf(qx, qy), 0f) - r
    }

    /** Coalesces adjacent visible arcs produced by cyclic sampling at the scan boundary. */
    @JvmStatic fun mergeAdjacentVisibleArcs(
        starts: FloatArray,
        ends: FloatArray,
        count: Int
    ): Int {
        if (count <= 1) return count
        var write = 1
        for (read in 1 until count) {
            val last = write - 1
            if (starts[read] <= ends[last] + 0.001f) {
                if (ends[read] > ends[last]) ends[last] = ends[read]
            } else {
                if (write != read) {
                    starts[write] = starts[read]
                    ends[write] = ends[read]
                }
                write++
            }
        }
        return write
    }

    /** Distance from a point to a line segment. */
    @JvmStatic fun segmentDistance(
        pointX: Float, pointY: Float,
        startX: Float, startY: Float,
        endX: Float, endY: Float
    ): Float {
        val dx = endX - startX
        val dy = endY - startY
        val lengthSquared = dx * dx + dy * dy
        if (lengthSquared <= 0f) {
            return kotlin.math.hypot(pointX - startX, pointY - startY)
        }
        var t = ((pointX - startX) * dx + (pointY - startY) * dy) / lengthSquared
        t = t.coerceIn(0f, 1f)
        return kotlin.math.hypot(pointX - (startX + t * dx), pointY - (startY + t * dy))
    }
}
