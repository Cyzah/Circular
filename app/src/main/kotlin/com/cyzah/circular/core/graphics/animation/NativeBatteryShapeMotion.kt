package com.cyzah.circular.core.graphics.animation

import com.cyzah.circular.core.graphics.geometry.BatteryShapeGeometry
import com.cyzah.circular.core.graphics.geometry.RingGeometry
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.sin

/** Reuses the replacement-mode battery collapse for a native-icon source frame. */
object NativeBatteryShapeMotion {
    private const val OPENING_RING_END = .25f

    class OpeningRingFrame {
        @JvmField var retraction = 0f
        @JvmField var pointVisible = false
        @JvmField var pointX = 0f
        @JvmField var pointY = 0f
    }

    @JvmStatic
    fun openingRingProgress(expansion: Float): Float = Motion.clamp(expansion / OPENING_RING_END)

    /** Keep the readout at its merged endpoint until the shell starts expanding. */
    @JvmStatic
    fun openingBatteryProgress(expansion: Float): Float =
        Motion.clamp((expansion - OPENING_RING_END) / (1f - OPENING_RING_END))

    /** Erase the visible contour CCW, then carry its last cap around the lower gap. */
    @JvmStatic
    fun updateOpeningRing(ring: RingGeometry, progress: Float, frame: OpeningRingFrame): Boolean {
        frame.retraction = 0f
        frame.pointVisible = false
        frame.pointX = 0f
        frame.pointY = 0f
        if (!ring.valid() || !progress.isFinite()) return false

        val count = ring.contourPointCount()
        val head = if (count > 0) ring.contourPointSourceDistance(0) else 0f
        val tail = if (count > 0) max(0f, ring.baseLength() - ring.contourPointSourceDistance(count - 1)) else 0f
        val gap = when (ring.kind) {
            RingGeometry.Kind.CIRCULAR -> ring.radius * Math.toRadians(
                (ring.bottomLeftAngle + ring.bottomRightAngle).toDouble()).toFloat()
            RingGeometry.Kind.CAPSULE -> (ring.bottomRightX - ring.bottomLeftX) * ring.capsuleScale
            RingGeometry.Kind.INVALID -> return false
        }
        val distance = (ring.length + tail + gap + head) * Motion.clamp(progress)
        frame.retraction = Motion.clamp(distance / ring.length)
        frame.pointVisible = distance >= ring.length
        if (progress >= 1f) {
            frame.pointX = ring.startX
            frame.pointY = ring.startY
        } else if (distance < ring.length) {
            frame.pointX = ring.pointX(distance)
            frame.pointY = ring.pointY(distance)
        } else {
            val remaining = distance - ring.length
            val source = when {
                remaining < tail -> ring.baseLength() - tail + remaining
                remaining >= tail + gap -> remaining - tail - gap
                else -> -1f
            }
            if (source >= 0f) {
                frame.pointX = ring.rawPointX(source)
                frame.pointY = ring.rawPointY(source)
            } else if (ring.kind == RingGeometry.Kind.CAPSULE) {
                frame.pointX = ring.capsuleOriginX + ring.bottomLeftX * ring.capsuleScale + remaining - tail
                frame.pointY = ring.capsuleOriginY + ring.height * ring.capsuleScale
            } else {
                val angle = Math.toRadians((90f + ring.bottomLeftAngle).toDouble()) - (remaining - tail) / ring.radius
                frame.pointX = ring.centreX + ring.width / 2f * cos(angle).toFloat()
                frame.pointY = ring.centreY + ring.height / 2f * sin(angle).toFloat()
            }
        }
        return true
    }

    /** The battery stays at the shared cap until the first quarter has erased the ring. */
    @JvmStatic
    fun updateOpening(
        geometry: BatteryShapeGeometry, source: NativeClosingMotion.Bounds,
        target: NativeClosingMotion.Bounds, expansion: Float, lineWidth: Float, pointDiameter: Float
    ): Boolean {
        if (!expansion.isFinite()) return false
        val batteryProgress = openingBatteryProgress(expansion)
        return update(geometry, source, target, 1f - batteryProgress, lineWidth, pointDiameter)
    }

    /** The transfer path starts at the visible lower-right cap, including content cutouts. */
    @JvmStatic
    fun ringPoint(ring: RingGeometry): NativeClosingMotion.Bounds? {
        if (!ring.valid() || !ring.strokeWidth.isFinite() || ring.strokeWidth <= 0f) return null
        val radius = ring.strokeWidth / 2f
        return NativeClosingMotion.Bounds(
            ring.startX - radius, ring.startY - radius,
            ring.startX + radius, ring.startY + radius
        )
    }

    @JvmStatic
    fun update(
        geometry: BatteryShapeGeometry,
        source: NativeClosingMotion.Bounds,
        target: NativeClosingMotion.Bounds,
        progress: Float,
        lineWidth: Float,
        pointDiameter: Float
    ): Boolean {
        if (!progress.isFinite() || !lineWidth.isFinite() || lineWidth <= 0f
            || !pointDiameter.isFinite() || pointDiameter <= 0f
        ) return false

        geometry.update(
            BatteryTransferPolicy.stagedBatteryCollapse(progress),
            (source.left + source.right) / 2f,
            (source.top + source.bottom) / 2f,
            source.right - source.left,
            source.bottom - source.top,
            (target.left + target.right) / 2f,
            (target.top + target.bottom) / 2f,
            lineWidth,
            pointDiameter
        )
        return true
    }
}
